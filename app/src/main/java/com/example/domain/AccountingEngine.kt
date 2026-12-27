package com.example.domain

import com.example.core.DateUtil
import com.example.core.Money
import com.example.data.db.CurrencyEntity
import com.example.data.db.LoanEntity
import com.example.data.db.RentRecordEntity
import com.example.data.db.SavingsGoalEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TxType

data class CategoryBreakdown(
    val categoryName: String,
    val amountMinor: Long,
    val count: Int,
    val colorHex: Long = 0xFF1565C0
)

data class MonthlySummary(
    val year: Int,
    val month: Int,
    val baseCurrency: String,
    val openingBalanceMinor: Long,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val rentPaidMinor: Long,
    val billsPaidMinor: Long,
    val marketExpenseMinor: Long,
    val loanGivenMinor: Long,
    val loanGivenReturnedMinor: Long,
    val loanBorrowedMinor: Long,
    val loanBorrowedRepaidMinor: Long,
    val savingsDepositMinor: Long,
    val savingsWithdrawMinor: Long,
    /** Net transfers/loans/savings cash movement affecting liquid balance */
    val netTransfersMinor: Long,
    /** Exact formula: Opening + Income - Expense + NetTransfers */
    val closingBalanceMinor: Long,
    val unconvertedCount: Int,
    val expenseByCategory: List<CategoryBreakdown>,
    val incomeByCategory: List<CategoryBreakdown>
)

data class YearlySummary(
    val year: Int,
    val baseCurrency: String,
    val totalIncomeMinor: Long,
    val totalExpenseMinor: Long,
    val totalSavingsNetMinor: Long,
    val totalRentMinor: Long,
    val totalBillsMinor: Long,
    val totalMarketMinor: Long,
    val monthlySummaries: List<MonthlySummary>,
    val expenseByCategory: List<CategoryBreakdown>
)

data class CurrencyBalance(
    val currencyCode: String,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val netBalanceMinor: Long
)

data class DashboardMetrics(
    val baseCurrency: String,
    val totalIncomeMinor: Long,
    val totalExpenseMinor: Long,
    val availableBalanceMinor: Long,
    val totalSavingsMinor: Long,
    val totalSavingsTargetMinor: Long,
    val previousMonthBalanceMinor: Long,
    val currentMonthBalanceMinor: Long,
    val currentMonthSummary: MonthlySummary,
    val lastSixMonths: List<MonthlySummary>,
    val currencyBalances: List<CurrencyBalance>,
    val pendingRentMinor: Long,
    val pendingRentCount: Int,
    val loanReceivableMinor: Long,
    val loanPayableMinor: Long,
    val unconvertedCount: Int
)

/**
 * Pure, deterministic accounting engine using exact minor-unit Long arithmetic.
 *
 * Multi-currency safety rules:
 * - Every transaction preserves its original amountMinor + currencyCode + snapshot rate.
 * - Never sums two different currencies without a valid conversion snapshot.
 * - Transactions with a missing rate for [baseCurrency] are tracked in [unconvertedCount]
 *   and excluded from cross-currency base sums rather than faking a 1:1 rate.
 *
 * Non-double-counting rules:
 * - Borrowed money (LOAN_BORROWED) and loan repayments (LOAN_GIVEN_RETURN) are NOT earned income.
 * - Savings deposits/withdrawals move cash between liquid balance and savings goals without
 *   inflating ordinary expenses or income.
 */
object AccountingEngine {

    /**
     * Resolves a transaction's exact amount in [targetBaseCurrency] using ONLY its stored snapshot
     * (never live/changed rates, preserving historical accuracy).
     * Returns null if conversion rate was unavailable.
     */
    fun resolveBaseMinor(
        tx: TransactionEntity,
        targetBaseCurrency: String,
        currenciesByCode: Map<String, CurrencyEntity>
    ): Long? {
        if (tx.currencyCode == targetBaseCurrency) return tx.amountMinor
        if (tx.baseCurrencyCode == targetBaseCurrency && tx.baseAmountMinor != null) {
            return tx.baseAmountMinor
        }
        // Only apply stored snapshot if snapshot corresponds to the target base currency.
        if (tx.baseCurrencyCode == targetBaseCurrency && !tx.rateSnapshotDecimal.isNullOrBlank()) {
            val fromDec = currenciesByCode[tx.currencyCode]?.decimalDigits ?: 2
            val toDec = currenciesByCode[targetBaseCurrency]?.decimalDigits ?: 2
            return Money.convertMinor(tx.amountMinor, fromDec, toDec, tx.rateSnapshotDecimal)
        }
        return null
    }

