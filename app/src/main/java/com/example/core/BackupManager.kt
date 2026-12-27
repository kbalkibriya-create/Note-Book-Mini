package com.example.core

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.data.db.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupResult(
    val success: Boolean,
    val fileName: String = "",
    val sizeBytes: Long = 0L,
    val recordCount: Int = 0,
    val attachmentCount: Int = 0,
    val checksumSha256: String = "",
    val error: String? = null
)

data class BackupPreview(
    val valid: Boolean,
    val version: Int = 0,
    val createdAtMs: Long = 0L,
    val recordCount: Int = 0,
    val attachmentCount: Int = 0,
    val checksumMatch: Boolean = false,
    val error: String? = null
)

/**
 * Real offline ZIP backup & restore engine using Android Storage Access Framework (SAF).
 * Archives complete Room database JSON snapshot + SHA-256 checksum + all local receipt images.
 */
class BackupManager(
    private val context: Context,
    private val db: AppDatabase,
    private val storage: StorageManager
) {
    companion object {
        const val BACKUP_FORMAT_VERSION = 1
        private const val ENTRY_DATA = "database.json"
        private const val ENTRY_MANIFEST = "manifest.json"
    }

    suspend fun exportBackupToUri(destUri: Uri, fileName: String): BackupResult =
        withContext(Dispatchers.IO) {
            try {
                val (jsonStr, recordCount) = serializeDatabaseToJson()
                val jsonBytes = jsonStr.toByteArray(Charsets.UTF_8)
                val dataChecksum = sha256(jsonBytes)

                val attachmentFiles = storage.listAttachmentFiles()
                val manifest = JSONObject().apply {
                    put("app", "NoteBook Mini")
                    put("version", BACKUP_FORMAT_VERSION)
                    put("createdAtMs", System.currentTimeMillis())
                    put("recordCount", recordCount)
                    put("attachmentCount", attachmentFiles.size)
                    put("dataSha256", dataChecksum)
                }

                var totalBytes = 0L
                context.contentResolver.openOutputStream(destUri)?.use { rawOut ->
                    val counting = java.io.ByteArrayOutputStream()
                    ZipOutputStream(counting).use { zos ->
                        zos.putNextEntry(ZipEntry(ENTRY_MANIFEST))
                        zos.write(manifest.toString().toByteArray(Charsets.UTF_8))
                        zos.closeEntry()

                        zos.putNextEntry(ZipEntry(ENTRY_DATA))
                        zos.write(jsonBytes)
                        zos.closeEntry()

                        for (file in attachmentFiles) {
                            zos.putNextEntry(ZipEntry("attachments/${file.name}"))
                            file.inputStream().use { it.copyTo(zos) }
                            zos.closeEntry()
                        }
                    }
                    val zipBytes = counting.toByteArray()
                    totalBytes = zipBytes.size.toLong()
                    rawOut.write(zipBytes)
                    rawOut.flush()
                } ?: return@withContext BackupResult(false, error = "Cannot open output location")

                db.backupAndSettingsDao().insertBackup(
                    BackupHistoryEntity(
                        fileName = fileName,
                        fileUri = destUri.toString(),
                        sizeBytes = totalBytes,
                        version = BACKUP_FORMAT_VERSION,
                        checksumSha256 = dataChecksum,
                        recordCount = recordCount,
                        attachmentCount = attachmentFiles.size
                    )
                )

                BackupResult(
                    success = true,
                    fileName = fileName,
                    sizeBytes = totalBytes,
                    recordCount = recordCount,
                    attachmentCount = attachmentFiles.size,
                    checksumSha256 = dataChecksum
                )
            } catch (e: Exception) {
                BackupResult(false, error = e.message ?: "Backup failed")
            }
        }

    suspend fun inspectBackupUri(uri: Uri): BackupPreview = withContext(Dispatchers.IO) {
        try {
            var manifestBytes: ByteArray? = null
            var dataBytes: ByteArray? = null
            var attCount = 0
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ZipInputStream(stream).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        when {
                            entry.name == ENTRY_MANIFEST -> manifestBytes = readAll(zis)
                            entry.name == ENTRY_DATA -> dataBytes = readAll(zis)
                            entry.name.startsWith("attachments/") && !entry.isDirectory -> attCount++
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: return@withContext BackupPreview(false, error = "Cannot read backup file")

            if (manifestBytes == null || dataBytes == null) {
                return@withContext BackupPreview(false, error = "Missing manifest or database payload (corrupted archive)")
            }
            val manifest = JSONObject(String(manifestBytes!!, Charsets.UTF_8))
            val expectedHash = manifest.optString("dataSha256", "")
            val actualHash = sha256(dataBytes!!)
            val match = expectedHash.isNotEmpty() && expectedHash.equals(actualHash, ignoreCase = true)
            val version = manifest.optInt("version", 0)
            if (!match) {
                return@withContext BackupPreview(false, version = version, checksumMatch = false, error = "Checksum mismatch — backup file may be corrupted or modified")
            }
            if (version > BACKUP_FORMAT_VERSION) {
                return@withContext BackupPreview(false, version = version, checksumMatch = true, error = "Backup version ($version) is newer than supported ($BACKUP_FORMAT_VERSION)")
            }
            BackupPreview(
                valid = true,
                version = version,
                createdAtMs = manifest.optLong("createdAtMs", 0L),
                recordCount = manifest.optInt("recordCount", 0),
                attachmentCount = attCount,
                checksumMatch = true
            )
        } catch (e: Exception) {
            BackupPreview(false, error = e.message ?: "Invalid backup archive")
        }
    }

    suspend fun restoreBackupFromUri(uri: Uri): BackupResult = withContext(Dispatchers.IO) {
        val preview = inspectBackupUri(uri)
        if (!preview.valid) {
            return@withContext BackupResult(false, error = preview.error ?: "Invalid backup")
        }
        try {
            var dataStr: String? = null
            val restoredImages = mutableMapOf<String, String>() // filename -> new local path
            val attDir = storage.attachmentsDir
            val thumbsDir = storage.thumbsDir

            context.contentResolver.openInputStream(uri)?.use { stream ->
                ZipInputStream(stream).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (entry.name == ENTRY_DATA) {
                            dataStr = String(readAll(zis), Charsets.UTF_8)
                        } else if (entry.name.startsWith("attachments/") && !entry.isDirectory) {
                            // Guard against zip path traversal
                            val safeName = File(entry.name).name
                            if (safeName.isNotEmpty() && safeName.endsWith(".jpg", ignoreCase = true)) {
                                val outFile = File(attDir, safeName)
                                FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                                restoredImages[safeName] = outFile.absolutePath
                                // Copy thumbnail fallback if missing
                                val thumbName = "th_" + safeName.removePrefix("img_")
                                val thumbFile = File(thumbsDir, thumbName)
                                if (!thumbFile.exists()) {
                                    outFile.copyTo(thumbFile, overwrite = true)
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }
            val payload = dataStr ?: return@withContext BackupResult(false, error = "Empty database payload")
            val root = JSONObject(payload)
            var restoredCount = 0

            db.withTransaction {
                db.clearAllTables()
                AppDatabase.seedReferenceData(db)

                // Exchange Rates
                root.optJSONArray("exchange_rates")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.referenceDao().insertExchangeRate(
                            ExchangeRateEntity(
                                id = o.getLong("id"),
                                fromCode = o.getString("fromCode"),
                                toCode = o.getString("toCode"),
                                rateDecimal = o.getString("rateDecimal"),
                                source = o.optString("source", "manual"),
                                effectiveAtMs = o.optLong("effectiveAtMs"),
                                note = o.optString("note")
                            )
                        ); restoredCount++
                    }
                }
                // Categories
                root.optJSONArray("income_categories")?.let { arr ->
                    val list = mutableListOf<IncomeCategoryEntity>()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        list.add(IncomeCategoryEntity(o.getLong("id"), o.getString("nameEn"), o.getString("nameBn"), o.getString("iconKey"), o.getLong("colorHex"), o.optBoolean("isCustom"), o.optInt("sortOrder")))
                    }
                    list.forEach { db.referenceDao().insertIncomeCategory(it); restoredCount++ }
                }
                root.optJSONArray("expense_categories")?.let { arr ->
                    val list = mutableListOf<ExpenseCategoryEntity>()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        list.add(ExpenseCategoryEntity(o.getLong("id"), o.getString("nameEn"), o.getString("nameBn"), o.getString("iconKey"), o.getLong("colorHex"), o.optBoolean("isCustom"), o.optInt("sortOrder")))
                    }
                    list.forEach { db.referenceDao().insertExpenseCategory(it); restoredCount++ }
                }
                // Transactions
                root.optJSONArray("transactions")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.transactionDao().insert(
                            TransactionEntity(
                                id = o.getLong("id"),
                                type = o.getString("type"),
                                title = o.getString("title"),
                                amountMinor = o.getLong("amountMinor"),
                                currencyCode = o.getString("currencyCode"),
                                baseCurrencyCode = o.getString("baseCurrencyCode"),
                                rateSnapshotDecimal = o.optString("rateSnapshotDecimal").ifEmpty { null },
                                baseAmountMinor = if (o.isNull("baseAmountMinor")) null else o.getLong("baseAmountMinor"),
                                categoryId = if (o.isNull("categoryId")) null else o.getLong("categoryId"),
                                categoryNameSnapshot = o.optString("categoryNameSnapshot"),
                                paymentMethod = o.optString("paymentMethod", "Cash"),
                                description = o.optString("description"),
                                tags = o.optString("tags"),
                                dateMs = o.getLong("dateMs"),
                                linkedModule = o.optString("linkedModule").ifEmpty { null },
                                linkedRecordId = if (o.isNull("linkedRecordId")) null else o.getLong("linkedRecordId"),
                                createdAtMs = o.optLong("createdAtMs"),
                                updatedAtMs = o.optLong("updatedAtMs")
                            )
                        ); restoredCount++
                    }
                }
                // Transaction Attachments
                root.optJSONArray("transaction_attachments")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val fname = File(o.getString("filePath")).name
                        val path = restoredImages[fname] ?: o.getString("filePath")
                        val tname = File(o.getString("thumbnailPath")).name
                        val tpath = File(thumbsDir, tname).absolutePath
                        db.transactionDao().insertAttachment(
                            TransactionAttachmentEntity(
                                id = o.getLong("id"),
                                transactionId = o.getLong("transactionId"),
                                filePath = path,
                                thumbnailPath = tpath,
                                caption = o.optString("caption"),
                                category = o.optString("category", "receipt"),
                                rotationDeg = o.optInt("rotationDeg"),
                                fileSizeBytes = o.optLong("fileSizeBytes"),
                                createdAtMs = o.optLong("createdAtMs")
                            )
                        ); restoredCount++
                    }
                }
                // Rent
                root.optJSONArray("rent_records")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.rentDao().insertRecord(
                            RentRecordEntity(
                                o.getLong("id"), o.getString("propertyName"), o.optString("landlordName"),
                                o.getString("billingMonth"), o.getLong("monthlyRentMinor"),
                                o.optLong("previousDueMinor"), o.optLong("advanceAppliedMinor"),
                                o.optLong("paidMinor"), o.getString("currencyCode"), o.getLong("dueDateMs"),
                                if (o.isNull("lastPaymentDateMs")) null else o.getLong("lastPaymentDateMs"),
                                o.optBoolean("isPaid"), o.optString("notes"),
                                o.optString("receiptPath").ifEmpty { null }?.let { restoredImages[File(it).name] ?: it },
                                o.optLong("createdAtMs")
                            )
                        ); restoredCount++
                    }
                }
                root.optJSONArray("rent_payments")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.rentDao().insertPayment(
                            RentPaymentEntity(
                                o.getLong("id"), o.getLong("rentRecordId"), o.getLong("amountMinor"),
                                o.getString("currencyCode"), o.getLong("paymentDateMs"), o.optBoolean("isAdvance"),
                                o.optString("paymentMethod", "Cash"), o.optString("note"),
                                o.optString("receiptPath").ifEmpty { null },
                                if (o.isNull("linkedTransactionId")) null else o.getLong("linkedTransactionId")
                            )
                        ); restoredCount++
                    }
                }
                // Bills
                root.optJSONArray("bills")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.billDao().insertBill(
                            BillEntity(
                                o.getLong("id"), o.getString("billName"), o.getString("billType"),
                                o.optString("providerName"), o.getString("billingMonth"),
                                o.getLong("amountMinor"), o.optLong("paidMinor"),
                                o.getString("currencyCode"), o.getLong("dueDateMs"),
                                if (o.isNull("paymentDateMs")) null else o.getLong("paymentDateMs"),
                                o.optBoolean("isPaid"), o.optBoolean("isRecurring"),
                                o.optString("receiptPath").ifEmpty { null }?.let { restoredImages[File(it).name] ?: it },
                                o.optString("note"), o.optLong("createdAtMs")
                            )
                        ); restoredCount++
                    }
                }
                // Market
                root.optJSONArray("market_records")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.marketDao().insertRecord(
                            MarketRecordEntity(
                                o.getLong("id"), o.getString("title"), o.optString("shopName"),
                                o.optString("category", "Grocery"), o.getLong("shoppingDateMs"),
                                o.getLong("totalMinor"), o.getString("currencyCode"),
                                o.optString("receiptPath").ifEmpty { null }?.let { restoredImages[File(it).name] ?: it },
                                o.optString("note"),
                                if (o.isNull("linkedTransactionId")) null else o.getLong("linkedTransactionId"),
                                o.optLong("createdAtMs")
                            )
                        ); restoredCount++
                    }
                }
                root.optJSONArray("market_items")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.marketDao().insertItem(
                            MarketItemEntity(
                                o.getLong("id"), o.getLong("marketRecordId"), o.getString("productName"),
                                o.getString("quantityDecimal"), o.getString("unit"),
                                o.getLong("unitPriceMinor"), o.getLong("totalPriceMinor"), o.optBoolean("isChecked", true)
                            )
                        ); restoredCount++
                    }
                }
                // Loans
                root.optJSONArray("loans")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.loanDao().insertLoan(
                            LoanEntity(
                                o.getLong("id"), o.getString("direction"), o.getString("personName"),
                                o.optString("phone"), o.getLong("principalMinor"), o.optLong("settledMinor"),
                                o.getString("currencyCode"), o.getLong("startDateMs"),
                                if (o.isNull("dueDateMs")) null else o.getLong("dueDateMs"),
                                o.optBoolean("isSettled"), o.optString("notes"),
                                if (o.isNull("initialTransactionId")) null else o.getLong("initialTransactionId"),
                                o.optLong("createdAtMs")
                            )
                        ); restoredCount++
                    }
                }
                root.optJSONArray("loan_payments")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.loanDao().insertPayment(
                            LoanPaymentEntity(
                                o.getLong("id"), o.getLong("loanId"), o.getLong("amountMinor"),
                                o.getString("currencyCode"), o.getLong("paymentDateMs"), o.optString("note"),
                                if (o.isNull("linkedTransactionId")) null else o.getLong("linkedTransactionId")
                            )
                        ); restoredCount++
                    }
                }
                // Savings
                root.optJSONArray("savings_goals")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.savingsDao().insertGoal(
                            SavingsGoalEntity(
                                o.getLong("id"), o.getString("name"), o.getLong("targetMinor"),
                                o.getLong("currentMinor"), o.getString("currencyCode"), o.getLong("startDateMs"),
                                if (o.isNull("targetDateMs")) null else o.getLong("targetDateMs"),
                                o.optLong("colorHex", 0xFF1565C0), o.optBoolean("isCompleted"),
                                o.optString("note"), o.optLong("createdAtMs")
                            )
                        ); restoredCount++
                    }
                }
                root.optJSONArray("savings_transactions")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.savingsDao().insertTransaction(
                            SavingsTransactionEntity(
                                o.getLong("id"), o.getLong("goalId"), o.getString("type"),
                                o.getLong("amountMinor"), o.getString("currencyCode"), o.getLong("dateMs"),
                                o.optString("note"),
                                if (o.isNull("linkedTransactionId")) null else o.getLong("linkedTransactionId")
                            )
                        ); restoredCount++
                    }
                }
                // Budgets
                root.optJSONArray("budgets")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.budgetDao().upsert(
                            BudgetEntity(
                                o.getLong("id"), o.getString("yearMonth"), o.getString("scopeKey"),
                                o.getString("displayName"), o.getLong("limitMinor"), o.getString("currencyCode"),
                                o.optInt("warningPercent", 80),
                                if (o.isNull("categoryId")) null else o.getLong("categoryId")
                            )
                        ); restoredCount++
                    }
                }
                // Notes & attachments
                root.optJSONArray("notes")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.noteDao().insert(
                            NoteEntity(
                                o.getLong("id"), o.getString("title"), o.optString("content"),
                                o.optString("category", "Personal"), o.optLong("colorHex"),
                                o.optBoolean("isPinned"), o.optBoolean("isFavorite"),
                                o.optBoolean("isArchived"), o.optBoolean("isDeleted"),
                                if (o.isNull("deletedAtMs")) null else o.getLong("deletedAtMs"),
                                o.optBoolean("isLocked"), o.optLong("createdAtMs"), o.optLong("updatedAtMs")
                            )
                        ); restoredCount++
                    }
                }
                root.optJSONArray("note_attachments")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val fname = File(o.getString("filePath")).name
                        val path = restoredImages[fname] ?: o.getString("filePath")
                        val tname = File(o.getString("thumbnailPath")).name
                        db.noteDao().insertAttachment(
                            NoteAttachmentEntity(
                                o.getLong("id"), o.getLong("noteId"), path,
                                File(thumbsDir, tname).absolutePath, o.optInt("rotationDeg"),
                                o.optLong("fileSizeBytes"), o.optLong("createdAtMs")
                            )
                        ); restoredCount++
                    }
                }
                // Reminders
                root.optJSONArray("reminders")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.reminderDao().insert(
                            ReminderEntity(
                                o.getLong("id"), o.getString("title"), o.optString("message"),
                                o.optString("type", "CUSTOM"), o.getLong("triggerAtMs"),
                                o.optString("repeatRule", "NONE"), o.optBoolean("isEnabled", true),
                                o.optString("linkedModule").ifEmpty { null },
                                if (o.isNull("linkedRecordId")) null else o.getLong("linkedRecordId"),
                                o.optLong("createdAtMs")
                            )
                        ); restoredCount++
                    }
                }
            }
            BackupResult(true, recordCount = restoredCount, attachmentCount = restoredImages.size)
        } catch (e: Exception) {
            BackupResult(false, error = e.message ?: "Restore failed")
        }
    }

    private suspend fun serializeDatabaseToJson(): Pair<String, Int> {
        var count = 0
        val root = JSONObject()

        val rates = db.referenceDao().getAllExchangeRatesOnce()
        root.put("exchange_rates", JSONArray().apply {
            rates.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id); put("fromCode", r.fromCode); put("toCode", r.toCode)
                    put("rateDecimal", r.rateDecimal); put("source", r.source)
                    put("effectiveAtMs", r.effectiveAtMs); put("note", r.note)
                }); count++
            }
        })

        val txs = db.transactionDao().getAllOnce()
        root.put("transactions", JSONArray().apply {
            txs.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id); put("type", t.type); put("title", t.title)
                    put("amountMinor", t.amountMinor); put("currencyCode", t.currencyCode)
                    put("baseCurrencyCode", t.baseCurrencyCode)
                    put("rateSnapshotDecimal", t.rateSnapshotDecimal ?: "")
                    put("baseAmountMinor", t.baseAmountMinor ?: JSONObject.NULL)
                    put("categoryId", t.categoryId ?: JSONObject.NULL)
                    put("categoryNameSnapshot", t.categoryNameSnapshot)
                    put("paymentMethod", t.paymentMethod); put("description", t.description)
                    put("tags", t.tags); put("dateMs", t.dateMs)
                    put("linkedModule", t.linkedModule ?: "")
                    put("linkedRecordId", t.linkedRecordId ?: JSONObject.NULL)
                    put("createdAtMs", t.createdAtMs); put("updatedAtMs", t.updatedAtMs)
                }); count++
            }
        })

        val txAtts = db.transactionDao().getAllAttachmentsOnce()
        root.put("transaction_attachments", JSONArray().apply {
            txAtts.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id); put("transactionId", a.transactionId); put("filePath", a.filePath)
                    put("thumbnailPath", a.thumbnailPath); put("caption", a.caption)
                    put("category", a.category); put("rotationDeg", a.rotationDeg)
                    put("fileSizeBytes", a.fileSizeBytes); put("createdAtMs", a.createdAtMs)
                }); count++
            }
        })

        root.put("rent_records", JSONArray().apply {
            db.rentDao().getAllOnce().forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id); put("propertyName", r.propertyName); put("landlordName", r.landlordName)
                    put("billingMonth", r.billingMonth); put("monthlyRentMinor", r.monthlyRentMinor)
                    put("previousDueMinor", r.previousDueMinor); put("advanceAppliedMinor", r.advanceAppliedMinor)
                    put("paidMinor", r.paidMinor); put("currencyCode", r.currencyCode); put("dueDateMs", r.dueDateMs)
                    put("lastPaymentDateMs", r.lastPaymentDateMs ?: JSONObject.NULL)
                    put("isPaid", r.isPaid); put("notes", r.notes); put("receiptPath", r.receiptPath ?: "")
                    put("createdAtMs", r.createdAtMs)
                }); count++
            }
        })

        root.put("rent_payments", JSONArray().apply {
            db.rentDao().getAllPaymentsOnce().forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id); put("rentRecordId", p.rentRecordId); put("amountMinor", p.amountMinor)
                    put("currencyCode", p.currencyCode); put("paymentDateMs", p.paymentDateMs)
                    put("isAdvance", p.isAdvance); put("paymentMethod", p.paymentMethod)
                    put("note", p.note); put("receiptPath", p.receiptPath ?: "")
                    put("linkedTransactionId", p.linkedTransactionId ?: JSONObject.NULL)
                }); count++
            }
        })

        root.put("bills", JSONArray().apply {
            db.billDao().getAllOnce().forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id); put("billName", b.billName); put("billType", b.billType)
                    put("providerName", b.providerName); put("billingMonth", b.billingMonth)
                    put("amountMinor", b.amountMinor); put("paidMinor", b.paidMinor)
                    put("currencyCode", b.currencyCode); put("dueDateMs", b.dueDateMs)
                    put("paymentDateMs", b.paymentDateMs ?: JSONObject.NULL)
                    put("isPaid", b.isPaid); put("isRecurring", b.isRecurring)
                    put("receiptPath", b.receiptPath ?: ""); put("note", b.note); put("createdAtMs", b.createdAtMs)
                }); count++
            }
        })

        root.put("market_records", JSONArray().apply {
            db.marketDao().getAllRecordsOnce().forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id); put("title", m.title); put("shopName", m.shopName)
                    put("category", m.category); put("shoppingDateMs", m.shoppingDateMs)
                    put("totalMinor", m.totalMinor); put("currencyCode", m.currencyCode)
                    put("receiptPath", m.receiptPath ?: ""); put("note", m.note)
                    put("linkedTransactionId", m.linkedTransactionId ?: JSONObject.NULL); put("createdAtMs", m.createdAtMs)
                }); count++
            }
        })

        root.put("market_items", JSONArray().apply {
            db.marketDao().getAllItemsOnce().forEach { i ->
                put(JSONObject().apply {
                    put("id", i.id); put("marketRecordId", i.marketRecordId); put("productName", i.productName)
                    put("quantityDecimal", i.quantityDecimal); put("unit", i.unit)
                    put("unitPriceMinor", i.unitPriceMinor); put("totalPriceMinor", i.totalPriceMinor)
                    put("isChecked", i.isChecked)
                }); count++
            }
        })

        root.put("loans", JSONArray().apply {
            db.loanDao().getAllOnce().forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id); put("direction", l.direction); put("personName", l.personName)
                    put("phone", l.phone); put("principalMinor", l.principalMinor); put("settledMinor", l.settledMinor)
                    put("currencyCode", l.currencyCode); put("startDateMs", l.startDateMs)
                    put("dueDateMs", l.dueDateMs ?: JSONObject.NULL); put("isSettled", l.isSettled)
                    put("notes", l.notes); put("initialTransactionId", l.initialTransactionId ?: JSONObject.NULL)
                    put("createdAtMs", l.createdAtMs)
                }); count++
            }
        })

        root.put("loan_payments", JSONArray().apply {
            db.loanDao().getAllPaymentsOnce().forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id); put("loanId", p.loanId); put("amountMinor", p.amountMinor)
                    put("currencyCode", p.currencyCode); put("paymentDateMs", p.paymentDateMs)
                    put("note", p.note); put("linkedTransactionId", p.linkedTransactionId ?: JSONObject.NULL)
                }); count++
            }
        })

        root.put("savings_goals", JSONArray().apply {
            db.savingsDao().getAllGoalsOnce().forEach { g ->
                put(JSONObject().apply {
                    put("id", g.id); put("name", g.name); put("targetMinor", g.targetMinor)
                    put("currentMinor", g.currentMinor); put("currencyCode", g.currencyCode)
                    put("startDateMs", g.startDateMs); put("targetDateMs", g.targetDateMs ?: JSONObject.NULL)
                    put("colorHex", g.colorHex); put("isCompleted", g.isCompleted)
                    put("note", g.note); put("createdAtMs", g.createdAtMs)
                }); count++
            }
        })

        root.put("savings_transactions", JSONArray().apply {
            db.savingsDao().getAllTransactionsOnce().forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id); put("goalId", s.goalId); put("type", s.type)
                    put("amountMinor", s.amountMinor); put("currencyCode", s.currencyCode)
                    put("dateMs", s.dateMs); put("note", s.note)
                    put("linkedTransactionId", s.linkedTransactionId ?: JSONObject.NULL)
                }); count++
            }
        })

        root.put("budgets", JSONArray().apply {
            db.budgetDao().getAllOnce().forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id); put("yearMonth", b.yearMonth); put("scopeKey", b.scopeKey)
                    put("displayName", b.displayName); put("limitMinor", b.limitMinor)
                    put("currencyCode", b.currencyCode); put("warningPercent", b.warningPercent)
                    put("categoryId", b.categoryId ?: JSONObject.NULL)
                }); count++
            }
        })

        root.put("notes", JSONArray().apply {
            db.noteDao().getAllOnce().forEach { n ->
                put(JSONObject().apply {
                    put("id", n.id); put("title", n.title); put("content", n.content)
                    put("category", n.category); put("colorHex", n.colorHex)
                    put("isPinned", n.isPinned); put("isFavorite", n.isFavorite)
                    put("isArchived", n.isArchived); put("isDeleted", n.isDeleted)
                    put("deletedAtMs", n.deletedAtMs ?: JSONObject.NULL); put("isLocked", n.isLocked)
                    put("createdAtMs", n.createdAtMs); put("updatedAtMs", n.updatedAtMs)
                }); count++
            }
        })

        root.put("note_attachments", JSONArray().apply {
            db.noteDao().getAllAttachmentsOnce().forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id); put("noteId", a.noteId); put("filePath", a.filePath)
                    put("thumbnailPath", a.thumbnailPath); put("rotationDeg", a.rotationDeg)
                    put("fileSizeBytes", a.fileSizeBytes); put("createdAtMs", a.createdAtMs)
                }); count++
            }
        })

        root.put("reminders", JSONArray().apply {
            db.reminderDao().getAllOnce().forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id); put("title", r.title); put("message", r.message)
                    put("type", r.type); put("triggerAtMs", r.triggerAtMs); put("repeatRule", r.repeatRule)
                    put("isEnabled", r.isEnabled); put("linkedModule", r.linkedModule ?: "")
                    put("linkedRecordId", r.linkedRecordId ?: JSONObject.NULL); put("createdAtMs", r.createdAtMs)
                }); count++
            }
        })

        return root.toString() to count
    }

    private fun readAll(zis: ZipInputStream): ByteArray {
        val baos = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var n: Int
        while (zis.read(buf).also { n = it } != -1) {
            baos.write(buf, 0, n)
        }
        return baos.toByteArray()
    }

    private fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
