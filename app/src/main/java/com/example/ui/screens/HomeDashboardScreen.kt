package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.DateUtil
import com.example.core.Money
import com.example.ui.components.*
import com.example.ui.i18n.LocalStrings
import com.example.ui.navigation.Routes
import com.example.ui.theme.*
import com.example.ui.vm.AppUiState

@Composable
fun HomeDashboardScreen(
    state: AppUiState,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val baseCur = state.baseCurrencyEntity
    val isBn = s.isBn
    val bnDigits = state.settings.useBengaliDigits
    val m = state.dashboard
    val nowMs = remember { DateUtil.nowMs() }
    val (curY, curM) = remember { DateUtil.currentYearMonth() }
    val curMonthKey = remember { DateUtil.yearMonthKey(curY, curM) }

    val fmt = { minor: Long -> Money.format(minor, baseCur.symbol, baseCur.decimalDigits, bnDigits) }
    var selectedChartTab by remember { mutableIntStateOf(0) } // 0 = Bar (Inc/Exp), 1 = Line (Income), 2 = Pie (Category)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Premium Royal Blue & Deep Navy Header with Official Logo + Date + Actions + Hero Balance
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(fc.navyDeep, RoyalBlue, Color(0xFF1356B8))
                        ),
                        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Top Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(R.drawable.logo_notebook_mini),
                            contentDescription = "NoteBook Mini Logo",
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.5.dp, GoldAccent, RoundedCornerShape(12.dp))
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "NoteBook Mini",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Box(
                                    modifier = Modifier
                                        .background(GoldAccent, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = baseCur.code,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = DeepNavy,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                text = "${DateUtil.dayOfWeekName(nowMs, isBn)} • ${DateUtil.formatDate(nowMs, "dd MMM yyyy", isBn)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onNavigate(Routes.SEARCH) },
                            modifier = Modifier.testTag("dashboard_search_btn")
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = s.searchTitle, tint = Color.White)
                        }
                        IconButton(
                            onClick = { onNavigate(Routes.REMINDERS) },
                            modifier = Modifier.testTag("dashboard_reminders_btn")
                        ) {
                            Icon(Icons.Outlined.Notifications, contentDescription = s.remindersTitle, tint = GoldLight)
                        }
                        IconButton(
                            onClick = { onNavigate(Routes.SETTINGS) },
                            modifier = Modifier.testTag("dashboard_settings_btn")
                        ) {
                            Icon(Icons.Outlined.Settings, contentDescription = s.settingsTitle, tint = Color.White)
                        }
                    }

                    // Hero Available Balance Card inside header
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White.copy(alpha = 0.11f),
                        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = s.availableBalance,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = GoldLight
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .clickable { onNavigate(Routes.CURRENCY) }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${baseCur.flagEmoji} ${s.offlineBadge}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                            Text(
                                text = fmt(m?.availableBalanceMinor ?: 0L),
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.testTag("dashboard_available_balance")
                            )
                            HorizontalDivider(color = Color.White.copy(alpha = 0.18f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                HeroMiniMetric(
                                    label = s.totalIncome,
                                    value = fmt(m?.totalIncomeMinor ?: 0L),
                                    icon = Icons.Filled.ArrowDownward,
                                    tint = Color(0xFF7BF29A),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onNavigate(Routes.TX_LIST_INCOME) }
                                        .testTag("dashboard_total_income")
                                )
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(36.dp)
                                        .background(Color.White.copy(alpha = 0.2f))
                                )
                                HeroMiniMetric(
                                    label = s.totalExpense,
                                    value = fmt(m?.totalExpenseMinor ?: 0L),
                                    icon = Icons.Filled.ArrowUpward,
                                    tint = Color(0xFFFF8E8E),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onNavigate(Routes.TX_LIST_EXPENSE) }
                                        .testTag("dashboard_total_expense")
                                )
                            }
                        }
                    }

                    // Gold Bottom Accent Stripe
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(48.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(GoldAccent)
                    )
                }
            }
        }

        // Unconverted currency warning banner if any transactions lack manual rate
        if ((m?.unconvertedCount ?: 0) > 0) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { onNavigate(Routes.CURRENCY) },
                    shape = RoundedCornerShape(14.dp),
                    color = fc.warningContainer,
                    border = BorderStroke(1.dp, fc.warning.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.CurrencyExchange, contentDescription = null, tint = fc.warning)
                        Text(
                            text = "${m!!.unconvertedCount} ${s.unconvertedWarning}",
                            style = MaterialTheme.typography.bodySmall,
                            color = fc.warning,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 2. Remaining Main Summary Cards (Total Savings, Prev Month, Current Month)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SmallSummaryCard(
                    title = s.totalSavings,
                    value = fmt(m?.totalSavingsMinor ?: 0L),
                    icon = Icons.Filled.Savings,
                    iconTint = GoldDeep,
                    iconBg = fc.goldContainer,
                    onClick = { onNavigate(Routes.SAVINGS) },
                    modifier = Modifier.weight(1f).testTag("dashboard_savings_card")
                )
                SmallSummaryCard(
                    title = s.prevMonthBalance,
                    value = fmt(m?.previousMonthBalanceMinor ?: 0L),
                    icon = Icons.Filled.History,
                    iconTint = MaterialTheme.colorScheme.primary,
                    iconBg = MaterialTheme.colorScheme.primaryContainer,
                    onClick = { onNavigate(Routes.REPORTS) },
                    modifier = Modifier.weight(1f).testTag("dashboard_prev_month_card")
                )
                SmallSummaryCard(
                    title = s.currMonthBalance,
                    value = fmt(m?.currentMonthBalanceMinor ?: 0L),
                    icon = Icons.Filled.CalendarToday,
                    iconTint = fc.income,
                    iconBg = fc.incomeContainer,
                    onClick = { onNavigate(Routes.REPORTS) },
                    modifier = Modifier.weight(1f).testTag("dashboard_curr_month_card")
                )
            }
        }

        // 3. 8 Quick Actions Grid (2x4)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = s.quickActions,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                val actions = listOf(
                    QAction(s.addIncome, Icons.Filled.ArrowDownward, fc.income, fc.incomeContainer, Routes.ADD_INCOME, "qa_income"),
                    QAction(s.addExpense, Icons.Filled.ArrowUpward, fc.expense, fc.expenseContainer, Routes.ADD_EXPENSE, "qa_expense"),
                    QAction(s.addRent, Icons.Filled.Home, RoyalBlue, RoyalBlueSoft, Routes.RENT, "qa_rent"),
                    QAction(s.addMarket, Icons.Filled.ShoppingCart, Color(0xFFE65100), Color(0xFFFFF0E0), Routes.MARKET, "qa_market"),
                    QAction(s.addBill, Icons.Filled.ReceiptLong, Color(0xFF3949AB), Color(0xFFE8EAF6), Routes.BILLS, "qa_bill"),
                    QAction(s.addLoan, Icons.Filled.Handshake, Color(0xFF6A1B9A), Color(0xFFF3E5F5), Routes.LOANS, "qa_loan"),
                    QAction(s.addNote, Icons.Filled.EditNote, Color(0xFF00695C), Color(0xFFE0F2F1), Routes.NOTEBOOK, "qa_note"),
                    QAction(s.addPhoto, Icons.Filled.PhotoCamera, Color(0xFF0277BD), Color(0xFFE1F5FE), Routes.GALLERY, "qa_photo")
                )
                actions.chunked(4).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        row.forEach { qa ->
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(qa.tag)
                                    .clickable { onNavigate(qa.route) },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                shadowElevation = 1.dp
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .background(qa.bg, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(qa.icon, contentDescription = qa.label, tint = qa.tint, modifier = Modifier.size(20.dp))
                                    }
                                    Text(
                                        text = qa.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Interactive MPAndroidChart Section
        if (state.settings.showChartsOnDashboard && m != null) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when (selectedChartTab) {
                                    0 -> s.monthlyTrend
                                    1 -> if (isBn) "আয়ের প্রবণতা" else "Income Trend"
                                    else -> s.categoryBreakdown
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = s.seeAll,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onNavigate(Routes.REPORTS) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val tabs = if (isBn) listOf("মাসিক বার", "আয় লাইন", "খাত পাই") else listOf("Bar", "Income", "Category")
                            tabs.forEachIndexed { idx, label ->
                                FilterChip(
                                    selected = selectedChartTab == idx,
                                    onClick = { selectedChartTab = idx },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("chart_tab_$idx")
                                )
                            }
                        }

                        when (selectedChartTab) {
                            0 -> MonthlyIncomeExpenseBarChart(
                                months = m.lastSixMonths,
                                currencySymbol = baseCur.symbol,
                                decimals = baseCur.decimalDigits
                            )
                            1 -> TrendLineChart(
                                months = m.lastSixMonths,
                                currencySymbol = baseCur.symbol,
                                decimals = baseCur.decimalDigits,
                                plotIncome = true
                            )
                            else -> CategoryPieChart(
                                items = m.currentMonthSummary.expenseByCategory,
                                currencySymbol = baseCur.symbol,
                                decimals = baseCur.decimalDigits,
                                useBengaliDigits = bnDigits,
                                centerLabel = if (isBn) "মোট ব্যয়" else "Expense"
                            )
                        }
                    }
                }
            }
        }

        // 5. Savings Progress Card
        if (state.settings.showSavingsOnDashboard && m != null) {
            item {
                val target = m.totalSavingsTargetMinor
                val cur = m.totalSavingsMinor
                val pct = if (target > 0L) ((cur.toDouble() / target.toDouble()).toFloat()).coerceIn(0f, 1f) else 0f
                val pctInt = (pct * 100).toInt()
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { onNavigate(Routes.SAVINGS) },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.Savings, contentDescription = null, tint = GoldDeep)
                                Text(s.savingsProgress, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = if (bnDigits) "${Money.toBengaliDigits(pctInt.toString())}%" else "$pctInt%",
                                style = MaterialTheme.typography.titleSmall,
                                color = GoldDeep,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { pct },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(50)),
                            color = GoldAccent,
                            trackColor = fc.goldContainer
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(fmt(cur), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (target > 0L) "${if (isBn) "লক্ষ্য:" else "Target:"} ${fmt(target)}"
                                else (if (isBn) "লক্ষ্য যোগ করুন" else "Tap to add a goal"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 6. Monthly Budget Progress
        if (state.settings.showBudgetOnDashboard && m != null) {
            val monthBudgets = state.budgets.filter { it.yearMonth == curMonthKey && it.currencyCode == baseCur.code }
            val overallBudget = monthBudgets.firstOrNull { it.scopeKey == "OVERALL" }
            if (overallBudget != null || monthBudgets.isNotEmpty()) {
                item {
                    val b = overallBudget ?: monthBudgets.first()
                    val spent = m.currentMonthSummary.expenseMinor
                    val ratio = if (b.limitMinor > 0L) (spent.toDouble() / b.limitMinor.toDouble()).toFloat().coerceIn(0f, 1.2f) else 0f
                    val isWarn = ratio * 100 >= b.warningPercent
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clickable { onNavigate(Routes.BUDGETS) },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(s.budgetProgress, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "${(ratio * 100).toInt()}%",
                                    color = if (isWarn) fc.expense else MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            LinearProgressIndicator(
                                progress = { ratio.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(50)),
                                color = if (isWarn) fc.expense else MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            Text(
                                "${fmt(spent)} / ${fmt(b.limitMinor)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 7. Pending Rent & Outstanding Loans Side-by-Side
        if ((state.settings.showPendingRentOnDashboard || state.settings.showLoansOnDashboard) && m != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.settings.showPendingRentOnDashboard) {
                        StatusAlertCard(
                            title = s.pendingRent,
                            value = fmt(m.pendingRentMinor),
                            subtitle = if (m.pendingRentCount > 0) "${m.pendingRentCount} ${s.unpaid}" else s.paid,
                            tint = if (m.pendingRentCount > 0) fc.expense else fc.income,
                            icon = Icons.Filled.Home,
                            onClick = { onNavigate(Routes.RENT) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (state.settings.showLoansOnDashboard) {
                        StatusAlertCard(
                            title = s.outstandingLoans,
                            value = "${if (isBn) "পাওনা" else "In"} ${fmt(m.loanReceivableMinor)}",
                            subtitle = "${if (isBn) "দেনা" else "Out"} ${fmt(m.loanPayableMinor)}",
                            tint = Color(0xFF6A1B9A),
                            icon = Icons.Filled.Handshake,
                            onClick = { onNavigate(Routes.LOANS) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 8. Upcoming Unpaid Bills
        val unpaidBills = state.bills.filter { !it.isPaid }.sortedBy { it.dueDateMs }.take(3)
        if (state.settings.showUpcomingBillsOnDashboard && unpaidBills.isNotEmpty()) {
            item {
                SectionHeader(title = s.upcomingBills, actionLabel = s.seeAll) { onNavigate(Routes.BILLS) }
            }
            items(unpaidBills, key = { "bill_${it.id}" }) { bill ->
                val cur = state.currenciesByCode[bill.currencyCode] ?: baseCur
                val rem = Money.safeSubtract(bill.amountMinor, bill.paidMinor).coerceAtLeast(0L)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { onNavigate(Routes.BILLS) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = fc.warning)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bill.billName, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                            Text(
                                "${s.due}: ${DateUtil.formatDate(bill.dueDateMs, "dd MMM yyyy", isBn)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            Money.format(rem, cur.symbol, cur.decimalDigits, bnDigits),
                            style = MaterialTheme.typography.titleSmall,
                            color = fc.expense,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 9. Currency-wise Balances (shown when user has multi-currency activity)
        if (state.settings.showCurrencyBalancesOnDashboard && (m?.currencyBalances?.size ?: 0) > 1) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(title = s.currencyBalances, actionLabel = s.seeAll) { onNavigate(Routes.CURRENCY) }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(m!!.currencyBalances) { cb ->
                            val cur = state.currenciesByCode[cb.currencyCode]
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${cur?.flagEmoji ?: ""} ${cb.currencyCode}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text(
                                        Money.format(cb.netBalanceMinor, cur?.symbol ?: cb.currencyCode, cur?.decimalDigits ?: 2, bnDigits),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (cb.netBalanceMinor >= 0) fc.income else fc.expense
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 10. Recent Transactions from Room Database (zero fake records)
        item {
            SectionHeader(title = s.recentTransactions, actionLabel = s.seeAll) {
                onNavigate(Routes.TX_LIST_EXPENSE)
            }
        }
        if (state.transactions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.AccountBalanceWallet,
                    title = s.noTransactionsTitle,
                    subtitle = s.noTransactionsDesc,
                    actionLabel = s.addIncome,
                    onAction = { onNavigate(Routes.ADD_INCOME) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else {
            items(state.transactions.take(8), key = { it.id }) { tx ->
                TransactionRowCard(
                    tx = tx,
                    currency = state.currenciesByCode[tx.currencyCode],
                    useBengaliDigits = bnDigits,
                    isBengali = isBn,
                    onClick = { onNavigate(Routes.txDetail(tx.id)) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

private data class QAction(
    val label: String,
    val icon: ImageVector,
    val tint: Color,
    val bg: Color,
    val route: String,
    val tag: String
)

@Composable
private fun HeroMiniMetric(
    label: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(15.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f), maxLines = 1)
        }
        Text(value, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SmallSummaryCard(
    title: String,
    value: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier.size(32.dp).background(iconBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(17.dp))
            }
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun StatusAlertCard(
    title: String,
    value: String,
    subtitle: String,
    tint: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(18.dp))
                Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(value, style = MaterialTheme.typography.titleSmall, color = tint, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun SectionHeader(title: String, actionLabel: String, onAction: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            text = actionLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onAction)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