    fun calculateMonthlySummary(
        year: Int,
        month: Int,
        allTransactions: List<TransactionEntity>,
        baseCurrency: String,
        currenciesByCode: Map<String, CurrencyEntity>,
        categoryColors: Map<String, Long> = emptyMap()
    ): MonthlySummary {
        val monthStart = DateUtil.monthStartMs(year, month)
        val monthEnd = DateUtil.monthEndMs(year, month)

        var opening = 0L
        var income = 0L
        var expense = 0L
        var rentPaid = 0L
        var billsPaid = 0L
        var marketExp = 0L
        var loanGiven = 0L
        var loanGivenReturn = 0L
        var loanBorrowed = 0L
        var loanBorrowedRepay = 0L
        var savingsDeposit = 0L
        var savingsWithdraw = 0L
        var unconverted = 0

        val expCatTotals = linkedMapOf<String, Pair<Long, Int>>()
        val incCatTotals = linkedMapOf<String, Pair<Long, Int>>()

        for (tx in allTransactions) {
            val baseAmt = resolveBaseMinor(tx, baseCurrency, currenciesByCode)
            if (tx.dateMs < monthStart) {
                if (baseAmt == null) continue
                opening = applyCashEffect(opening, tx.type, baseAmt)
            } else if (tx.dateMs in monthStart..monthEnd) {
                if (baseAmt == null) {
                    unconverted++
                    continue
                }
                when (tx.type) {
                    TxType.INCOME -> {
                        income = Money.safeAdd(income, baseAmt)
                        val key = tx.categoryNameSnapshot.ifBlank { "Other" }
                        val prev = incCatTotals[key] ?: (0L to 0)
                        incCatTotals[key] = Money.safeAdd(prev.first, baseAmt) to (prev.second + 1)
                    }
                    TxType.EXPENSE -> {
                        expense = Money.safeAdd(expense, baseAmt)
                        val key = tx.categoryNameSnapshot.ifBlank { "Other" }
                        val prev = expCatTotals[key] ?: (0L to 0)
                        expCatTotals[key] = Money.safeAdd(prev.first, baseAmt) to (prev.second + 1)
                        when (tx.linkedModule) {
                            "rent" -> rentPaid = Money.safeAdd(rentPaid, baseAmt)
                            "bill" -> billsPaid = Money.safeAdd(billsPaid, baseAmt)
                            "market" -> marketExp = Money.safeAdd(marketExp, baseAmt)
                        }
                    }
                    TxType.LOAN_GIVEN -> loanGiven = Money.safeAdd(loanGiven, baseAmt)
                    TxType.LOAN_GIVEN_RETURN -> loanGivenReturn = Money.safeAdd(loanGivenReturn, baseAmt)
                    TxType.LOAN_BORROWED -> loanBorrowed = Money.safeAdd(loanBorrowed, baseAmt)
                    TxType.LOAN_BORROWED_REPAY -> loanBorrowedRepay = Money.safeAdd(loanBorrowedRepay, baseAmt)
                    TxType.SAVINGS_DEPOSIT -> savingsDeposit = Money.safeAdd(savingsDeposit, baseAmt)
                    TxType.SAVINGS_WITHDRAW -> savingsWithdraw = Money.safeAdd(savingsWithdraw, baseAmt)
                }
            }
        }

        // Net liquid cash transfers/loan/savings movements (never counted as earned income/expense)
        val inflowTransfers = Money.safeAdd(
            Money.safeAdd(loanGivenReturn, loanBorrowed),
            savingsWithdraw
        )
        val outflowTransfers = Money.safeAdd(
            Money.safeAdd(loanGiven, loanBorrowedRepay),
            savingsDeposit
        )
        val netTransfers = Money.safeSubtract(inflowTransfers, outflowTransfers)

        // Exact Closing Balance = Opening + Income - Expense + Net Transfers/Adjustments
        val closing = Money.safeAdd(
            Money.safeSubtract(Money.safeAdd(opening, income), expense),
            netTransfers
        )

        val defaultPalette = listOf(
            0xFF1565C0, 0xFFD84315, 0xFF2E7D32, 0xFFF9A825,
            0xFF6A1B9A, 0xFF00838F, 0xFFC62828, 0xFF546E7A
        )

        val expBreakdown = expCatTotals.entries
            .sortedByDescending { it.value.first }
            .mapIndexed { idx, e ->
                CategoryBreakdown(
                    categoryName = e.key,
                    amountMinor = e.value.first,
                    count = e.value.second,
                    colorHex = categoryColors[e.key] ?: defaultPalette[idx % defaultPalette.size]
                )
            }
        val incBreakdown = incCatTotals.entries
            .sortedByDescending { it.value.first }
            .mapIndexed { idx, e ->
                CategoryBreakdown(
                    categoryName = e.key,
                    amountMinor = e.value.first,
                    count = e.value.second,
                    colorHex = categoryColors[e.key] ?: defaultPalette[idx % defaultPalette.size]
                )
            }

        return MonthlySummary(
            year = year,
            month = month,
            baseCurrency = baseCurrency,
            openingBalanceMinor = opening,
            incomeMinor = income,
            expenseMinor = expense,
            rentPaidMinor = rentPaid,
            billsPaidMinor = billsPaid,
            marketExpenseMinor = marketExp,
            loanGivenMinor = loanGiven,
            loanGivenReturnedMinor = loanGivenReturn,
            loanBorrowedMinor = loanBorrowed,
            loanBorrowedRepaidMinor = loanBorrowedRepay,
            savingsDepositMinor = savingsDeposit,
            savingsWithdrawMinor = savingsWithdraw,
            netTransfersMinor = netTransfers,
            closingBalanceMinor = closing,
            unconvertedCount = unconverted,
            expenseByCategory = expBreakdown,
            incomeByCategory = incBreakdown
        )
    }

