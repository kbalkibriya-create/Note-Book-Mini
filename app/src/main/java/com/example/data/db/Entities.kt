package com.example.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// 1. Countries
@Entity(tableName = "countries", indices = [Index("currencyCode"), Index("nameEn")])
data class CountryEntity(
    @PrimaryKey val countryCode: String,
    val nameEn: String,
    val nameBn: String,
    val flagEmoji: String,
    val currencyCode: String
)

// 2. Currencies (ISO 4217)
@Entity(tableName = "currencies")
data class CurrencyEntity(
    @PrimaryKey val code: String,
    val nameEn: String,
    val nameBn: String,
    val symbol: String,
    val decimalDigits: Int,
    val flagEmoji: String,
    val isPopular: Boolean = false
)

// 3. ExchangeRates (manual offline rate history; never auto-rewrites historical transactions)
@Entity(
    tableName = "exchange_rates",
    indices = [Index(value = ["fromCode", "toCode", "effectiveAtMs"])]
)
data class ExchangeRateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fromCode: String,
    val toCode: String,
    /** Exact decimal string, e.g., "119.50" meaning 1 fromCode = 119.50 toCode */
    val rateDecimal: String,
    val source: String = "manual",
    val effectiveAtMs: Long = System.currentTimeMillis(),
    val note: String = ""
)

// 4. IncomeCategories
@Entity(tableName = "income_categories")
data class IncomeCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nameEn: String,
    val nameBn: String,
    val iconKey: String,
    val colorHex: Long,
    val isCustom: Boolean = false,
    val sortOrder: Int = 0
)

// 5. ExpenseCategories
@Entity(tableName = "expense_categories")
data class ExpenseCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nameEn: String,
    val nameBn: String,
    val iconKey: String,
    val colorHex: Long,
    val isCustom: Boolean = false,
    val sortOrder: Int = 0
)

// 6. Transactions (core ledger; stores exact minor units + currency + exchange rate snapshot)
object TxType {
    const val INCOME = "INCOME"
    const val EXPENSE = "EXPENSE"
    // Transfers/loans/savings never inflate earned income or double-count expenses
    const val TRANSFER = "TRANSFER"
    const val LOAN_GIVEN = "LOAN_GIVEN"
    const val LOAN_GIVEN_RETURN = "LOAN_GIVEN_RETURN"
    const val LOAN_BORROWED = "LOAN_BORROWED"
    const val LOAN_BORROWED_REPAY = "LOAN_BORROWED_REPAY"
    const val SAVINGS_DEPOSIT = "SAVINGS_DEPOSIT"
    const val SAVINGS_WITHDRAW = "SAVINGS_WITHDRAW"
}

@Entity(
    tableName = "transactions",
    indices = [
        Index("type"),
        Index("dateMs"),
        Index("currencyCode"),
        Index("categoryId"),
        Index("linkedModule"),
        Index("linkedRecordId")
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // INCOME, EXPENSE, LOAN_*, SAVINGS_*
    val title: String,
    /** Exact minor units in [currencyCode] */
    val amountMinor: Long,
    val currencyCode: String,
    /** Snapshot of base currency at time of recording */
    val baseCurrencyCode: String,
    /** Snapshot decimal rate from currencyCode -> baseCurrencyCode ("1" if same, null if unknown/missing rate) */
    val rateSnapshotDecimal: String?,
    /** Precomputed minor units in baseCurrencyCode using [rateSnapshotDecimal], null if rate was missing */
    val baseAmountMinor: Long?,
    val categoryId: Long? = null,
    val categoryNameSnapshot: String = "",
    val paymentMethod: String = "Cash",
    val description: String = "",
    val tags: String = "",
    val dateMs: Long = System.currentTimeMillis(),
    val linkedModule: String? = null, // "rent", "bill", "market", "loan", "savings"
    val linkedRecordId: Long? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

// 7. TransactionAttachments
@Entity(
    tableName = "transaction_attachments",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("transactionId"), Index("filePath")]
)
data class TransactionAttachmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transactionId: Long,
    val filePath: String,
    val thumbnailPath: String,
    val caption: String = "",
    val category: String = "receipt", // receipt, rent, bill, grocery, document
    val rotationDeg: Int = 0,
    val fileSizeBytes: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis()
)

