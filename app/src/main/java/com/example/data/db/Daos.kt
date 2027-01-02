package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ReferenceDao {
    @Query("SELECT * FROM currencies ORDER BY isPopular DESC, code ASC")
    fun observeCurrencies(): Flow<List<CurrencyEntity>>

    @Query("SELECT * FROM currencies ORDER BY isPopular DESC, code ASC")
    suspend fun getCurrenciesOnce(): List<CurrencyEntity>

    @Query("SELECT * FROM currencies WHERE code = :code LIMIT 1")
    suspend fun getCurrency(code: String): CurrencyEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCurrencies(items: List<CurrencyEntity>)

    @Query("SELECT * FROM countries ORDER BY nameEn ASC")
    fun observeCountries(): Flow<List<CountryEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCountries(items: List<CountryEntity>)

    @Query("SELECT * FROM exchange_rates ORDER BY effectiveAtMs DESC")
    fun observeExchangeRates(): Flow<List<ExchangeRateEntity>>

    @Query("SELECT * FROM exchange_rates ORDER BY effectiveAtMs DESC")
    suspend fun getAllExchangeRatesOnce(): List<ExchangeRateEntity>

    @Query("SELECT * FROM exchange_rates WHERE fromCode = :from AND toCode = :to ORDER BY effectiveAtMs DESC LIMIT 1")
    suspend fun getLatestRate(from: String, to: String): ExchangeRateEntity?

    @Query("SELECT * FROM exchange_rates WHERE fromCode = :from AND toCode = :to ORDER BY effectiveAtMs DESC")
    fun observeRateHistory(from: String, to: String): Flow<List<ExchangeRateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExchangeRate(rate: ExchangeRateEntity): Long

    @Query("DELETE FROM exchange_rates WHERE id = :id")
    suspend fun deleteExchangeRate(id: Long)

    @Query("SELECT COUNT(*) FROM currencies")
    suspend fun countCurrencies(): Int

    @Query("SELECT * FROM income_categories ORDER BY sortOrder ASC, id ASC")
    fun observeIncomeCategories(): Flow<List<IncomeCategoryEntity>>

    @Query("SELECT COUNT(*) FROM income_categories")
    suspend fun countIncomeCategories(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIncomeCategory(cat: IncomeCategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIncomeCategories(cats: List<IncomeCategoryEntity>)

    @Update
    suspend fun updateIncomeCategory(cat: IncomeCategoryEntity)

    @Delete
    suspend fun deleteIncomeCategory(cat: IncomeCategoryEntity)

    @Query("SELECT * FROM expense_categories ORDER BY sortOrder ASC, id ASC")
    fun observeExpenseCategories(): Flow<List<ExpenseCategoryEntity>>

    @Query("SELECT COUNT(*) FROM expense_categories")
    suspend fun countExpenseCategories(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenseCategory(cat: ExpenseCategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertExpenseCategories(cats: List<ExpenseCategoryEntity>)

    @Update
    suspend fun updateExpenseCategory(cat: ExpenseCategoryEntity)

    @Delete
    suspend fun deleteExpenseCategory(cat: ExpenseCategoryEntity)
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY dateMs DESC, id DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY dateMs DESC, id DESC")
    suspend fun getAllOnce(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE type = :type ORDER BY dateMs DESC, id DESC")
    fun observeByType(type: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE dateMs BETWEEN :startMs AND :endMs ORDER BY dateMs DESC, id DESC")
    fun observeBetween(startMs: Long, endMs: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<TransactionEntity?>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tx: TransactionEntity): Long

    @Update
    suspend fun update(tx: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM transaction_attachments ORDER BY createdAtMs DESC")
    fun observeAllAttachments(): Flow<List<TransactionAttachmentEntity>>

    @Query("SELECT * FROM transaction_attachments WHERE transactionId = :txId ORDER BY createdAtMs ASC")
    fun observeAttachmentsFor(txId: Long): Flow<List<TransactionAttachmentEntity>>

    @Query("SELECT * FROM transaction_attachments WHERE transactionId = :txId")
    suspend fun getAttachmentsForOnce(txId: Long): List<TransactionAttachmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttachment(att: TransactionAttachmentEntity): Long

    @Update
    suspend fun updateAttachment(att: TransactionAttachmentEntity)

    @Query("DELETE FROM transaction_attachments WHERE id = :id")
    suspend fun deleteAttachmentById(id: Long)

    @Query("SELECT COUNT(*) FROM transaction_attachments WHERE filePath = :path")
    suspend fun countTxAttachmentsByPath(path: String): Int

    @Query("SELECT * FROM transaction_attachments")
    suspend fun getAllAttachmentsOnce(): List<TransactionAttachmentEntity>
}

@Dao
interface RentDao {
    @Query("SELECT * FROM rent_records ORDER BY billingMonth DESC, id DESC")
    fun observeAll(): Flow<List<RentRecordEntity>>

    @Query("SELECT * FROM rent_records ORDER BY billingMonth DESC, id DESC")
    suspend fun getAllOnce(): List<RentRecordEntity>

    @Query("SELECT * FROM rent_records WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): RentRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: RentRecordEntity): Long

    @Update
    suspend fun updateRecord(record: RentRecordEntity)

    @Query("DELETE FROM rent_records WHERE id = :id")
    suspend fun deleteRecord(id: Long)

    @Query("SELECT * FROM rent_payments WHERE rentRecordId = :recordId ORDER BY paymentDateMs DESC")
    fun observePayments(recordId: Long): Flow<List<RentPaymentEntity>>

    @Query("SELECT * FROM rent_payments ORDER BY paymentDateMs DESC")
    fun observeAllPayments(): Flow<List<RentPaymentEntity>>

    @Query("SELECT * FROM rent_payments")
    suspend fun getAllPaymentsOnce(): List<RentPaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: RentPaymentEntity): Long
}

@Dao
interface BillDao {
    @Query("SELECT * FROM bills ORDER BY billingMonth DESC, dueDateMs ASC")
    fun observeAll(): Flow<List<BillEntity>>

    @Query("SELECT * FROM bills ORDER BY billingMonth DESC, dueDateMs ASC")
    suspend fun getAllOnce(): List<BillEntity>

    @Query("SELECT * FROM bills WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): BillEntity?

    @Query("SELECT COUNT(*) FROM bills WHERE billType = :type AND providerName = :provider AND billingMonth = :month")
    suspend fun countDuplicate(type: String, provider: String, month: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBill(bill: BillEntity): Long

    @Update
    suspend fun updateBill(bill: BillEntity)

    @Query("DELETE FROM bills WHERE id = :id")
    suspend fun deleteBill(id: Long)

    @Query("SELECT * FROM bill_payments WHERE billId = :billId ORDER BY paymentDateMs DESC")
    fun observePayments(billId: Long): Flow<List<BillPaymentEntity>>

    @Query("SELECT * FROM bill_payments")
    suspend fun getAllPaymentsOnce(): List<BillPaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: BillPaymentEntity): Long
}

@Dao
interface MarketDao {
    @Query("SELECT * FROM market_records ORDER BY shoppingDateMs DESC, id DESC")
    fun observeRecords(): Flow<List<MarketRecordEntity>>

    @Query("SELECT * FROM market_records")
    suspend fun getAllRecordsOnce(): List<MarketRecordEntity>

    @Query("SELECT * FROM market_records WHERE id = :id LIMIT 1")
    suspend fun getRecordById(id: Long): MarketRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: MarketRecordEntity): Long

    @Update
    suspend fun updateRecord(record: MarketRecordEntity)

    @Query("DELETE FROM market_records WHERE id = :id")
    suspend fun deleteRecord(id: Long)

    @Query("SELECT * FROM market_items WHERE marketRecordId = :recordId ORDER BY id ASC")
    fun observeItems(recordId: Long): Flow<List<MarketItemEntity>>

    @Query("SELECT * FROM market_items ORDER BY id ASC")
    fun observeAllItems(): Flow<List<MarketItemEntity>>

    @Query("SELECT * FROM market_items")
    suspend fun getAllItemsOnce(): List<MarketItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: MarketItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<MarketItemEntity>)

    @Update
    suspend fun updateItem(item: MarketItemEntity)

    @Query("DELETE FROM market_items WHERE id = :id")
    suspend fun deleteItem(id: Long)

    @Query("DELETE FROM market_items WHERE marketRecordId = :recordId")
    suspend fun deleteItemsFor(recordId: Long)
}

@Dao
interface LoanDao {
    @Query("SELECT * FROM loans ORDER BY isSettled ASC, startDateMs DESC")
    fun observeAll(): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans")
    suspend fun getAllOnce(): List<LoanEntity>

    @Query("SELECT * FROM loans WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): LoanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoan(loan: LoanEntity): Long

    @Update
    suspend fun updateLoan(loan: LoanEntity)

    @Query("DELETE FROM loans WHERE id = :id")
    suspend fun deleteLoan(id: Long)

    @Query("SELECT * FROM loan_payments WHERE loanId = :loanId ORDER BY paymentDateMs DESC")
    fun observePayments(loanId: Long): Flow<List<LoanPaymentEntity>>

    @Query("SELECT * FROM loan_payments ORDER BY paymentDateMs DESC")
    fun observeAllPayments(): Flow<List<LoanPaymentEntity>>

    @Query("SELECT * FROM loan_payments")
    suspend fun getAllPaymentsOnce(): List<LoanPaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: LoanPaymentEntity): Long
}

@Dao
interface SavingsDao {
    @Query("SELECT * FROM savings_goals ORDER BY isCompleted ASC, createdAtMs DESC")
    fun observeGoals(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals")
    suspend fun getAllGoalsOnce(): List<SavingsGoalEntity>

    @Query("SELECT * FROM savings_goals WHERE id = :id LIMIT 1")
    suspend fun getGoalById(id: Long): SavingsGoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoal(goal: SavingsGoalEntity): Long

    @Update
    suspend fun updateGoal(goal: SavingsGoalEntity)

    @Query("DELETE FROM savings_goals WHERE id = :id")
    suspend fun deleteGoal(id: Long)

    @Query("SELECT * FROM savings_transactions WHERE goalId = :goalId ORDER BY dateMs DESC")
    fun observeTransactions(goalId: Long): Flow<List<SavingsTransactionEntity>>

    @Query("SELECT * FROM savings_transactions ORDER BY dateMs DESC")
    fun observeAllTransactions(): Flow<List<SavingsTransactionEntity>>

    @Query("SELECT * FROM savings_transactions")
    suspend fun getAllTransactionsOnce(): List<SavingsTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: SavingsTransactionEntity): Long
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets ORDER BY yearMonth DESC, id ASC")
    fun observeAll(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE yearMonth = :yearMonth ORDER BY id ASC")
    fun observeForMonth(yearMonth: String): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets")
    suspend fun getAllOnce(): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(budget: BudgetEntity): Long

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY isPinned DESC, updatedAtMs DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes")
    suspend fun getAllOnce(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: NoteEntity): Long

    @Update
    suspend fun update(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deletePermanently(id: Long)

    @Query("SELECT * FROM note_attachments ORDER BY createdAtMs DESC")
    fun observeAllAttachments(): Flow<List<NoteAttachmentEntity>>

    @Query("SELECT * FROM note_attachments WHERE noteId = :noteId ORDER BY createdAtMs ASC")
    fun observeAttachmentsFor(noteId: Long): Flow<List<NoteAttachmentEntity>>

    @Query("SELECT * FROM note_attachments")
    suspend fun getAllAttachmentsOnce(): List<NoteAttachmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttachment(att: NoteAttachmentEntity): Long

    @Update
    suspend fun updateAttachment(att: NoteAttachmentEntity)

    @Query("DELETE FROM note_attachments WHERE id = :id")
    suspend fun deleteAttachment(id: Long)

    @Query("SELECT COUNT(*) FROM note_attachments WHERE filePath = :path")
    suspend fun countNoteAttachmentsByPath(path: String): Int
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY isEnabled DESC, triggerAtMs ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE isEnabled = 1")
    suspend fun getEnabledOnce(): List<ReminderEntity>

    @Query("SELECT * FROM reminders")
    suspend fun getAllOnce(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reminder: ReminderEntity): Long

    @Update
    suspend fun update(reminder: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface BackupAndSettingsDao {
    @Query("SELECT * FROM backup_history ORDER BY createdAtMs DESC")
    fun observeBackups(): Flow<List<BackupHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBackup(entry: BackupHistoryEntity): Long

    @Query("SELECT * FROM app_settings")
    suspend fun getAllSettingsOnce(): List<AppSettingEntity>

    @Query("SELECT * FROM app_settings WHERE `key` = :key LIMIT 1")
    suspend fun getSetting(key: String): AppSettingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSetting(setting: AppSettingEntity)
}