    private fun applyCashEffect(balance: Long, type: String, amountMinor: Long): Long {
        return when (type) {
            TxType.INCOME, TxType.LOAN_GIVEN_RETURN, TxType.LOAN_BORROWED, TxType.SAVINGS_WITHDRAW ->
                Money.safeAdd(balance, amountMinor)
            TxType.EXPENSE, TxType.LOAN_GIVEN, TxType.LOAN_BORROWED_REPAY, TxType.SAVINGS_DEPOSIT ->
                Money.safeSubtract(balance, amountMinor)
            else -> balance
        }
    }

    fun calculateYearlySummary(
        year: Int,
        allTransactions: List<TransactionEntity>,
        baseCurrency: String,
        currenciesByCode: Map<String, CurrencyEntity>,
        categoryColors: Map<String, Long> = emptyMap()
    ): YearlySummary {
        val monthly = (1..12).map { m ->
            calculateMonthlySummary(year, m, allTransactions, baseCurrency, currenciesByCode, categoryColors)
        }
        var totalInc = 0L
        var totalExp = 0L
        var totalSav = 0L
        var totalRent = 0L
        var totalBills = 0L
        var totalMarket = 0L
        val catTotals = linkedMapOf<String, Pair<Long, Int>>()

        for (ms in monthly) {
            totalInc = Money.safeAdd(totalInc, ms.incomeMinor)
            totalExp = Money.safeAdd(totalExp, ms.expenseMinor)
            totalSav = Money.safeAdd(
                totalSav,
                Money.safeSubtract(ms.savingsDepositMinor, ms.savingsWithdrawMinor)
            )
            totalRent = Money.safeAdd(totalRent, ms.rentPaidMinor)
            totalBills = Money.safeAdd(totalBills, ms.billsPaidMinor)
            totalMarket = Money.safeAdd(totalMarket, ms.marketExpenseMinor)
            for (c in ms.expenseByCategory) {
                val prev = catTotals[c.categoryName] ?: (0L to 0)
                catTotals[c.categoryName] = Money.safeAdd(prev.first, c.amountMinor) to (prev.second + c.count)
            }
        }
        val palette = listOf(0xFF1565C0, 0xFFD84315, 0xFF2E7D32, 0xFFF9A825, 0xFF6A1B9A, 0xFF00838F)
        val breakdown = catTotals.entries.sortedByDescending { it.value.first }.mapIndexed { idx, e ->
            CategoryBreakdown(e.key, e.value.first, e.value.second, categoryColors[e.key] ?: palette[idx % palette.size])
        }

        return YearlySummary(
            year = year,
            baseCurrency = baseCurrency,
            totalIncomeMinor = totalInc,
            totalExpenseMinor = totalExp,
            totalSavingsNetMinor = totalSav,
            totalRentMinor = totalRent,
            totalBillsMinor = totalBills,
            totalMarketMinor = totalMarket,
            monthlySummaries = monthly,
            expenseByCategory = breakdown
        )
    }

