package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.DateUtil
import com.example.core.Money
import com.example.export.ReportExportRequest
import com.example.ui.components.CategoryPieChart
import com.example.ui.components.GlassCard
import com.example.ui.components.MonthlyIncomeExpenseBarChart
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
import com.example.ui.vm.ToastType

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
    val context = LocalContext.current

    var year by remember { mutableIntStateOf(DateUtil.currentYearMonth().first) }
    val yearly = remember(year, state.transactions, state.settings.baseCurrency, state.currenciesByCode) {
        vm.yearlySummary(year)
    }
    val fmt = { m: Long -> Money.format(m, baseCur.symbol, baseCur.decimalDigits, bnDigits) }
    val buildReq = {
        val yStart = DateUtil.yearStartMs(year)
        val yEnd = DateUtil.yearEndMs(year)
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
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            vm.savePdfToUri(buildReq(), uri) { ok ->
                vm.showToast(
                    if (ok) {
                        if (isBn) "বার্ষিক PDF সংরক্ষিত হয়েছে" else "Yearly PDF saved"
                    } else {
                        if (isBn) "PDF সংরক্ষণ ব্যর্থ" else "Could not save PDF"
                    },
                    if (ok) ToastType.SAVED else ToastType.WARNING
                )
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            NoteBookTopBar(
                title = s.yearlyReportTitle,
                onBack = onBack,
                actions = {
                    IconButton(onClick = { vm.printPdfReport(context, buildReq(), "NoteBookMini_Yearly_$year") }) {
                        Icon(Icons.Filled.Print, contentDescription = "Print Yearly PDF")
                    }
                    IconButton(onClick = { vm.exportReport("PDF", buildReq()) }) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = s.exportPdf)
                    }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad).background(Color.Transparent),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { year-- }) { Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous year") }
                    Text(if (bnDigits) Money.toBengaliDigits(year.toString()) else "$year", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { year++ }) { Icon(Icons.Filled.ChevronRight, contentDescription = "Next year") }
                }
            }
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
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
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (isBn) "মাসভিত্তিক আয় বনাম ব্যয় তুলনা" else "Monthly Income vs Expense", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        MonthlyIncomeExpenseBarChart(
                            months = yearly.monthlySummaries,
                            currencySymbol = baseCur.symbol,
                            decimals = baseCur.decimalDigits,
                            useBengaliDigits = bnDigits
                        )
                    }
                }
            }
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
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
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { savePdfLauncher.launch("NoteBookMini_Yearly_$year.pdf") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("yearly_save_pdf_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save PDF")
                    }
                    Button(
                        onClick = { vm.printPdfReport(context, buildReq(), "NoteBookMini_Yearly_$year") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("yearly_print_pdf_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E))
                    ) {
                        Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "প্রিন্ট" else "Print")
                    }
                }
            }
        }
    }
}
