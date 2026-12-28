package com.example.core

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.data.db.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class SimpleTransferResult(
    val success: Boolean,
    val transactionsCount: Int = 0,
    val notesCount: Int = 0,
    val budgetsCount: Int = 0,
    val error: String? = null
)

/**
 * Lightweight, zero-permission SAF JSON & CSV exporter/importer for
 * financial records (transactions), personal notes, and monthly budgets.
 */
class JsonCsvBackupHelper(
    private val context: Context,
    private val db: AppDatabase
) {

    suspend fun exportJson(uri: Uri): SimpleTransferResult = withContext(Dispatchers.IO) {
        try {
            val txs = db.transactionDao().getAllOnce()
            val notes = db.noteDao().getAllOnce()
            val budgets = db.budgetDao().getAllOnce()

            val root = JSONObject().apply {
                put("app", "NoteBook Mini")
                put("version", "2.0.1")
                put("exportedAtMs", System.currentTimeMillis())

                put("transactions", JSONArray().apply {
                    txs.forEach { t ->
                        put(JSONObject().apply {
                            put("type", t.type)
                            put("title", t.title)
                            put("amountMinor", t.amountMinor)
                            put("currencyCode", t.currencyCode)
                            put("baseCurrencyCode", t.baseCurrencyCode)
                            put("rateSnapshotDecimal", t.rateSnapshotDecimal ?: JSONObject.NULL)
                            put("baseAmountMinor", t.baseAmountMinor ?: JSONObject.NULL)
                            put("categoryNameSnapshot", t.categoryNameSnapshot)
                            put("paymentMethod", t.paymentMethod)
                            put("description", t.description)
                            put("tags", t.tags)
                            put("dateMs", t.dateMs)
                            put("linkedModule", t.linkedModule ?: JSONObject.NULL)
                        })
                    }
                })

                put("notes", JSONArray().apply {
                    notes.forEach { n ->
                        put(JSONObject().apply {
                            put("title", n.title)
                            put("content", n.content)
                            put("category", n.category)
                            put("isPinned", n.isPinned)
                            put("isFavorite", n.isFavorite)
                            put("isArchived", n.isArchived)
                            put("isDeleted", n.isDeleted)
                            put("isLocked", n.isLocked)
                            put("createdAtMs", n.createdAtMs)
                            put("updatedAtMs", n.updatedAtMs)
                        })
                    }
                })

                put("budgets", JSONArray().apply {
                    budgets.forEach { b ->
                        put(JSONObject().apply {
                            put("yearMonth", b.yearMonth)
                            put("scopeKey", b.scopeKey)
                            put("displayName", b.displayName)
                            put("limitMinor", b.limitMinor)
                            put("currencyCode", b.currencyCode)
                            put("warningPercent", b.warningPercent)
                        })
                    }
                })
            }

            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(root.toString(2).toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: return@withContext SimpleTransferResult(false, error = "Cannot open output file")

            SimpleTransferResult(
                success = true,
                transactionsCount = txs.size,
                notesCount = notes.size,
                budgetsCount = budgets.size
            )
        } catch (e: Exception) {
            SimpleTransferResult(false, error = e.message ?: "JSON export failed")
        }
    }

    suspend fun importJson(uri: Uri): SimpleTransferResult = withContext(Dispatchers.IO) {
        try {
            val raw = context.contentResolver.openInputStream(uri)?.use {
                it.bufferedReader(Charsets.UTF_8).readText()
            } ?: return@withContext SimpleTransferResult(false, error = "Cannot read file")

            val root = JSONObject(raw)
            val txArr = root.optJSONArray("transactions") ?: JSONArray()
            val noteArr = root.optJSONArray("notes") ?: JSONArray()
            val budgetArr = root.optJSONArray("budgets") ?: JSONArray()

            var txCount = 0
            var noteCount = 0
            var budgetCount = 0

            db.withTransaction {
                for (i in 0 until txArr.length()) {
                    val o = txArr.getJSONObject(i)
                    val entity = TransactionEntity(
                        id = 0L,
                        type = o.optString("type", TxType.EXPENSE),
                        title = o.optString("title", "Imported Entry"),
                        amountMinor = o.optLong("amountMinor", 0L),
                        currencyCode = o.optString("currencyCode", "BDT"),
                        baseCurrencyCode = o.optString("baseCurrencyCode", o.optString("currencyCode", "BDT")),
                        rateSnapshotDecimal = o.optString("rateSnapshotDecimal").takeIf { it.isNotBlank() && it != "null" },
                        baseAmountMinor = if (o.has("baseAmountMinor") && !o.isNull("baseAmountMinor")) o.optLong("baseAmountMinor") else null,
                        categoryNameSnapshot = o.optString("categoryNameSnapshot", ""),
                        paymentMethod = o.optString("paymentMethod", "Cash"),
                        description = o.optString("description", ""),
                        tags = o.optString("tags", ""),
                        dateMs = o.optLong("dateMs", System.currentTimeMillis()),
                        linkedModule = o.optString("linkedModule").takeIf { it.isNotBlank() && it != "null" }
                    )
                    if (entity.amountMinor > 0L) {
                        db.transactionDao().insert(entity)
                        txCount++
                    }
                }

                for (i in 0 until noteArr.length()) {
                    val o = noteArr.getJSONObject(i)
                    val now = System.currentTimeMillis()
                    db.noteDao().insert(
                        NoteEntity(
                            id = 0L,
                            title = o.optString("title", "Imported Note"),
                            content = o.optString("content", ""),
                            category = o.optString("category", "Personal"),
                            isPinned = o.optBoolean("isPinned", false),
                            isFavorite = o.optBoolean("isFavorite", false),
                            isArchived = o.optBoolean("isArchived", false),
                            isDeleted = o.optBoolean("isDeleted", false),
                            isLocked = o.optBoolean("isLocked", false),
                            createdAtMs = o.optLong("createdAtMs", now),
                            updatedAtMs = o.optLong("updatedAtMs", now)
                        )
                    )
                    noteCount++
                }

                for (i in 0 until budgetArr.length()) {
                    val o = budgetArr.getJSONObject(i)
                    val ym = o.optString("yearMonth", "")
                    val limit = o.optLong("limitMinor", 0L)
                    if (ym.isNotBlank() && limit > 0L) {
                        db.budgetDao().upsert(
                            BudgetEntity(
                                id = 0L,
                                yearMonth = ym,
                                scopeKey = o.optString("scopeKey", "OVERALL"),
                                displayName = o.optString("displayName", "Monthly Budget"),
                                limitMinor = limit,
                                currencyCode = o.optString("currencyCode", "BDT"),
                                warningPercent = o.optInt("warningPercent", 80).coerceIn(50, 100)
                            )
                        )
                        budgetCount++
                    }
                }
            }

            SimpleTransferResult(true, txCount, noteCount, budgetCount)
        } catch (e: Exception) {
            SimpleTransferResult(false, error = e.message ?: "Invalid JSON backup file")
        }
    }

    suspend fun exportCsv(uri: Uri, currenciesByCode: Map<String, CurrencyEntity>): SimpleTransferResult =
        withContext(Dispatchers.IO) {
            try {
                val txs = db.transactionDao().getAllOnce()
                val notes = db.noteDao().getAllOnce()

                val sb = StringBuilder()
                sb.appendLine("RecordType,Date,TypeOrCategory,Title,Amount,Currency,PaymentMethod,Description,Tags,Pinned,Favorite")

                for (t in txs) {
                    val dec = currenciesByCode[t.currencyCode]?.decimalDigits ?: 2
                    val amtMajor = Money.formatInputString(t.amountMinor, dec)
                    sb.appendLine(
                        listOf(
                            "TRANSACTION",
                            DateUtil.formatDate(t.dateMs, "yyyy-MM-dd", false),
                            csvEsc(t.type + "|" + t.categoryNameSnapshot),
                            csvEsc(t.title),
                            amtMajor,
                            t.currencyCode,
                            csvEsc(t.paymentMethod),
                            csvEsc(t.description),
                            csvEsc(t.tags),
                            "false",
                            "false"
                        ).joinToString(",")
                    )
                }

                for (n in notes) {
                    sb.appendLine(
                        listOf(
                            "NOTE",
                            DateUtil.formatDate(n.updatedAtMs, "yyyy-MM-dd", false),
                            csvEsc(n.category),
                            csvEsc(n.title),
                            "0",
                            "",
                            "",
                            csvEsc(n.content),
                            "",
                            n.isPinned.toString(),
                            n.isFavorite.toString()
                        ).joinToString(",")
                    )
                }

                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(sb.toString().toByteArray(Charsets.UTF_8))
                    out.flush()
                } ?: return@withContext SimpleTransferResult(false, error = "Cannot open output file")

                SimpleTransferResult(true, transactionsCount = txs.size, notesCount = notes.size)
            } catch (e: Exception) {
                SimpleTransferResult(false, error = e.message ?: "CSV export failed")
            }
        }

    suspend fun importCsv(uri: Uri, currenciesByCode: Map<String, CurrencyEntity>, baseCurrency: String): SimpleTransferResult =
        withContext(Dispatchers.IO) {
            try {
                val content = context.contentResolver.openInputStream(uri)?.use {
                    it.bufferedReader(Charsets.UTF_8).readText()
                } ?: return@withContext SimpleTransferResult(false, error = "Cannot read CSV file")

                val lines = content.lineSequence().map { it.trimEnd('\r') }.filter { it.isNotBlank() }.toList()
                if (lines.size < 2) return@withContext SimpleTransferResult(false, error = "CSV file has no data rows")

                var txCount = 0
                var noteCount = 0
                val now = System.currentTimeMillis()

                db.withTransaction {
                    for (line in lines.drop(1)) {
                        val cols = parseCsvLine(line)
                        if (cols.size < 4) continue
                        val kind = cols[0].trim().uppercase()
                        val dateMs = parseIsoDate(cols.getOrNull(1) ?: "") ?: now
                        val typeOrCat = cols.getOrNull(2) ?: ""
                        val title = cols.getOrNull(3) ?: "Imported"

                        if (kind == "NOTE") {
                            db.noteDao().insert(
                                NoteEntity(
                                    title = title.ifBlank { "Note" },
                                    content = cols.getOrNull(7) ?: "",
                                    category = typeOrCat.ifBlank { "Personal" },
                                    isPinned = cols.getOrNull(9)?.toBooleanStrictOrNull() ?: false,
                                    isFavorite = cols.getOrNull(10)?.toBooleanStrictOrNull() ?: false,
                                    createdAtMs = dateMs,
                                    updatedAtMs = dateMs
                                )
                            )
                            noteCount++
                        } else {
                            // Supports both unified NoteBook Mini CSV and generic Date,Type,Title... CSV
                            val (txType, catName) = if (typeOrCat.contains("|")) {
                                val parts = typeOrCat.split("|", limit = 2)
                                parts[0].ifBlank { TxType.EXPENSE } to (parts.getOrNull(1) ?: "")
                            } else {
                                (if (typeOrCat.equals("INCOME", true)) TxType.INCOME else TxType.EXPENSE) to typeOrCat
                            }
                            val curCode = cols.getOrNull(5)?.ifBlank { baseCurrency } ?: baseCurrency
                            val dec = currenciesByCode[curCode]?.decimalDigits ?: 2
                            val minor = Money.parseToMinor(cols.getOrNull(4) ?: "0", dec) ?: 0L
                            if (minor > 0L) {
                                db.transactionDao().insert(
                                    TransactionEntity(
                                        type = txType,
                                        title = title.ifBlank { catName.ifBlank { txType } },
                                        amountMinor = minor,
                                        currencyCode = curCode,
                                        baseCurrencyCode = baseCurrency,
                                        rateSnapshotDecimal = if (curCode == baseCurrency) "1" else null,
                                        baseAmountMinor = if (curCode == baseCurrency) minor else null,
                                        categoryNameSnapshot = catName,
                                        paymentMethod = cols.getOrNull(6)?.ifBlank { "Cash" } ?: "Cash",
                                        description = cols.getOrNull(7) ?: "",
                                        tags = cols.getOrNull(8) ?: "",
                                        dateMs = dateMs
                                    )
                                )
                                txCount++
                            }
                        }
                    }
                }

                SimpleTransferResult(true, transactionsCount = txCount, notesCount = noteCount)
            } catch (e: Exception) {
                SimpleTransferResult(false, error = e.message ?: "CSV import failed")
            }
        }

    private fun csvEsc(s: String): String = "\"${s.replace("\"", "\"\"")}\""

    private fun parseIsoDate(dateStr: String): Long? = try {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        sdf.parse(dateStr.trim())?.time
    } catch (_: Exception) {
        null
    }

    /** RFC-4180 aware CSV line parser handling quoted commas and escaped double quotes. */
    internal fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    cur.append('"')
                    i++
                }
                c == '"' -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> {
                    result.add(cur.toString())
                    cur.setLength(0)
                }
                else -> cur.append(c)
            }
            i++
        }
        result.add(cur.toString())
        return result
    }
}
