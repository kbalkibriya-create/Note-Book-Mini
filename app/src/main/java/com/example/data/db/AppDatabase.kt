package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        CountryEntity::class,
        CurrencyEntity::class,
        ExchangeRateEntity::class,
        IncomeCategoryEntity::class,
        ExpenseCategoryEntity::class,
        TransactionEntity::class,
        TransactionAttachmentEntity::class,
        RentRecordEntity::class,
        RentPaymentEntity::class,
        BillEntity::class,
        BillPaymentEntity::class,
        MarketRecordEntity::class,
        MarketItemEntity::class,
        LoanEntity::class,
        LoanPaymentEntity::class,
        SavingsGoalEntity::class,
        SavingsTransactionEntity::class,
        BudgetEntity::class,
        NoteEntity::class,
        NoteAttachmentEntity::class,
        ReminderEntity::class,
        AppSettingEntity::class,
        BackupHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun referenceDao(): ReferenceDao
    abstract fun transactionDao(): TransactionDao
    abstract fun rentDao(): RentDao
    abstract fun billDao(): BillDao
    abstract fun marketDao(): MarketDao
    abstract fun loanDao(): LoanDao
    abstract fun savingsDao(): SavingsDao
    abstract fun budgetDao(): BudgetDao
    abstract fun noteDao(): NoteDao
    abstract fun reminderDao(): ReminderDao
    abstract fun backupAndSettingsDao(): BackupAndSettingsDao

    companion object {
        const val DB_NAME = "notebook_mini.db"

        /**
         * Example safe migration scaffold for future schema upgrades.
         * Never use destructive migrations that would destroy user financial records.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Reserved for future non-destructive migrations.
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): AppDatabase {
            return Room.databaseBuilder(context, AppDatabase::class.java, DB_NAME)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedReferenceData(getInstance(context))
                        }
                    }

                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedReferenceData(getInstance(context))
                        }
                    }
                })
                .build()
        }

        /**
         * Seeds ONLY static reference data (ISO 4217 currencies, countries, default categories).
         * NEVER seeds fake transactions, demo balances, or mock bills/loans.
         */
        suspend fun seedReferenceData(db: AppDatabase) {
            val refDao = db.referenceDao()
            if (refDao.countCurrencies() == 0) {
                refDao.insertCurrencies(Iso4217Data.currencies)
                refDao.insertCountries(Iso4217Data.countries)
            }
            if (refDao.countIncomeCategories() == 0) {
                refDao.insertIncomeCategories(Iso4217Data.defaultIncomeCategories)
            }
            if (refDao.countExpenseCategories() == 0) {
                refDao.insertExpenseCategories(Iso4217Data.defaultExpenseCategories)
            }
        }
    }
}