// 8. RentRecords (properties / monthly rent entries)
@Entity(
    tableName = "rent_records",
    indices = [Index("billingMonth"), Index("isPaid")]
)
data class RentRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val propertyName: String,
    val landlordName: String = "",
    val billingMonth: String, // "YYYY-MM"
    val monthlyRentMinor: Long,
    val previousDueMinor: Long = 0L,
    val advanceAppliedMinor: Long = 0L,
    val paidMinor: Long = 0L,
    val currencyCode: String,
    val dueDateMs: Long,
    val lastPaymentDateMs: Long? = null,
    val isPaid: Boolean = false,
    val notes: String = "",
    val receiptPath: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

// 9. RentPayments
@Entity(
    tableName = "rent_payments",
    foreignKeys = [
        ForeignKey(
            entity = RentRecordEntity::class,
            parentColumns = ["id"],
            childColumns = ["rentRecordId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("rentRecordId")]
)
data class RentPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rentRecordId: Long,
    val amountMinor: Long,
    val currencyCode: String,
    val paymentDateMs: Long,
    val isAdvance: Boolean = false,
    val paymentMethod: String = "Cash",
    val note: String = "",
    val receiptPath: String? = null,
    val linkedTransactionId: Long? = null
)

// 10. Bills
@Entity(
    tableName = "bills",
    indices = [
        Index(value = ["billType", "providerName", "billingMonth"], unique = true),
        Index("billingMonth"),
        Index("isPaid")
    ]
)
data class BillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val billName: String,
    val billType: String, // Electricity, Gas, Water, Internet, Mobile, TV/Cable, Maintenance, Other
    val providerName: String = "",
    val billingMonth: String, // "YYYY-MM"
    val amountMinor: Long,
    val paidMinor: Long = 0L,
    val currencyCode: String,
    val dueDateMs: Long,
    val paymentDateMs: Long? = null,
    val isPaid: Boolean = false,
    val isRecurring: Boolean = false,
    val receiptPath: String? = null,
    val note: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

// 11. BillPayments
@Entity(
    tableName = "bill_payments",
    foreignKeys = [
        ForeignKey(
            entity = BillEntity::class,
            parentColumns = ["id"],
            childColumns = ["billId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("billId")]
)
data class BillPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val billId: Long,
    val amountMinor: Long,
    val currencyCode: String,
    val paymentDateMs: Long,
    val paymentMethod: String = "Cash",
    val note: String = "",
    val receiptPath: String? = null,
    val linkedTransactionId: Long? = null
)

// 12. MarketRecords
@Entity(
    tableName = "market_records",
    indices = [Index("shoppingDateMs")]
)
data class MarketRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val shopName: String = "",
    val category: String = "Grocery",
    val shoppingDateMs: Long = System.currentTimeMillis(),
    val totalMinor: Long = 0L,
    val currencyCode: String,
    val receiptPath: String? = null,
    val note: String = "",
    val linkedTransactionId: Long? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

// 13. MarketItems
@Entity(
    tableName = "market_items",
    foreignKeys = [
        ForeignKey(
            entity = MarketRecordEntity::class,
            parentColumns = ["id"],
            childColumns = ["marketRecordId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("marketRecordId")]
)
data class MarketItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val marketRecordId: Long,
    val productName: String,
    val quantityDecimal: String, // e.g. "2.5"
    val unit: String, // kg, g, L, ml, pcs, dozen, pack, custom
    val unitPriceMinor: Long,
    val totalPriceMinor: Long,
    val isChecked: Boolean = true
)

// 14. Loans ("GIVEN" = পাওনা, "BORROWED" = দেনা)
@Entity(
    tableName = "loans",
    indices = [Index("direction"), Index("isSettled")]
)
data class LoanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val direction: String, // "GIVEN" or "BORROWED"
    val personName: String,
    val phone: String = "",
    val principalMinor: Long,
    val settledMinor: Long = 0L,
    val currencyCode: String,
    val startDateMs: Long,
    val dueDateMs: Long? = null,
    val isSettled: Boolean = false,
    val notes: String = "",
    val initialTransactionId: Long? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

// 15. LoanPayments
@Entity(
    tableName = "loan_payments",
    foreignKeys = [
        ForeignKey(
            entity = LoanEntity::class,
            parentColumns = ["id"],
            childColumns = ["loanId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("loanId")]
)
data class LoanPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val loanId: Long,
    val amountMinor: Long,
    val currencyCode: String,
    val paymentDateMs: Long,
    val note: String = "",
    val linkedTransactionId: Long? = null
)

// 16. SavingsGoals
@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetMinor: Long,
    val currentMinor: Long = 0L,
    val currencyCode: String,
    val startDateMs: Long,
    val targetDateMs: Long? = null,
    val colorHex: Long = 0xFF1565C0,
    val isCompleted: Boolean = false,
    val note: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

// 17. SavingsTransactions
@Entity(
    tableName = "savings_transactions",
    foreignKeys = [
        ForeignKey(
            entity = SavingsGoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goalId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("goalId")]
)
data class SavingsTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    val type: String, // "DEPOSIT" or "WITHDRAW"
    val amountMinor: Long,
    val currencyCode: String,
    val dateMs: Long,
    val note: String = "",
    val linkedTransactionId: Long? = null
)

// 18. Budgets
@Entity(
    tableName = "budgets",
    indices = [Index(value = ["yearMonth", "scopeKey"], unique = true)]
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val yearMonth: String, // "YYYY-MM"
    val scopeKey: String, // "OVERALL", "RENT", "GROCERY", "BILLS", or "CAT:<id>"
    val displayName: String,
    val limitMinor: Long,
    val currencyCode: String,
    val warningPercent: Int = 80,
    val categoryId: Long? = null
)

// 19. Notes
@Entity(
    tableName = "notes",
    indices = [Index("isDeleted"), Index("isArchived"), Index("isPinned")]
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String, // rich markup (headings, bold, italic, underline, bullets, numbered, checklist, highlight)
    val category: String = "Personal",
    val colorHex: Long = 0L,
    val isPinned: Boolean = false,
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
    val isDeleted: Boolean = false,
    val deletedAtMs: Long? = null,
    val isLocked: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

// 20. NoteAttachments
@Entity(
    tableName = "note_attachments",
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("noteId"), Index("filePath")]
)
data class NoteAttachmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteId: Long,
    val filePath: String,
    val thumbnailPath: String,
    val rotationDeg: Int = 0,
    val fileSizeBytes: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis()
)

// 21. Reminders
@Entity(
    tableName = "reminders",
    indices = [Index("triggerAtMs"), Index("isEnabled")]
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val message: String = "",
    val type: String = "CUSTOM", // RENT, ELECTRICITY, GAS, WATER, INTERNET, LOAN, PAYMENT, CUSTOM
    val triggerAtMs: Long,
    val repeatRule: String = "NONE", // NONE, DAILY, WEEKLY, MONTHLY, YEARLY
    val isEnabled: Boolean = true,
    val linkedModule: String? = null,
    val linkedRecordId: Long? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

// 22. AppSettings (DB mirror for backup/restore portability)
@Entity(tableName = "app_settings")
data class AppSettingEntity(
    @PrimaryKey val key: String,
    val value: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

// 23. BackupHistory
@Entity(tableName = "backup_history")
data class BackupHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val fileUri: String,
    val sizeBytes: Long,
    val version: Int,
    val checksumSha256: String,
    val recordCount: Int,
    val attachmentCount: Int,
    val createdAtMs: Long = System.currentTimeMillis(),
    val status: String = "OK"
)
