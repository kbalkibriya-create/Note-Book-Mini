package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PictureAsPdf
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
import com.example.ui.components.MonthlyIncomeExpenseBarChart
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel

@Composable
fun YearlyReportScreen(
    state: AppUiState,
    vm: AppViewModel,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val isBn = s.isBn
    val bnDigits = state.settings.useBengaliDigits
    val baseCur = state.baseCurrencyEntity

    var year by remember { mutableIntStateOf(DateUtil.currentYearMonth().first) }
    val yearly = remember(year, state.transactions, state.settings.baseCurrency, state.currenciesByCode) {
        vm.yearlySummary(year)
    }
    val fmt = { m: Long -> Money.format(m, baseCur.symbol, baseCur.decimalDigits, bnDigits) }

    Scaffold(
        topBar = {
            NoteBookTopBar(
                title = s.yearlyReportTitle,
                onBack = onBack,
                actions = {
                    IconButton(onClick = {
                        val yStart = DateUtil.yearStartMs(year)
                        val yEnd = DateUtil.yearEndMs(year)
                        vm.exportReport(
                            "PDF",
                            ReportExportRequest(
                                reportTitle = "${s.yearlyReportTitle} ($year)",
                                dateRangeLabel = "$year",
                                baseCurrency = baseCur,
                                totalIncomeMinor = yearly.totalIncomeMinor,
                                totalExpenseMinor = yearly.totalExpenseMinor,
                                balanceMinor = Money.safeSubtract(yearly.totalIncomeMinor, yearly.totalExpenseMinor),
                                categoryBreakdown = yearly.expenseByCategory,
                                transactions = state.transactions.filter { it.dateMs in yStart..yEnd },
                                currenciesByCode = state.currenciesByCode,
                                isBengali = isBn,
                                useBengaliDigits = bnDigits
                            )
                        )
                    }) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = s.exportPdf)
                    }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { year-- }) { Icon(Icons.Filled.ChevronLeft, null) }
                    Text(if (bnDigits) Money.toBengaliDigits(year.toString()) else "$year", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { year++ }) { Icon(Icons.Filled.ChevronRight, null) }
                }
            }
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReportRow(s.totalIncome, fmt(yearly.totalIncomeMinor), fc.income, bold = true)
                        ReportRow(s.totalExpense, fmt(yearly.totalExpenseMinor), fc.expense, bold = true)
                        ReportRow(if (isBn) "নিট সঞ্চয়" else "Net Savings", fmt(yearly.totalSavingsNetMinor))
                        ReportRow(s.rentTitle, fmt(yearly.totalRentMinor))
                        ReportRow(s.billsTitle, fmt(yearly.totalBillsMinor))
                        ReportRow(s.marketTitle, fmt(yearly.totalMarketMinor))
                        HorizontalDivider()
                        ReportRow(
                            if (isBn) "বার্ষিক উদ্বৃত্ত" else "Annual Net",
                            fmt(Money.safeSubtract(yearly.totalIncomeMinor, yearly.totalExpenseMinor)),
                            MaterialTheme.colorScheme.primary,
                            bold = true
                        )
                    }
                }
            }
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (isBn) "মাসভিত্তিক তুলনা" else "Monthly Comparison", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        MonthlyIncomeExpenseBarChart(months = yearly.monthlySummaries, currencySymbol = baseCur.symbol, decimals = baseCur.decimalDigits)
                    }
                }
            }
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(s.categoryBreakdown, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        CategoryPieChart(
                            items = yearly.expenseByCategory,
                            currencySymbol = baseCur.symbol,
                            decimals = baseCur.decimalDigits,
                            useBengaliDigits = bnDigits,
                            centerLabel = "$year"
                        )
                    }
                }
            }
        }
    }
}