    fun calculateCurrencyBalances(transactions: List<TransactionEntity>): List<CurrencyBalance> {
        data class Acc(var inc: Long = 0L, var exp: Long = 0L, var net: Long = 0L)
        val map = linkedMapOf<String, Acc>()
        for (tx in transactions) {
            val acc = map.getOrPut(tx.currencyCode) { Acc() }
            when (tx.type) {
                TxType.INCOME -> {
                    acc.inc = Money.safeAdd(acc.inc, tx.amountMinor)
                    acc.net = Money.safeAdd(acc.net, tx.amountMinor)
                }
                TxType.EXPENSE -> {
                    acc.exp = Money.safeAdd(acc.exp, tx.amountMinor)
                    acc.net = Money.safeSubtract(acc.net, tx.amountMinor)
                }
                else -> acc.net = applyCashEffect(acc.net, tx.type, tx.amountMinor)
            }
        }
        return map.entries.map { CurrencyBalance(it.key, it.value.inc, it.value.exp, it.value.net) }
    }

    fun calculateDashboardMetrics(
        transactions: List<TransactionEntity>,
        savingsGoals: List<SavingsGoalEntity>,
        rentRecords: List<RentRecordEntity>,
        loans: List<LoanEntity>,
        baseCurrency: String,
        currenciesByCode: Map<String, CurrencyEntity>,
        categoryColors: Map<String, Long> = emptyMap(),
        refYearMonth: Pair<Int, Int> = DateUtil.currentYearMonth()
    ): DashboardMetrics {
        val (curY, curM) = refYearMonth
        val (prevY, prevM) = DateUtil.prevMonth(curY, curM)

        var totalInc = 0L
        var totalExp = 0L
        var liquidBalance = 0L
        var unconverted = 0

        for (tx in transactions) {
            val baseAmt = resolveBaseMinor(tx, baseCurrency, currenciesByCode)
            if (baseAmt == null) {
                unconverted++
                continue
            }
            if (tx.type == TxType.INCOME) totalInc = Money.safeAdd(totalInc, baseAmt)
            if (tx.type == TxType.EXPENSE) totalExp = Money.safeAdd(totalExp, baseAmt)
            liquidBalance = applyCashEffect(liquidBalance, tx.type, baseAmt)
        }

        val currentSummary = calculateMonthlySummary(curY, curM, transactions, baseCurrency, currenciesByCode, categoryColors)
        val prevSummary = calculateMonthlySummary(prevY, prevM, transactions, baseCurrency, currenciesByCode, categoryColors)

        val lastSix = mutableListOf<MonthlySummary>()
        var y = curY
        var m = curM
        repeat(6) {
            lastSix.add(calculateMonthlySummary(y, m, transactions, baseCurrency, currenciesByCode, categoryColors))
            val p = DateUtil.prevMonth(y, m)
            y = p.first; m = p.second
        }
        lastSix.reverse()

        // Sum savings goals matching baseCurrency (avoiding fake multi-currency adds)
        var savCurrent = 0L
        var savTarget = 0L
        for (g in savingsGoals) {
            if (g.currencyCode == baseCurrency) {
                savCurrent = Money.safeAdd(savCurrent, g.currentMinor)
                savTarget = Money.safeAdd(savTarget, g.targetMinor)
            }
        }

        var pendingRentMinor = 0L
        var pendingRentCount = 0
        for (r in rentRecords) {
            val due = Money.safeSubtract(
                Money.safeAdd(r.monthlyRentMinor, r.previousDueMinor),
                Money.safeAdd(r.advanceAppliedMinor, r.paidMinor)
            ).coerceAtLeast(0L)
            if (due > 0L) {
                pendingRentCount++
                if (r.currencyCode == baseCurrency) {
                    pendingRentMinor = Money.safeAdd(pendingRentMinor, due)
                }
            }
        }

        var receivable = 0L
        var payable = 0L
        for (l in loans) {
            if (l.currencyCode != baseCurrency) continue
            val rem = Money.safeSubtract(l.principalMinor, l.settledMinor).coerceAtLeast(0L)
            if (l.direction == "GIVEN") receivable = Money.safeAdd(receivable, rem)
            else payable = Money.safeAdd(payable, rem)
        }

        return DashboardMetrics(
            baseCurrency = baseCurrency,
            totalIncomeMinor = totalInc,
            totalExpenseMinor = totalExp,
            availableBalanceMinor = liquidBalance,
            totalSavingsMinor = savCurrent,
            totalSavingsTargetMinor = savTarget,
            previousMonthBalanceMinor = prevSummary.closingBalanceMinor,
            currentMonthBalanceMinor = currentSummary.closingBalanceMinor,
            currentMonthSummary = currentSummary,
            lastSixMonths = lastSix,
            currencyBalances = calculateCurrencyBalances(transactions),
            pendingRentMinor = pendingRentMinor,
            pendingRentCount = pendingRentCount,
            loanReceivableMinor = receivable,
            loanPayableMinor = payable,
            unconvertedCount = unconverted
        )
    }
}
