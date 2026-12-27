package com.example.ui.screens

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
import com.example.data.prefs.AppThemeMode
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
    val settings = LocalGlassSettings.current
    val isDark = settings.themeMode != AppThemeMode.LIGHT
    val baseCur = state.baseCurrencyEntity
    val isBn = s.isBn
    val bnDigits = state.settings.useBengaliDigits
    val m = state.dashboard
    val nowMs = remember { DateUtil.nowMs() }
    val (curY, curM) = remember { DateUtil.currentYearMonth() }
    val curMonthKey = remember { DateUtil.yearMonthKey(curY, curM) }

    val fmt = { minor: Long -> Money.format(minor, baseCur.symbol, baseCur.decimalDigits, bnDigits) }
    var selectedChartTab by remember { mutableIntStateOf(0) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. iOS Glass Header + Glossy Royal Blue & Gold Hero Balance Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Top identity bar floating directly over blurred backdrop
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .background(Color.White.copy(alpha = if (isDark) 0.16f else 0.72f), RoundedCornerShape(16.dp))
                            .border(1.2.dp, GoldAccent.copy(alpha = 0.75f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.logo_notebook_mini),
                            contentDescription = "NoteBook Mini Logo",
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "NoteBook Mini",
                                fontFamily = PlusJakartaFamily,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Box(
                                modifier = Modifier
                                    .background(GoldAccent, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = baseCur.code,
                                    fontFamily = PlusJakartaFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DeepNavy,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = "${DateUtil.dayOfWeekName(nowMs, isBn)} • ${DateUtil.formatDate(nowMs, "dd MMM yyyy", isBn)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    // Frosted circular action buttons
                    GlassIconPill(
                        icon = Icons.Filled.Search,
                        contentDescription = s.searchTitle,
                        tint = MaterialTheme.colorScheme.onBackground,
                        tag = "dashboard_search_btn",
                        onClick = { onNavigate(Routes.SEARCH) }
                    )
                    Spacer(Modifier.width(4.dp))
                    GlassIconPill(
                        icon = Icons.Outlined.Notifications,
                        contentDescription = s.remindersTitle,
                        tint = if (isDark) GoldLight else GoldDeep,
                        tag = "dashboard_reminders_btn",
                        onClick = { onNavigate(Routes.REMINDERS) }
                    )
                    Spacer(Modifier.width(4.dp))
                    GlassIconPill(
                        icon = Icons.Outlined.Settings,
                        contentDescription = s.settingsTitle,
                        tint = MaterialTheme.colorScheme.onBackground,
                        tag = "dashboard_settings_btn",
                        onClick = { onNavigate(Routes.SETTINGS) }
                    )
                }

                // Glossy Translucent Royal Blue & Gold Hero Balance Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    fc.navyDeep.copy(alpha = 0.90f),
                                    RoyalBlue.copy(alpha = 0.88f),
                                    Color(0xFF1A60CC).copy(alpha = 0.86f)
                                )
                            )
                        )
                        .border(
                            width = 1.3.dp,
                            brush = Brush.linearGradient(
                                listOf(Color.White.copy(alpha = 0.55f), GoldLight.copy(alpha = 0.65f), Color.White.copy(alpha = 0.14f))
                            ),
                            shape = RoundedCornerShape(28.dp)
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = s.availableBalance,
                                style = MaterialTheme.typography.labelLarge,
                                color = GoldLight,
                                fontWeight = FontWeight.SemiBold
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f)),
                                modifier = Modifier.clickable { onNavigate(Routes.CURRENCY) }
                            ) {
                                Text(
                                    text = "${baseCur.flagEmoji} ${s.offlineBadge} • v2.0.1",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = fmt(m?.availableBalanceMinor ?: 0L),
                            fontFamily = if (bnDigits) HindSiliguriFamily else DisplayNumberFamily,
                            fontSize = 33.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.testTag("dashboard_available_balance")
                        )
                        HorizontalDivider(color = Color.White.copy(alpha = 0.18f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HeroMiniMetric(
                                label = s.totalIncome,
                                value = fmt(m?.totalIncomeMinor ?: 0L),
                                icon = Icons.Filled.ArrowDownward,
                                topColor = Color(0xFF34D399),
                                bottomColor = Color(0xFF047857),
                                useLatinFont = !bnDigits,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onNavigate(Routes.TX_LIST_INCOME) }
                                    .padding(vertical = 2.dp)
                                    .testTag("dashboard_total_income")
                            )
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(40.dp)
                                    .background(Color.White.copy(alpha = 0.22f))
                            )
                            HeroMiniMetric(
                                label = s.totalExpense,
                                value = fmt(m?.totalExpenseMinor ?: 0L),
                                icon = Icons.Filled.ArrowUpward,
                                topColor = Color(0xFFFB7185),
                                bottomColor = Color(0xFFBE123C),
                                useLatinFont = !bnDigits,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onNavigate(Routes.TX_LIST_EXPENSE) }
                                    .padding(vertical = 2.dp)
                                    .testTag("dashboard_total_expense")
                            )
                        }
                    }
                }
            }
        }

        // Unconverted currency warning banner
        if ((m?.unconvertedCount ?: 0) > 0) {
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    cornerRadius = 18.dp,
                    tintOverride = fc.warningContainer.copy(alpha = 0.85f),
                    onClick = { onNavigate(Routes.CURRENCY) }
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

        // 2. Remaining Main Summary Cards (3D glossy icons + glass cards)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SmallSummaryGlassCard(
                    title = s.totalSavings,
                    value = fmt(m?.totalSavingsMinor ?: 0L),
                    icon = Icons.Filled.Savings,
                    topColor = GoldLight,
                    bottomColor = GoldDeep,
                    useLatinFont = !bnDigits,
                    onClick = { onNavigate(Routes.SAVINGS) },
                    modifier = Modifier.weight(1f).testTag("dashboard_savings_card")
                )
                SmallSummaryGlassCard(
                    title = s.prevMonthBalance,
                    value = fmt(m?.previousMonthBalanceMinor ?: 0L),
                    icon = Icons.Filled.History,
                    topColor = RoyalBlueBright,
                    bottomColor = RoyalBlue,
                    useLatinFont = !bnDigits,
                    onClick = { onNavigate(Routes.REPORTS) },
                    modifier = Modifier.weight(1f).testTag("dashboard_prev_month_card")
                )
                SmallSummaryGlassCard(
                    title = s.currMonthBalance,
                    value = fmt(m?.currentMonthBalanceMinor ?: 0L),
                    icon = Icons.Filled.CalendarToday,
                    topColor = Color(0xFF34D399),
                    bottomColor = Color(0xFF047857),
                    useLatinFont = !bnDigits,
                    onClick = { onNavigate(Routes.REPORTS) },
                    modifier = Modifier.weight(1f).testTag("dashboard_curr_month_card")
                )
            }
        }

        // 3. 8 Quick Actions Grid (2x4) with 3D Glossy Icons inside GlassCard
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                cornerRadius = 26.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = s.quickActions,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val actions = listOf(
                        QAction3D(s.addIncome, Icons.Filled.ArrowDownward, Color(0xFF34D399), Color(0xFF047857), Routes.ADD_INCOME, "qa_income"),
                        QAction3D(s.addExpense, Icons.Filled.ArrowUpward, Color(0xFFFB7185), Color(0xFFBE123C), Routes.ADD_EXPENSE, "qa_expense"),
                        QAction3D(s.addRent, Icons.Filled.Home, RoyalBlueBright, RoyalBlue, Routes.RENT, "qa_rent"),
                        QAction3D(s.addMarket, Icons.Filled.ShoppingCart, Color(0xFFFB923C), Color(0xFFC2410C), Routes.MARKET, "qa_market"),
                        QAction3D(s.addBill, Icons.Filled.ReceiptLong, Color(0xFF818CF8), Color(0xFF3730A3), Routes.BILLS, "qa_bill"),
                        QAction3D(s.addLoan, Icons.Filled.Handshake, Color(0xFFC084FC), Color(0xFF6B21A8), Routes.LOANS, "qa_loan"),
                        QAction3D(s.addNote, Icons.Filled.EditNote, Color(0xFF2DD4BF), Color(0xFF0F766E), Routes.NOTEBOOK, "qa_note"),
                        QAction3D(s.addPhoto, Icons.Filled.PhotoCamera, Color(0xFF38BDF8), Color(0xFF0369A1), Routes.GALLERY, "qa_photo")
                    )
                    actions.chunked(4).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row.forEach { qa ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .testTag(qa.tag)
                                        .clickable { onNavigate(qa.route) }
                                        .padding(vertical = 6.dp, horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Icon3DBadge(
                                        icon = qa.icon,
                                        topColor = qa.topColor,
                                        bottomColor = qa.bottomColor,
                                        contentDescription = qa.label,
                                        size = 48.dp,
                                        iconSize = 23.dp,
                                        cornerRadius = 15.dp
                                    )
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

        // 4. Interactive MPAndroidChart Glass Card
        if (state.settings.showChartsOnDashboard && m != null) {
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    cornerRadius = 24.dp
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
                                fontWeight = FontWeight.Bold,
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

        // 5. Savings Progress Glass Card
        if (state.settings.showSavingsOnDashboard && m != null) {
            item {
                val target = m.totalSavingsTargetMinor
                val cur = m.totalSavingsMinor
                val pct = if (target > 0L) ((cur.toDouble() / target.toDouble()).toFloat()).coerceIn(0f, 1f) else 0f
                val pctInt = (pct * 100).toInt()
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    cornerRadius = 22.dp,
                    onClick = { onNavigate(Routes.SAVINGS) }
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon3DBadge(
                                    icon = Icons.Filled.Savings,
                                    topColor = GoldLight,
                                    bottomColor = GoldDeep,
                                    size = 36.dp,
                                    iconSize = 19.dp,
                                    cornerRadius = 11.dp
                                )
                                Text(s.savingsProgress, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = if (bnDigits) "${Money.toBengaliDigits(pctInt.toString())}%" else "$pctInt%",
                                fontFamily = if (bnDigits) HindSiliguriFamily else DisplayNumberFamily,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isDark) GoldLight else GoldDeep,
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
                            trackColor = fc.goldContainer.copy(alpha = 0.65f)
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
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        cornerRadius = 22.dp,
                        onClick = { onNavigate(Routes.BUDGETS) }
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(s.budgetProgress, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "${(ratio * 100).toInt()}%",
                                    fontFamily = DisplayNumberFamily,
                                    color = if (isWarn) fc.expense else MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            LinearProgressIndicator(
                                progress = { ratio.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(50)),
                                color = if (isWarn) fc.expense else MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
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

        // 7. Pending Rent & Outstanding Loans
        if ((state.settings.showPendingRentOnDashboard || state.settings.showLoansOnDashboard) && m != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.settings.showPendingRentOnDashboard) {
                        StatusAlertGlassCard(
                            title = s.pendingRent,
                            value = fmt(m.pendingRentMinor),
                            subtitle = if (m.pendingRentCount > 0) "${m.pendingRentCount} ${s.unpaid}" else s.paid,
                            tint = if (m.pendingRentCount > 0) fc.expense else fc.income,
                            icon = Icons.Filled.Home,
                            topColor = RoyalBlueBright,
                            bottomColor = RoyalBlue,
                            onClick = { onNavigate(Routes.RENT) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (state.settings.showLoansOnDashboard) {
                        StatusAlertGlassCard(
                            title = s.outstandingLoans,
                            value = "${if (isBn) "পাওনা" else "In"} ${fmt(m.loanReceivableMinor)}",
                            subtitle = "${if (isBn) "দেনা" else "Out"} ${fmt(m.loanPayableMinor)}",
                            tint = if (isDark) Color(0xFFD8B4FE) else Color(0xFF6A1B9A),
                            icon = Icons.Filled.Handshake,
                            topColor = Color(0xFFC084FC),
                            bottomColor = Color(0xFF6B21A8),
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
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    cornerRadius = 18.dp,
                    onClick = { onNavigate(Routes.BILLS) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon3DBadge(
                            icon = Icons.Filled.ReceiptLong,
                            topColor = Color(0xFF818CF8),
                            bottomColor = Color(0xFF3730A3),
                            size = 38.dp,
                            iconSize = 19.dp,
                            cornerRadius = 12.dp
                        )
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

        // 9. Currency-wise Balances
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
                            GlassCard(cornerRadius = 18.dp) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${cur?.flagEmoji ?: ""} ${cb.currencyCode}", fontFamily = PlusJakartaFamily, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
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
                GlassCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    cornerRadius = 24.dp
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon3DBadge(
                            icon = Icons.Filled.AccountBalanceWallet,
                            topColor = RoyalBlueBright,
                            bottomColor = RoyalBlue,
                            size = 54.dp,
                            iconSize = 28.dp,
                            cornerRadius = 18.dp,
                            iconTint = GoldLight
                        )
                        Text(s.noTransactionsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Text(s.noTransactionsDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(2.dp))
                        Button(
                            onClick = { onNavigate(Routes.ADD_INCOME) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.addIncome, fontWeight = FontWeight.Bold)
                        }
                    }
                }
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

private data class QAction3D(
    val label: String,
    val icon: ImageVector,
    val topColor: Color,
    val bottomColor: Color,
    val route: String,
    val tag: String
)

@Composable
private fun GlassIconPill(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    tag: String,
    onClick: () -> Unit
) {
    val isDark = LocalGlassSettings.current.themeMode != AppThemeMode.LIGHT
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .clip(CircleShape)
            .background(if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.72f))
            .border(1.dp, if (isDark) Color.White.copy(alpha = 0.24f) else Color.White, CircleShape)
            .testTag(tag)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun HeroMiniMetric(
    label: String,
    value: String,
    icon: ImageVector,
    topColor: Color,
    bottomColor: Color,
    useLatinFont: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon3DBadge(
            icon = icon,
            topColor = topColor,
            bottomColor = bottomColor,
            size = 32.dp,
            iconSize = 16.dp,
            cornerRadius = 11.dp
        )
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f), maxLines = 1)
            Text(
                value,
                fontFamily = if (useLatinFont) DisplayNumberFamily else HindSiliguriFamily,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SmallSummaryGlassCard(
    title: String,
    value: String,
    icon: ImageVector,
    topColor: Color,
    bottomColor: Color,
    useLatinFont: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        cornerRadius = 20.dp,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Icon3DBadge(
                icon = icon,
                topColor = topColor,
                bottomColor = bottomColor,
                contentDescription = title,
                size = 34.dp,
                iconSize = 17.dp,
                cornerRadius = 11.dp
            )
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                value,
                fontFamily = if (useLatinFont) DisplayNumberFamily else HindSiliguriFamily,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatusAlertGlassCard(
    title: String,
    value: String,
    subtitle: String,
    tint: Color,
    icon: ImageVector,
    topColor: Color,
    bottomColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        cornerRadius = 20.dp,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon3DBadge(
                    icon = icon,
                    topColor = topColor,
                    bottomColor = bottomColor,
                    contentDescription = title,
                    size = 30.dp,
                    iconSize = 16.dp,
                    cornerRadius = 10.dp
                )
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
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onAction)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
