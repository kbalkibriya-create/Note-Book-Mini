package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.DateUtil
import com.example.core.Money
import com.example.domain.CategoryBreakdown
import com.example.export.ReportExportRequest
import com.example.ui.components.CategoryPieChart
import com.example.ui.components.GlassCard
import com.example.ui.components.MonthlyIncomeExpenseBarChart
import com.example.ui.components.NoteBookTopBar
import com.example.ui.components.SingleMonthIncomeExpenseBarChart
import com.example.ui.i18n.LocalStrings
import com.example.ui.navigation.Routes
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
import com.example.ui.vm.ToastType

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
    val context = LocalContext.current

    val (curY, curM) = remember { DateUtil.currentYearMonth() }
    var selectedYear by remember { mutableIntStateOf(curY) }
    var selectedMonth by remember { mutableIntStateOf(curM) }
    var barMode by remember { mutableIntStateOf(0) } // 0 = 6-Month Comparison, 1 = Selected Month

    val summary = remember(selectedYear, selectedMonth, state.transactions, state.settings.baseCurrency, state.currenciesByCode) {
        vm.monthlySummary(selectedYear, selectedMonth)
    }
    val sixMonthSummaries = remember(selectedYear, selectedMonth, state.transactions, state.settings.baseCurrency, state.currenciesByCode) {
        (5 downTo 0).map { offset ->
            var y = selectedYear
            var m = selectedMonth - offset
            while (m <= 0) { m += 12; y -= 1 }
            vm.monthlySummary(y, m)
        }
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

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            vm.savePdfToUri(buildReq(), uri) { ok ->
                vm.showToast(
                    if (ok) {
                        if (isBn) "A4 PDF সফলভাবে সংরক্ষিত হয়েছে" else "A4 PDF saved to device"
                    } else {
                        if (isBn) "PDF সংরক্ষণ ব্যর্থ হয়েছে" else "Could not save PDF"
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
            modifier = Modifier.fillMaxSize().padding(pad).background(Color.Transparent),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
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
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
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

            // MPAndroidChart: Income vs Expense Bar Chart Card
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.BarChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    if (isBn) "আয় বনাম ব্যয় বার চার্ট" else "Income vs Expense Chart",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = barMode == 0,
                                onClick = { barMode = 0 },
                                label = { Text(if (isBn) "৬ মাসের তুলনা" else "6-Month Trend") },
                                modifier = Modifier.testTag("chart_mode_6m")
                            )
                            FilterChip(
                                selected = barMode == 1,
                                onClick = { barMode = 1 },
                                label = { Text(DateUtil.shortMonthName(selectedMonth, isBn)) },
                                modifier = Modifier.testTag("chart_mode_1m")
                            )
                        }
                        if (barMode == 0) {
                            MonthlyIncomeExpenseBarChart(
                                months = sixMonthSummaries,
                                currencySymbol = baseCur.symbol,
                                decimals = baseCur.decimalDigits,
                                showValues = false,
                                useBengaliDigits = bnDigits
                            )
                        } else {
                            SingleMonthIncomeExpenseBarChart(
                                incomeMinor = summary.incomeMinor,
                                expenseMinor = summary.expenseMinor,
                                currencySymbol = baseCur.symbol,
                                decimals = baseCur.decimalDigits,
                                useBengaliDigits = bnDigits
                            )
                        }
                    }
                }
            }

            // Module Breakdown
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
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

            // MPAndroidChart: Category Pie Chart & Interactive Breakdown
            item {
                var showExpenseCats by remember { mutableStateOf(true) }
                var selectedSlice by remember { mutableStateOf<CategoryBreakdown?>(null) }
                val activeList = if (showExpenseCats) summary.expenseByCategory else summary.incomeByCategory
                val activeTotal = if (showExpenseCats) summary.expenseMinor else summary.incomeMinor
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.PieChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                if (showExpenseCats) s.categoryBreakdown else (if (isBn) "খাতভিত্তিক আয়" else "Category-wise Income"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = showExpenseCats,
                                onClick = { showExpenseCats = true; selectedSlice = null },
                                label = { Text(if (isBn) "ব্যয়" else "Expense") }
                            )
                            FilterChip(
                                selected = !showExpenseCats,
                                onClick = { showExpenseCats = false; selectedSlice = null },
                                label = { Text(if (isBn) "আয়" else "Income") }
                            )
                        }
                        CategoryPieChart(
                            items = activeList,
                            currencySymbol = baseCur.symbol,
                            decimals = baseCur.decimalDigits,
                            useBengaliDigits = bnDigits,
                            centerLabel = if (showExpenseCats) (if (isBn) "ব্যয়" else "Expense") else (if (isBn) "আয়" else "Income"),
                            onSliceSelected = { selectedSlice = it }
                        )
                        selectedSlice?.let { slice ->
                            val slicePct = if (activeTotal > 0L) ((slice.amountMinor * 100L) / activeTotal).toInt() else 0
                            val slicePctTxt = if (bnDigits) "${Money.toBengaliDigits(slicePct.toString())}%" else "$slicePct%"
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = Color(slice.colorHex).copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, Color(slice.colorHex).copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(Modifier.size(12.dp).clip(CircleShape).background(Color(slice.colorHex)))
                                        Text(
                                            "${slice.categoryName} ($slicePctTxt)",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        "${fmt(slice.amountMinor)} • ${if (bnDigits) Money.toBengaliDigits(slice.count.toString()) else slice.count}x",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (showExpenseCats) fc.expense else fc.income
                                    )
                                }
                            }
                        }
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
                                        color = Color(cat.colorHex),
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Formatted PDF Backup / Print & Data Export Actions
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            if (isBn) "রিপোর্ট এক্সপোর্ট, সংরক্ষণ ও প্রিন্ট" else "Export, Backup & Print Report",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val fileName = "NoteBookMini_${DateUtil.yearMonthKey(selectedYear, selectedMonth)}.pdf"
                                    savePdfLauncher.launch(fileName)
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_save_pdf"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = "Save PDF", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBn) "Save PDF" else "Save PDF", maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    vm.printPdfReport(
                                        activityContext = context,
                                        request = buildReq(),
                                        jobName = "NoteBookMini_${DateUtil.yearMonthKey(selectedYear, selectedMonth)}"
                                    )
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_print_pdf"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E))
                            ) {
                                Icon(Icons.Filled.Print, contentDescription = "Print PDF", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBn) "প্রিন্ট" else "Print", maxLines = 1)
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { vm.exportReport("PDF", buildReq()) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_share_pdf"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = "Share PDF", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Share PDF", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { vm.exportReport("CSV", buildReq()) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_share_csv"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.TableChart, contentDescription = "CSV", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("CSV", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { vm.exportReport("TXT", buildReq()) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_share_txt"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.Description, contentDescription = "TXT", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("TXT", maxLines = 1)
                            }
                        }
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
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(value, style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = valueColor)
    }
}
