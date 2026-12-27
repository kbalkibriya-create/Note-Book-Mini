package com.example

import com.example.core.DateUtil
import com.example.core.Money
import com.example.data.db.Iso4217Data
import com.example.data.db.LoanEntity
import com.example.data.db.RentRecordEntity
import com.example.data.db.SavingsGoalEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TxType
import com.example.domain.AccountingEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteBookMiniAccountingTest {

    private val currencies = Iso4217Data.currencies.associateBy { it.code }

    @Test
    fun parseAndFormatExactDecimalAndBengaliDigits() {
        val minor = Money.parseToMinor("১২,৫০০.৭৫", 2)
        assertEquals(1250075L, minor)
        assertEquals("৳ 12,500.75", Money.format(minor!!, "৳", 2, useBengaliDigits = false))
        assertEquals("৳ ১২,৫০০.৭৫", Money.format(minor, "৳", 2, useBengaliDigits = true))

        // Zero-decimal currency (JPY)
        assertEquals(1500L, Money.parseToMinor("1500", 0))
        // Three-decimal currency (KWD)
        assertEquals(12345L, Money.parseToMinor("12.345", 3))
    }

    @Test
    fun quantityMultiplicationExactness() {
        // 2.5 kg * 85.40 = 213.50 (no binary float drift!)
        val unitMinor = Money.parseToMinor("85.40", 2)!!
        val totalMinor = Money.multiplyQuantity(unitMinor, "2.5", 2)
        assertEquals(21350L, totalMinor)
    }

    @Test
    fun multiCurrencySnapshotConversionDoesNotUseFakeRates() {
        val converted = Money.convertMinor(10000L, fromDecimals = 2, toDecimals = 2, rateDecimalStr = "120.50")
        assertEquals(1205000L, converted)

        // Transaction missing exchange rate must NOT be summed as 1:1
        val txMissing = TransactionEntity(
            id = 1, type = TxType.INCOME, title = "Foreign Gift",
            amountMinor = 10000L, currencyCode = "USD", baseCurrencyCode = "BDT",
            rateSnapshotDecimal = null, baseAmountMinor = null,
            dateMs = DateUtil.monthStartMs(2026, 5) + 1000L
        )
        assertNull(AccountingEngine.resolveBaseMinor(txMissing, "BDT", currencies))

        val summary = AccountingEngine.calculateMonthlySummary(
            2026, 5, listOf(txMissing), "BDT", currencies
        )
        assertEquals(0L, summary.incomeMinor)
        assertEquals(1, summary.unconvertedCount)
    }

    @Test
    fun carryForwardAndNoDoubleCountingOfLoansAndSavings() {
        val aprilMs = DateUtil.monthStartMs(2026, 4) + 5000L
        val mayMs = DateUtil.monthStartMs(2026, 5) + 5000L

        val txs = listOf(
            // April Income 50,000, Expense 20,000 -> Closing = 30,000
            TransactionEntity(id = 1, type = TxType.INCOME, title = "Salary Apr", amountMinor = 5_000_000L, currencyCode = "BDT", baseCurrencyCode = "BDT", rateSnapshotDecimal = "1", baseAmountMinor = 5_000_000L, dateMs = aprilMs),
            TransactionEntity(id = 2, type = TxType.EXPENSE, title = "Rent Apr", amountMinor = 2_000_000L, currencyCode = "BDT", baseCurrencyCode = "BDT", rateSnapshotDecimal = "1", baseAmountMinor = 2_000_000L, dateMs = aprilMs, linkedModule = "rent"),
            // May Income 40,000, Expense 10,000, Borrowed 5,000 (NOT income!), Savings deposit 8,000 (NOT expense!)
            TransactionEntity(id = 3, type = TxType.INCOME, title = "Salary May", amountMinor = 4_000_000L, currencyCode = "BDT", baseCurrencyCode = "BDT", rateSnapshotDecimal = "1", baseAmountMinor = 4_000_000L, dateMs = mayMs),
            TransactionEntity(id = 4, type = TxType.EXPENSE, title = "Market", amountMinor = 1_000_000L, currencyCode = "BDT", baseCurrencyCode = "BDT", rateSnapshotDecimal = "1", baseAmountMinor = 1_000_000L, dateMs = mayMs, linkedModule = "market"),
            TransactionEntity(id = 5, type = TxType.LOAN_BORROWED, title = "Borrowed", amountMinor = 500_000L, currencyCode = "BDT", baseCurrencyCode = "BDT", rateSnapshotDecimal = "1", baseAmountMinor = 500_000L, dateMs = mayMs, linkedModule = "loan"),
            TransactionEntity(id = 6, type = TxType.SAVINGS_DEPOSIT, title = "Savings", amountMinor = 800_000L, currencyCode = "BDT", baseCurrencyCode = "BDT", rateSnapshotDecimal = "1", baseAmountMinor = 800_000L, dateMs = mayMs, linkedModule = "savings")
        )

        val may = AccountingEngine.calculateMonthlySummary(2026, 5, txs, "BDT", currencies)
        assertEquals(3_000_000L, may.openingBalanceMinor) // Carry forward from April
        assertEquals(4_000_000L, may.incomeMinor)          // Borrowed 5k NOT counted as income
        assertEquals(1_000_000L, may.expenseMinor)         // Savings 8k NOT counted as expense
        assertEquals(-300_000L, may.netTransfersMinor)     // +5k borrowed - 8k savings deposit = -3k
        // Exact formula: 30,000 + 40,000 - 10,000 - 3,000 = 57,000
        assertEquals(5_700_000L, may.closingBalanceMinor)

        val dash = AccountingEngine.calculateDashboardMetrics(
            transactions = txs,
            savingsGoals = listOf(SavingsGoalEntity(name = "Emergency", targetMinor = 1_000_000L, currentMinor = 800_000L, currencyCode = "BDT", startDateMs = mayMs)),
            rentRecords = listOf(RentRecordEntity(propertyName = "Home", billingMonth = "2026-05", monthlyRentMinor = 1_500_000L, paidMinor = 500_000L, currencyCode = "BDT", dueDateMs = mayMs)),
            loans = listOf(LoanEntity(direction = "BORROWED", personName = "Karim", principalMinor = 500_000L, settledMinor = 100_000L, currencyCode = "BDT", startDateMs = mayMs)),
            baseCurrency = "BDT",
            currenciesByCode = currencies,
            refYearMonth = 2026 to 5
        )
        assertEquals(1_000_000L, dash.pendingRentMinor)
        assertEquals(400_000L, dash.loanPayableMinor)
        assertEquals(800_000L, dash.totalSavingsMinor)
        assertEquals(5_700_000L, dash.availableBalanceMinor)
    }

    @Test
    fun largeNumberPrecisionAndSafeAdd() {
        val tenBillion = 1_000_000_000_000L // 10,000,000,000.00
        assertEquals(2_000_000_000_000L, Money.safeAdd(tenBillion, tenBillion))
        assertTrue(Iso4217Data.currencies.size >= 140)
    }
}
