package com.example.data.repo

import android.content.Context
import androidx.room.withTransaction
import com.example.core.DateUtil
import com.example.core.Money
import com.example.core.StorageManager
import com.example.data.db.*
import com.example.reminder.ReminderScheduler
import kotlinx.coroutines.flow.Flow

/**
 * Single offline repository coordinating atomic multi-table Room transactions,
 * exchange rate snapshots, reference-counted attachment deletions, and non-double-counting
 * links between Rent, Bills, Market, Loans, Savings, and the main Transactions ledger.
 */
class FinanceRepository(
    private val context: Context,
    private val db: AppDatabase,
    val storage: StorageManager
) {
    // Reactive Flows
    val currencies: Flow<List<CurrencyEntity>> = db.referenceDao().observeCurrencies()
    val countries: Flow<List<CountryEntity>> = db.referenceDao().observeCountries()
    val exchangeRates: Flow<List<ExchangeRateEntity>> = db.referenceDao().observeExchangeRates()
    val incomeCategories: Flow<List<IncomeCategoryEntity>> = db.referenceDao().observeIncomeCategories()
    val expenseCategories: Flow<List<ExpenseCategoryEntity>> = db.referenceDao().observeExpenseCategories()

    val allTransactions: Flow<List<TransactionEntity>> = db.transactionDao().observeAll()
    val allTxAttachments: Flow<List<TransactionAttachmentEntity>> = db.transactionDao().observeAllAttachments()

    val rentRecords: Flow<List<RentRecordEntity>> = db.rentDao().observeAll()
    val rentPayments: Flow<List<RentPaymentEntity>> = db.rentDao().observeAllPayments()

    val bills: Flow<List<BillEntity>> = db.billDao().observeAll()

    val marketRecords: Flow<List<MarketRecordEntity>> = db.marketDao().observeRecords()
    val allMarketItems: Flow<List<MarketItemEntity>> = db.marketDao().observeAllItems()

    val loans: Flow<List<LoanEntity>> = db.loanDao().observeAll()
    val loanPayments: Flow<List<LoanPaymentEntity>> = db.loanDao().observeAllPayments()

    val savingsGoals: Flow<List<SavingsGoalEntity>> = db.savingsDao().observeGoals()
    val savingsTransactions: Flow<List<SavingsTransactionEntity>> = db.savingsDao().observeAllTransactions()

    val budgets: Flow<List<BudgetEntity>> = db.budgetDao().observeAll()

    val notes: Flow<List<NoteEntity>> = db.noteDao().observeAll()
    val noteAttachments: Flow<List<NoteAttachmentEntity>> = db.noteDao().observeAllAttachments()

    val reminders: Flow<List<ReminderEntity>> = db.reminderDao().observeAll()
    val backupHistory: Flow<List<BackupHistoryEntity>> = db.backupAndSettingsDao().observeBackups()

    fun observeTransaction(id: Long): Flow<TransactionEntity?> = db.transactionDao().observeById(id)
    fun observeTxAttachments(txId: Long): Flow<List<TransactionAttachmentEntity>> = db.transactionDao().observeAttachmentsFor(txId)
    fun observeRentPayments(recordId: Long): Flow<List<RentPaymentEntity>> = db.rentDao().observePayments(recordId)
    fun observeBillPayments(billId: Long): Flow<List<BillPaymentEntity>> = db.billDao().observePayments(billId)
    fun observeMarketItems(recordId: Long): Flow<List<MarketItemEntity>> = db.marketDao().observeItems(recordId)
    fun observeLoanPayments(loanId: Long): Flow<List<LoanPaymentEntity>> = db.loanDao().observePayments(loanId)
    fun observeSavingsTx(goalId: Long): Flow<List<SavingsTransactionEntity>> = db.savingsDao().observeTransactions(goalId)
    fun observeNoteAttachments(noteId: Long): Flow<List<NoteAttachmentEntity>> = db.noteDao().observeAttachmentsFor(noteId)

    suspend fun getLatestRateDecimal(fromCode: String, toCode: String): String? {
        if (fromCode == toCode) return "1"
        return db.referenceDao().getLatestRate(fromCode, toCode)?.rateDecimal
    }

    suspend fun saveExchangeRate(fromCode: String, toCode: String, rateDecimal: String, note: String = "") {
        db.referenceDao().insertExchangeRate(
            ExchangeRateEntity(
                fromCode = fromCode,
                toCode = toCode,
                rateDecimal = Money.toAsciiDigits(rateDecimal).trim(),
                source = "manual",
                effectiveAtMs = System.currentTimeMillis(),
                note = note
            )
        )
    }

    suspend fun deleteExchangeRate(id: Long) = db.referenceDao().deleteExchangeRate(id)

    suspend fun addIncomeCategory(nameEn: String, nameBn: String, iconKey: String = "category", colorHex: Long = 0xFF2E7D32): Long =
        db.referenceDao().insertIncomeCategory(IncomeCategoryEntity(nameEn = nameEn, nameBn = nameBn, iconKey = iconKey, colorHex = colorHex, isCustom = true, sortOrder = 99))

    suspend fun updateIncomeCategory(cat: IncomeCategoryEntity) = db.referenceDao().updateIncomeCategory(cat)
    suspend fun deleteIncomeCategory(cat: IncomeCategoryEntity) = db.referenceDao().deleteIncomeCategory(cat)

    suspend fun addExpenseCategory(nameEn: String, nameBn: String, iconKey: String = "category", colorHex: Long = 0xFF1565C0): Long =
        db.referenceDao().insertExpenseCategory(ExpenseCategoryEntity(nameEn = nameEn, nameBn = nameBn, iconKey = iconKey, colorHex = colorHex, isCustom = true, sortOrder = 99))

    suspend fun updateExpenseCategory(cat: ExpenseCategoryEntity) = db.referenceDao().updateExpenseCategory(cat)
    suspend fun deleteExpenseCategory(cat: ExpenseCategoryEntity) = db.referenceDao().deleteExpenseCategory(cat)

    /**
     * Builds a TransactionEntity with an immutable exchange rate snapshot.
     * Never alters historical snapshots when exchange rates change later.
     */
    suspend fun buildTransactionWithSnapshot(
        id: Long = 0L,
        type: String,
        title: String,
        amountMinor: Long,
        currencyCode: String,
        baseCurrencyCode: String,
        explicitRateDecimal: String? = null,
        categoryId: Long? = null,
        categoryNameSnapshot: String = "",
        paymentMethod: String = "Cash",
        description: String = "",
        tags: String = "",
        dateMs: Long = System.currentTimeMillis(),
        linkedModule: String? = null,
        linkedRecordId: Long? = null
    ): TransactionEntity {
        val rate = when {
            currencyCode == baseCurrencyCode -> "1"
            !explicitRateDecimal.isNullOrBlank() -> Money.toAsciiDigits(explicitRateDecimal).trim()
            else -> getLatestRateDecimal(currencyCode, baseCurrencyCode)
        }
        val fromDec = db.referenceDao().getCurrency(currencyCode)?.decimalDigits ?: 2
        val toDec = db.referenceDao().getCurrency(baseCurrencyCode)?.decimalDigits ?: 2
        val baseMinor = if (rate != null) {
            if (currencyCode == baseCurrencyCode) amountMinor
            else Money.convertMinor(amountMinor, fromDec, toDec, rate)
        } else null

        return TransactionEntity(
            id = id,
            type = type,
            title = title,
            amountMinor = amountMinor,
            currencyCode = currencyCode,
            baseCurrencyCode = baseCurrencyCode,
            rateSnapshotDecimal = rate,
            baseAmountMinor = baseMinor,
            categoryId = categoryId,
            categoryNameSnapshot = categoryNameSnapshot,
            paymentMethod = paymentMethod,
            description = description,
            tags = tags,
            dateMs = dateMs,
            linkedModule = linkedModule,
            linkedRecordId = linkedRecordId,
            updatedAtMs = System.currentTimeMillis()
        )
    }

    suspend fun saveTransaction(
        tx: TransactionEntity,
        newAttachments: List<Pair<String, String>> = emptyList(), // filePath to thumbPath
        attachmentCategory: String = "receipt"
    ): Long = db.withTransaction {
        val txId = if (tx.id == 0L) {
            db.transactionDao().insert(tx)
        } else {
            db.transactionDao().update(tx)
            tx.id
        }
        newAttachments.forEach { (path, thumb) ->
            val size = java.io.File(path).let { if (it.exists()) it.length() else 0L }
            db.transactionDao().insertAttachment(
                TransactionAttachmentEntity(
                    transactionId = txId,
                    filePath = path,
                    thumbnailPath = thumb,
                    category = attachmentCategory,
                    fileSizeBytes = size
                )
            )
        }
        txId
    }

    suspend fun deleteTransaction(id: Long) = db.withTransaction {
        val atts = db.transactionDao().getAttachmentsForOnce(id)
        db.transactionDao().deleteById(id)
        atts.forEach { deleteAttachmentFileIfUnreferenced(it.filePath, it.thumbnailPath) }
    }

    suspend fun addTransactionAttachment(txId: Long, filePath: String, thumbPath: String, category: String = "receipt", caption: String = "") {
        val size = java.io.File(filePath).let { if (it.exists()) it.length() else 0L }
        db.transactionDao().insertAttachment(
            TransactionAttachmentEntity(transactionId = txId, filePath = filePath, thumbnailPath = thumbPath, category = category, caption = caption, fileSizeBytes = size)
        )
    }

    suspend fun deleteTransactionAttachment(att: TransactionAttachmentEntity) = db.withTransaction {
        db.transactionDao().deleteAttachmentById(att.id)
        deleteAttachmentFileIfUnreferenced(att.filePath, att.thumbnailPath)
    }

    /**
     * Never deletes a local image file while ANY other transaction or note record still references it.
     */
    private suspend fun deleteAttachmentFileIfUnreferenced(filePath: String, thumbPath: String) {
        val txRefs = db.transactionDao().countTxAttachmentsByPath(filePath)
        val noteRefs = db.noteDao().countNoteAttachmentsByPath(filePath)
        if (txRefs == 0 && noteRefs == 0) {
            storage.deleteFileSafely(filePath)
            storage.deleteFileSafely(thumbPath)
        }
    }

    // --- RENT MODULE ---
    suspend fun addRentRecord(record: RentRecordEntity): Long = db.rentDao().insertRecord(record.copy(isPaid = false, paidMinor = 0L))
    suspend fun updateRentRecord(record: RentRecordEntity) = db.rentDao().updateRecord(record)
    suspend fun deleteRentRecord(id: Long) = db.rentDao().deleteRecord(id)

    suspend fun recordRentPayment(
        recordId: Long,
        amountMinor: Long,
        paymentDateMs: Long,
        isAdvance: Boolean,
        paymentMethod: String,
        note: String,
        baseCurrency: String,
        receiptPath: String? = null
    ) = db.withTransaction {
        val rec = db.rentDao().getById(recordId) ?: return@withTransaction
        val tx = buildTransactionWithSnapshot(
            type = TxType.EXPENSE,
            title = "Rent: ${rec.propertyName} (${rec.billingMonth})" + if (isAdvance) " [Advance]" else "",
            amountMinor = amountMinor,
            currencyCode = rec.currencyCode,
            baseCurrencyCode = baseCurrency,
            categoryNameSnapshot = "House Rent",
            paymentMethod = paymentMethod,
            description = note,
            dateMs = paymentDateMs,
            linkedModule = "rent",
            linkedRecordId = recordId
        )
        val txId = db.transactionDao().insert(tx)
        if (!receiptPath.isNullOrBlank()) {
            db.transactionDao().insertAttachment(TransactionAttachmentEntity(transactionId = txId, filePath = receiptPath, thumbnailPath = receiptPath, category = "rent"))
        }
        db.rentDao().insertPayment(
            RentPaymentEntity(
                rentRecordId = recordId,
                amountMinor = amountMinor,
                currencyCode = rec.currencyCode,
                paymentDateMs = paymentDateMs,
                isAdvance = isAdvance,
                paymentMethod = paymentMethod,
                note = note,
                receiptPath = receiptPath,
                linkedTransactionId = txId
            )
        )
        val newPaid = Money.safeAdd(rec.paidMinor, if (isAdvance) 0L else amountMinor)
        val newAdv = Money.safeAdd(rec.advanceAppliedMinor, if (isAdvance) amountMinor else 0L)
        val totalDue = Money.safeAdd(rec.monthlyRentMinor, rec.previousDueMinor)
        val paidTotal = Money.safeAdd(newPaid, newAdv)
        db.rentDao().updateRecord(
            rec.copy(
                paidMinor = newPaid,
                advanceAppliedMinor = newAdv,
                lastPaymentDateMs = paymentDateMs,
                isPaid = paidTotal >= totalDue
            )
        )
    }

    // --- BILLS MODULE (duplicate-safe!) ---
    suspend fun addBill(bill: BillEntity): Long {
        if (db.billDao().countDuplicate(bill.billType, bill.providerName, bill.billingMonth) > 0) {
            return -1L // Duplicate prevented
        }
        return db.billDao().insertBill(bill.copy(isPaid = false, paidMinor = 0L))
    }

    suspend fun generateRecurringBillsForMonth(targetMonth: String): Int = db.withTransaction {
        val all = db.billDao().getAllOnce()
        val recurringTemplates = all.filter { it.isRecurring }
            .distinctBy { "${it.billType}|${it.providerName}" }
        var created = 0
        for (tpl in recurringTemplates) {
            if (db.billDao().countDuplicate(tpl.billType, tpl.providerName, targetMonth) == 0) {
                val res = db.billDao().insertBill(
                    tpl.copy(
                        id = 0L,
                        billingMonth = targetMonth,
                        paidMinor = 0L,
                        paymentDateMs = null,
                        isPaid = false,
                        receiptPath = null,
                        createdAtMs = System.currentTimeMillis()
                    )
                )
                if (res > 0L) created++
            }
        }
        created
    }

    suspend fun recordBillPayment(
        billId: Long,
        amountMinor: Long,
        paymentDateMs: Long,
        paymentMethod: String,
        note: String,
        baseCurrency: String,
        receiptPath: String? = null
    ) = db.withTransaction {
        val bill = db.billDao().getById(billId) ?: return@withTransaction
        val tx = buildTransactionWithSnapshot(
            type = TxType.EXPENSE,
            title = "${bill.billName} (${bill.billingMonth})",
            amountMinor = amountMinor,
            currencyCode = bill.currencyCode,
            baseCurrencyCode = baseCurrency,
            categoryNameSnapshot = "${bill.billType} Bill",
            paymentMethod = paymentMethod,
            description = note,
            dateMs = paymentDateMs,
            linkedModule = "bill",
            linkedRecordId = billId
        )
        val txId = db.transactionDao().insert(tx)
        db.billDao().insertPayment(
            BillPaymentEntity(
                billId = billId,
                amountMinor = amountMinor,
                currencyCode = bill.currencyCode,
                paymentDateMs = paymentDateMs,
                paymentMethod = paymentMethod,
                note = note,
                receiptPath = receiptPath,
                linkedTransactionId = txId
            )
        )
        val newPaid = Money.safeAdd(bill.paidMinor, amountMinor)
        db.billDao().updateBill(
            bill.copy(
                paidMinor = newPaid,
                paymentDateMs = paymentDateMs,
                isPaid = newPaid >= bill.amountMinor,
                receiptPath = receiptPath ?: bill.receiptPath
            )
        )
    }

    suspend fun deleteBill(id: Long) = db.billDao().deleteBill(id)

    // --- MARKET MODULE ---
    suspend fun saveMarketRecord(
        record: MarketRecordEntity,
        items: List<MarketItemEntity>,
        baseCurrency: String,
        recordAsExpense: Boolean = true
    ): Long = db.withTransaction {
        val total = items.fold(0L) { acc, it -> Money.safeAdd(acc, it.totalPriceMinor) }
        var txId = record.linkedTransactionId
        if (recordAsExpense && total > 0L) {
            val tx = buildTransactionWithSnapshot(
                id = txId ?: 0L,
                type = TxType.EXPENSE,
                title = record.title.ifBlank { "Market (${record.shopName})" },
                amountMinor = total,
                currencyCode = record.currencyCode,
                baseCurrencyCode = baseCurrency,
                categoryNameSnapshot = record.category.ifBlank { "Grocery" },
                description = "${items.size} items" + if (record.shopName.isNotBlank()) " • ${record.shopName}" else "",
                dateMs = record.shoppingDateMs,
                linkedModule = "market",
                linkedRecordId = if (record.id == 0L) null else record.id
            )
            txId = if (tx.id == 0L) db.transactionDao().insert(tx) else { db.transactionDao().update(tx); tx.id }
        }
        val recToSave = record.copy(totalMinor = total, linkedTransactionId = txId)
        val recId = if (recToSave.id == 0L) db.marketDao().insertRecord(recToSave) else { db.marketDao().updateRecord(recToSave); recToSave.id }
        db.marketDao().deleteItemsFor(recId)
        db.marketDao().insertItems(items.map { it.copy(id = 0L, marketRecordId = recId) })
        if (txId != null && record.id == 0L) {
            db.transactionDao().getById(txId)?.let {
                db.transactionDao().update(it.copy(linkedRecordId = recId))
            }
        }
        recId
    }

    suspend fun deleteMarketRecord(rec: MarketRecordEntity) = db.withTransaction {
        rec.linkedTransactionId?.let { db.transactionDao().deleteById(it) }
        db.marketDao().deleteRecord(rec.id)
    }

    // --- LOANS MODULE (never counted as ordinary income!) ---
    suspend fun addLoan(loan: LoanEntity, baseCurrency: String, recordCashMovement: Boolean = true): Long =
        db.withTransaction {
            val txId = if (recordCashMovement) {
                val txType = if (loan.direction == "GIVEN") TxType.LOAN_GIVEN else TxType.LOAN_BORROWED
                val label = if (loan.direction == "GIVEN") "Loan Given: ${loan.personName}" else "Borrowed: ${loan.personName}"
                val tx = buildTransactionWithSnapshot(
                    type = txType,
                    title = label,
                    amountMinor = loan.principalMinor,
                    currencyCode = loan.currencyCode,
                    baseCurrencyCode = baseCurrency,
                    categoryNameSnapshot = if (loan.direction == "GIVEN") "Loan Given" else "Loan Borrowed",
                    description = loan.notes,
                    dateMs = loan.startDateMs,
                    linkedModule = "loan"
                )
                db.transactionDao().insert(tx)
            } else null
            val loanId = db.loanDao().insertLoan(loan.copy(initialTransactionId = txId))
            if (txId != null) {
                db.transactionDao().getById(txId)?.let {
                    db.transactionDao().update(it.copy(linkedRecordId = loanId))
                }
            }
            loanId
        }

    suspend fun updateLoan(loan: LoanEntity) = db.loanDao().updateLoan(loan)

    suspend fun recordLoanPayment(
        loanId: Long,
        amountMinor: Long,
        paymentDateMs: Long,
        note: String,
        baseCurrency: String
    ) = db.withTransaction {
        val loan = db.loanDao().getById(loanId) ?: return@withTransaction
        val txType = if (loan.direction == "GIVEN") TxType.LOAN_GIVEN_RETURN else TxType.LOAN_BORROWED_REPAY
        val title = if (loan.direction == "GIVEN") "Loan Returned: ${loan.personName}" else "Debt Repaid: ${loan.personName}"
        val tx = buildTransactionWithSnapshot(
            type = txType,
            title = title,
            amountMinor = amountMinor,
            currencyCode = loan.currencyCode,
            baseCurrencyCode = baseCurrency,
            categoryNameSnapshot = if (loan.direction == "GIVEN") "Loan Return" else "Debt Repayment",
            description = note,
            dateMs = paymentDateMs,
            linkedModule = "loan",
            linkedRecordId = loanId
        )
        val txId = db.transactionDao().insert(tx)
        db.loanDao().insertPayment(
            LoanPaymentEntity(
                loanId = loanId,
                amountMinor = amountMinor,
                currencyCode = loan.currencyCode,
                paymentDateMs = paymentDateMs,
                note = note,
                linkedTransactionId = txId
            )
        )
        val newSettled = Money.safeAdd(loan.settledMinor, amountMinor)
        db.loanDao().updateLoan(loan.copy(settledMinor = newSettled, isSettled = newSettled >= loan.principalMinor))
    }

    suspend fun deleteLoan(loan: LoanEntity) = db.withTransaction {
        loan.initialTransactionId?.let { db.transactionDao().deleteById(it) }
        db.loanDao().getAllPaymentsOnce().filter { it.loanId == loan.id }.forEach {
            it.linkedTransactionId?.let { tid -> db.transactionDao().deleteById(tid) }
        }
        db.loanDao().deleteLoan(loan.id)
        val prodMap = getBakiProductsMap().toMutableMap()
        if (prodMap.remove(loan.id) != null) {
            saveBakiProductsMap(prodMap)
        }
    }

    // --- SAVINGS MODULE (prevents double counting with ordinary expenses!) ---
    suspend fun saveSavingsGoal(goal: SavingsGoalEntity): Long = db.savingsDao().insertGoal(goal)
    suspend fun deleteSavingsGoal(goalId: Long) = db.withTransaction {
        db.savingsDao().getAllTransactionsOnce().filter { it.goalId == goalId }.forEach {
            it.linkedTransactionId?.let { tid -> db.transactionDao().deleteById(tid) }
        }
        db.savingsDao().deleteGoal(goalId)
    }

    suspend fun recordSavingsMovement(
        goalId: Long,
        isDeposit: Boolean,
        amountMinor: Long,
        dateMs: Long,
        note: String,
        baseCurrency: String
    ) = db.withTransaction {
        val goal = db.savingsDao().getGoalById(goalId) ?: return@withTransaction
        val txType = if (isDeposit) TxType.SAVINGS_DEPOSIT else TxType.SAVINGS_WITHDRAW
        val title = if (isDeposit) "Savings Deposit: ${goal.name}" else "Savings Withdraw: ${goal.name}"
        val tx = buildTransactionWithSnapshot(
            type = txType,
            title = title,
            amountMinor = amountMinor,
            currencyCode = goal.currencyCode,
            baseCurrencyCode = baseCurrency,
            categoryNameSnapshot = "Savings",
            description = note,
            dateMs = dateMs,
            linkedModule = "savings",
            linkedRecordId = goalId
        )
        val txId = db.transactionDao().insert(tx)
        db.savingsDao().insertTransaction(
            SavingsTransactionEntity(
                goalId = goalId,
                type = if (isDeposit) "DEPOSIT" else "WITHDRAW",
                amountMinor = amountMinor,
                currencyCode = goal.currencyCode,
                dateMs = dateMs,
                note = note,
                linkedTransactionId = txId
            )
        )
        val next = if (isDeposit) Money.safeAdd(goal.currentMinor, amountMinor)
        else Money.safeSubtract(goal.currentMinor, amountMinor).coerceAtLeast(0L)
        db.savingsDao().updateGoal(goal.copy(currentMinor = next, isCompleted = next >= goal.targetMinor))
    }

    // --- BUDGETS ---
    suspend fun saveBudget(budget: BudgetEntity) = db.budgetDao().upsert(budget)
    suspend fun deleteBudget(id: Long) = db.budgetDao().delete(id)

    // --- NOTES ---
    suspend fun saveNote(note: NoteEntity): Long = db.noteDao().insert(note.copy(updatedAtMs = System.currentTimeMillis()))
    suspend fun updateNote(note: NoteEntity) = db.noteDao().update(note.copy(updatedAtMs = System.currentTimeMillis()))
    suspend fun trashNote(note: NoteEntity) = db.noteDao().update(note.copy(isDeleted = true, deletedAtMs = System.currentTimeMillis(), isPinned = false))
    suspend fun restoreNote(note: NoteEntity) = db.noteDao().update(note.copy(isDeleted = false, deletedAtMs = null))
    suspend fun deleteNotePermanently(note: NoteEntity) = db.withTransaction {
        val atts = db.noteDao().getAllAttachmentsOnce().filter { it.noteId == note.id }
        db.noteDao().deletePermanently(note.id)
        atts.forEach { deleteAttachmentFileIfUnreferenced(it.filePath, it.thumbnailPath) }
    }
    suspend fun addNoteAttachment(noteId: Long, filePath: String, thumbPath: String) {
        val size = java.io.File(filePath).let { if (it.exists()) it.length() else 0L }
        db.noteDao().insertAttachment(NoteAttachmentEntity(noteId = noteId, filePath = filePath, thumbnailPath = thumbPath, fileSizeBytes = size))
    }

    // --- REMINDERS ---
    suspend fun saveReminder(reminder: ReminderEntity): Long {
        val id = db.reminderDao().insert(reminder)
        ReminderScheduler.schedule(context, reminder.copy(id = id))
        return id
    }
    suspend fun deleteReminder(id: Long) {
        ReminderScheduler.cancel(context, id)
        db.reminderDao().delete(id)
    }

    // --- RECURRING MONTHLY EXPENSES (Rent, Utility Bills & Custom) ---
    suspend fun getRecurringRules(): List<com.example.core.RecurringExpenseRule> {
        val raw = db.backupAndSettingsDao().getSetting(com.example.core.RecurringExpenseCodec.SETTINGS_KEY)?.value
        return com.example.core.RecurringExpenseCodec.decode(raw)
    }

    suspend fun saveRecurringRules(rules: List<com.example.core.RecurringExpenseRule>) {
        upsertAppSetting(
            com.example.core.RecurringExpenseCodec.SETTINGS_KEY,
            com.example.core.RecurringExpenseCodec.encode(rules)
        )
    }

    // --- BAKI KHATA ITEMIZED PRODUCTS (stored safely in Room app_settings) ---
    suspend fun getBakiProductsMap(): Map<Long, List<com.example.core.BakiProductItem>> {
        val raw = db.backupAndSettingsDao().getSetting(com.example.core.BakiProductCodec.SETTINGS_KEY)?.value
        return com.example.core.BakiProductCodec.decode(raw)
    }

    suspend fun saveBakiProductsMap(map: Map<Long, List<com.example.core.BakiProductItem>>) {
        upsertAppSetting(
            com.example.core.BakiProductCodec.SETTINGS_KEY,
            com.example.core.BakiProductCodec.encode(map)
        )
    }

    suspend fun generateDueRecurringEntries(
        targetMonth: String,
        baseCurrency: String,
        forceRuleId: Long? = null
    ): Int {
        val parts = targetMonth.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return 0
        val month = parts.getOrNull(1)?.toIntOrNull() ?: return 0
        val rules = getRecurringRules()
        var createdCount = 0

        val updatedRules = rules.map { rule ->
            val shouldRun = when {
                forceRuleId != null -> rule.id == forceRuleId
                else -> rule.enabled && rule.lastGeneratedMonth != targetMonth
            }
            if (!shouldRun) return@map rule

            val cal = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.YEAR, year)
                set(java.util.Calendar.MONTH, (month - 1).coerceIn(0, 11))
                set(java.util.Calendar.DAY_OF_MONTH, 1)
                val maxDay = getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
                set(java.util.Calendar.DAY_OF_MONTH, rule.dayOfMonth.coerceIn(1, maxDay))
                set(java.util.Calendar.HOUR_OF_DAY, 9)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            val dueDateMs = cal.timeInMillis
            var generated = false

            when (rule.type) {
                com.example.core.RecurringType.RENT -> {
                    val exists = db.rentDao().getAllOnce().any {
                        it.billingMonth == targetMonth && it.propertyName.equals(rule.title, ignoreCase = true)
                    }
                    if (!exists) {
                        val rentId = db.rentDao().insertRecord(
                            RentRecordEntity(
                                propertyName = rule.title,
                                landlordName = rule.providerOrLandlord,
                                billingMonth = targetMonth,
                                monthlyRentMinor = rule.amountMinor,
                                currencyCode = rule.currencyCode,
                                dueDateMs = dueDateMs,
                                notes = rule.note.ifBlank { "Auto-generated monthly rent" }
                            )
                        )
                        if (rentId > 0L) {
                            generated = true
                            if (rule.autoPostTransaction) {
                                recordRentPayment(
                                    recordId = rentId,
                                    amountMinor = rule.amountMinor,
                                    paymentDateMs = dueDateMs,
                                    isAdvance = false,
                                    paymentMethod = "Auto",
                                    note = "Auto-posted recurring rent ($targetMonth)",
                                    baseCurrency = baseCurrency
                                )
                            }
                        }
                    }
                }

                com.example.core.RecurringType.BILL -> {
                    val provider = rule.providerOrLandlord.ifBlank { rule.title }
                    if (db.billDao().countDuplicate(rule.billType, provider, targetMonth) == 0) {
                        val billId = db.billDao().insertBill(
                            BillEntity(
                                billName = rule.title,
                                billType = rule.billType,
                                providerName = provider,
                                billingMonth = targetMonth,
                                amountMinor = rule.amountMinor,
                                currencyCode = rule.currencyCode,
                                dueDateMs = dueDateMs,
                                isRecurring = true,
                                note = rule.note.ifBlank { "Auto-generated recurring bill" }
                            )
                        )
                        if (billId > 0L) {
                            generated = true
                            if (rule.autoPostTransaction) {
                                recordBillPayment(
                                    billId = billId,
                                    amountMinor = rule.amountMinor,
                                    paymentDateMs = dueDateMs,
                                    paymentMethod = "Auto",
                                    note = "Auto-posted recurring bill ($targetMonth)",
                                    baseCurrency = baseCurrency
                                )
                            }
                        }
                    }
                }

                com.example.core.RecurringType.EXPENSE -> {
                    val mStart = DateUtil.monthStartMs(year, month)
                    val mEnd = DateUtil.monthEndMs(year, month)
                    val exists = db.transactionDao().getAllOnce().any {
                        it.linkedModule == "recurring" &&
                            it.linkedRecordId == rule.id &&
                            it.dateMs in mStart..mEnd
                    }
                    if (!exists) {
                        val tx = buildTransactionWithSnapshot(
                            type = TxType.EXPENSE,
                            title = "${rule.title} ($targetMonth)",
                            amountMinor = rule.amountMinor,
                            currencyCode = rule.currencyCode,
                            baseCurrencyCode = baseCurrency,
                            categoryNameSnapshot = rule.categoryName.ifBlank { "Recurring" },
                            paymentMethod = "Auto",
                            description = rule.note.ifBlank { "Auto-generated monthly expense" },
                            dateMs = dueDateMs,
                            linkedModule = "recurring",
                            linkedRecordId = rule.id
                        )
                        if (db.transactionDao().insert(tx) > 0L) {
                            generated = true
                        }
                    }
                }
            }

            if (generated) {
                createdCount++
                rule.copy(lastGeneratedMonth = targetMonth)
            } else if (rule.lastGeneratedMonth != targetMonth && forceRuleId == null) {
                // Record already existed for this month; stamp so we don't re-scan needlessly.
                rule.copy(lastGeneratedMonth = targetMonth)
            } else {
                rule
            }
        }

        if (updatedRules != rules) {
            saveRecurringRules(updatedRules)
        }
        // Also generate any legacy recurring BillEntity templates without duplicating.
        if (forceRuleId == null) {
            createdCount += generateRecurringBillsForMonth(targetMonth)
        }
        return createdCount
    }

    // --- APP SETTINGS (Room mirror for offline portability) ---
    suspend fun upsertAppSetting(key: String, value: String) =
        db.backupAndSettingsDao().upsertSetting(AppSettingEntity(key = key, value = value, updatedAtMs = System.currentTimeMillis()))

    suspend fun getAllAppSettingsOnce(): List<AppSettingEntity> =
        db.backupAndSettingsDao().getAllSettingsOnce()

    // --- RESET ALL ---
    suspend fun resetAllData() = db.withTransaction {
        db.reminderDao().getAllOnce().forEach { ReminderScheduler.cancel(context, it.id) }
        db.clearAllTables()
        storage.clearAllAttachments()
        storage.clearExportsAndCache()
        AppDatabase.seedReferenceData(db)
    }
}
