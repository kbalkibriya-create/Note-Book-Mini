package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.DateUtil
import com.example.core.Money
import com.example.export.ReportExportRequest
import com.example.ui.components.CategoryPieChart
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.navigation.Routes
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel

@Composable
fun MonthlyReportScreen(
    state: AppUiState,
    vm: AppViewModel,
    onNavigate: (String) -> Unit
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val isBn = s.isBn
    val bnDigits = state.settings.useBengaliDigits
    val baseCur = state.baseCurrencyEntity

    val (curY, curM) = remember { DateUtil.currentYearMonth() }
    var selectedYear by remember { mutableIntStateOf(curY) }
    var selectedMonth by remember { mutableIntStateOf(curM) }

    val summary = remember(selectedYear, selectedMonth, state.transactions, state.settings.baseCurrency, state.currenciesByCode) {
        vm.monthlySummary(selectedYear, selectedMonth)
    }
    val monthStart = DateUtil.monthStartMs(selectedYear, selectedMonth)
    val monthEnd = DateUtil.monthEndMs(selectedYear, selectedMonth)
    val monthTxs = remember(state.transactions, monthStart, monthEnd) {
        state.transactions.filter { it.dateMs in monthStart..monthEnd }
    }
    val fmt = { m: Long -> Money.format(m, baseCur.symbol, baseCur.decimalDigits, bnDigits) }
    val buildReq = {
        ReportExportRequest(
            reportTitle = s.monthlyReportTitle,
            dateRangeLabel = "${DateUtil.monthName(selectedMonth, isBn)} $selectedYear",
            baseCurrency = baseCur,
            openingMinor = summary.openingBalanceMinor,
            totalIncomeMinor = summary.incomeMinor,
            totalExpenseMinor = summary.expenseMinor,
            balanceMinor = summary.closingBalanceMinor,
            categoryBreakdown = summary.expenseByCategory,
            transactions = monthTxs,
            currenciesByCode = state.currenciesByCode,
            isBengali = isBn,
            useBengaliDigits = bnDigits
        )
    }

    Scaffold(
        topBar = {
            NoteBookTopBar(
                title = s.monthlyReportTitle,
                actions = {
                    TextButton(onClick = { onNavigate(Routes.YEARLY_REPORT) }) {
                        Text(if (isBn) "বার্ষিক" else "Yearly", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Year & Month Selector
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { selectedYear-- }) { Icon(Icons.Filled.ChevronLeft, "Previous year") }
                    Text(if (bnDigits) Money.toBengaliDigits(selectedYear.toString()) else "$selectedYear", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { selectedYear++ }) { Icon(Icons.Filled.ChevronRight, "Next year") }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items((1..12).toList()) { m ->
                        FilterChip(
                            selected = selectedMonth == m,
                            onClick = { selectedMonth = m },
                            label = { Text(DateUtil.shortMonthName(m, isBn)) }
                        )
                    }
                }
            }

            // Closing Balance Formula Breakdown Card
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${DateUtil.monthName(selectedMonth, isBn)} $selectedYear", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        ReportRow(s.openingBalance, fmt(summary.openingBalanceMinor))
                        ReportRow(s.totalIncome, "+${fmt(summary.incomeMinor)}", fc.income)
                        ReportRow(s.totalExpense, "-${fmt(summary.expenseMinor)}", fc.expense)
                        ReportRow(if (isBn) "নিট ট্রান্সফার / ধার / সঞ্চয়" else "Net Transfers / Loans / Savings", fmt(summary.netTransfersMinor))
                        HorizontalDivider()
                        ReportRow(s.closingBalance, fmt(summary.closingBalanceMinor), MaterialTheme.colorScheme.primary, bold = true)
                    }
                }
            }

            // Module Breakdown
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (isBn) "মডিউলভিত্তিক হিসাব" else "Module Breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        ReportRow(s.rentTitle, fmt(summary.rentPaidMinor))
                        ReportRow(s.billsTitle, fmt(summary.billsPaidMinor))
                        ReportRow(s.marketTitle, fmt(summary.marketExpenseMinor))
                        ReportRow(if (isBn) "ধার দেওয়া" else "Loan Given", fmt(summary.loanGivenMinor))
                        ReportRow(if (isBn) "ধার ফেরত পাওয়া" else "Loan Returned", fmt(summary.loanGivenReturnedMinor))
                        ReportRow(if (isBn) "ধার নেওয়া" else "Loan Borrowed", fmt(summary.loanBorrowedMinor))
                        ReportRow(if (isBn) "দেনা পরিশোধ" else "Loan Repaid", fmt(summary.loanBorrowedRepaidMinor))
                        ReportRow(if (isBn) "সঞ্চয় জমা" else "Savings Deposit", fmt(summary.savingsDepositMinor))
                        ReportRow(if (isBn) "সঞ্চয় উত্তোলন" else "Savings Withdraw", fmt(summary.savingsWithdrawMinor))
                    }
                }
            }

            // Category Chart & Detailed Breakdown
            item {
                var showExpenseCats by remember { mutableStateOf(true) }
                val activeList = if (showExpenseCats) summary.expenseByCategory else summary.incomeByCategory
                val activeTotal = if (showExpenseCats) summary.expenseMinor else summary.incomeMinor
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (showExpenseCats) s.categoryBreakdown else (if (isBn) "খাতভিত্তিক আয়" else "Category-wise Income"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = showExpenseCats,
                                onClick = { showExpenseCats = true },
                                label = { Text(if (isBn) "ব্যয়" else "Expense") }
                            )
                            FilterChip(
                                selected = !showExpenseCats,
                                onClick = { showExpenseCats = false },
                                label = { Text(if (isBn) "আয়" else "Income") }
                            )
                        }
                        CategoryPieChart(
                            items = activeList,
                            currencySymbol = baseCur.symbol,
                            decimals = baseCur.decimalDigits,
                            useBengaliDigits = bnDigits,
                            centerLabel = if (showExpenseCats) (if (isBn) "ব্যয়" else "Expense") else (if (isBn) "আয়" else "Income")
                        )
                        if (activeList.isNotEmpty() && activeTotal > 0L) {
                            HorizontalDivider()
                            activeList.forEach { cat ->
                                val ratio = (cat.amountMinor.toDouble() / activeTotal.toDouble()).toFloat().coerceIn(0f, 1f)
                                val pctInt = (ratio * 100).toInt()
                                val pctLabel = if (bnDigits) "${Money.toBengaliDigits(pctInt.toString())}%" else "$pctInt%"
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            "${cat.categoryName} (${if (bnDigits) Money.toBengaliDigits(cat.count.toString()) else cat.count})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            "${fmt(cat.amountMinor)} • $pctLabel",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (showExpenseCats) fc.expense else fc.income
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { ratio },
                                        modifier = Modifier.fillMaxWidth().height(6.dp),
                                        color = androidx.compose.ui.graphics.Color(cat.colorHex),
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Export Actions
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.exportReport("PDF", buildReq()) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.PictureAsPdf, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF")
                    }
                    OutlinedButton(onClick = { vm.exportReport("CSV", buildReq()) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.TableChart, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CSV")
                    }
                    OutlinedButton(onClick = { vm.exportReport("TXT", buildReq()) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Description, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("TXT")
                    }
                }
            }
        }
    }
}

@Composable
fun ReportRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(value, style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = valueColor)
    }
}
