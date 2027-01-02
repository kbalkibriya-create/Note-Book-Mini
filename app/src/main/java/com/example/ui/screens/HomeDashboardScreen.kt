package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.DateUtil
import com.example.core.Money
import com.example.data.db.TransactionEntity
import com.example.data.db.TxType
import com.example.data.prefs.AppThemeMode
import com.example.data.prefs.BalanceCardStyle
import com.example.domain.AccountingEngine
import com.example.ui.components.*
import com.example.ui.i18n.LocalStrings
import com.example.ui.navigation.Routes
import com.example.ui.theme.*
import com.example.ui.vm.AppUiState

@Composable
fun HomeDashboardScreen(
    state: AppUiState,
    onNavigate: (String) -> Unit,
    onCycleTheme: () -> Unit,
    onTogglePrivacy: () -> Unit,
    onToggleCardStyle: () -> Unit = {},
    onOpenExpenseMonth: (String) -> Unit = { onNavigate(Routes.TX_LIST_EXPENSE) },
    onDeleteTx: ((Long) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val settings = LocalGlassSettings.current
    val isDark = settings.themeMode != AppThemeMode.LIGHT
    val hideBal = settings.hideBalances
    val baseCur = state.baseCurrencyEntity
    val isBn = s.isBn
    val bnDigits = state.settings.useBengaliDigits
    val m = state.dashboard
    val nowMs = remember { DateUtil.nowMs() }
    val (curY, curM) = remember { DateUtil.currentYearMonth() }
    val (prevY, prevM) = remember(curY, curM) { DateUtil.prevMonth(curY, curM) }
    val (nextY, nextM) = remember(curY, curM) { DateUtil.nextMonth(curY, curM) }
    val curMonthKey = remember { DateUtil.yearMonthKey(curY, curM) }

    val fmt = { minor: Long ->
        if (hideBal) "${baseCur.symbol} ••••"
        else Money.format(minor, baseCur.symbol, baseCur.decimalDigits, bnDigits)
    }
    var selectedChartTab by remember { mutableIntStateOf(0) }
    var longPressedTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var confirmingDeleteTx by remember { mutableStateOf<TransactionEntity?>(null) }

    val prevMonthExp = remember(state.transactions, state.settings.baseCurrency, state.currenciesByCode, prevY, prevM) {
        val start = DateUtil.monthStartMs(prevY, prevM)
        val end = DateUtil.monthEndMs(prevY, prevM)
        state.transactions.filter { it.type == TxType.EXPENSE && it.dateMs in start..end }.fold(0L) { acc, tx ->
            val b = AccountingEngine.resolveBaseMinor(tx, state.settings.baseCurrency, state.currenciesByCode)
            if (b != null) Money.safeAdd(acc, b) else acc
        }
    }
    val currMonthExp = remember(state.transactions, state.settings.baseCurrency, state.currenciesByCode, curY, curM) {
        val start = DateUtil.monthStartMs(curY, curM)
        val end = DateUtil.monthEndMs(curY, curM)
        state.transactions.filter { it.type == TxType.EXPENSE && it.dateMs in start..end }.fold(0L) { acc, tx ->
            val b = AccountingEngine.resolveBaseMinor(tx, state.settings.baseCurrency, state.currenciesByCode)
            if (b != null) Money.safeAdd(acc, b) else acc
        }
    }
    val nextMonthExp = remember(state.transactions, state.settings.baseCurrency, state.currenciesByCode, nextY, nextM) {
        val start = DateUtil.monthStartMs(nextY, nextM)
        val end = DateUtil.monthEndMs(nextY, nextM)
        state.transactions.filter { it.type == TxType.EXPENSE && it.dateMs in start..end }.fold(0L) { acc, tx ->
            val b = AccountingEngine.resolveBaseMinor(tx, state.settings.baseCurrency, state.currenciesByCode)
            if (b != null) Money.safeAdd(acc, b) else acc
        }
    }

    // Theme icon rotates smoothly when theme mode changes
    val themeIcon = when (settings.themeMode) {
        AppThemeMode.LIGHT -> Icons.Filled.LightMode
        AppThemeMode.DARK -> Icons.Filled.DarkMode
        AppThemeMode.AMOLED -> Icons.Filled.Bedtime
    }
    val themeTint by animateColorAsState(
        targetValue = when (settings.themeMode) {
            AppThemeMode.LIGHT -> Color(0xFFD97706)
            AppThemeMode.DARK -> Color(0xFF93C5FD)
            AppThemeMode.AMOLED -> GoldLight
        },
        label = "themeIconTint"
    )
    val themeRot by animateFloatAsState(
        targetValue = when (settings.themeMode) {
            AppThemeMode.LIGHT -> 0f
            AppThemeMode.DARK -> 180f
            AppThemeMode.AMOLED -> 360f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "themeRot"
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(bottom = 114.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. iOS Glass Header (Search, Theme Toggle, Reminders — NO Settings icon here; Settings lives strictly in bottom dock)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .background(Color.White.copy(alpha = if (isDark) 0.16f else 0.72f), RoundedCornerShape(16.dp))
                            .border(1.3.dp, GoldAccent.copy(alpha = 0.78f), RoundedCornerShape(16.dp)),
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
                    // Header Action Pills: Search, Live Theme Switcher, Reminders (Settings only in bottom nav)
                    GlassIconPill(
                        icon = Icons.Filled.Search,
                        contentDescription = s.searchTitle,
                        tint = MaterialTheme.colorScheme.onBackground,
                        tag = "dashboard_search_btn",
                        onClick = { onNavigate(Routes.SEARCH) }
                    )
                    Spacer(Modifier.width(6.dp))
                    GlassIconPill(
                        icon = themeIcon,
                        contentDescription = if (isBn) "থিম পরিবর্তন" else "Switch Theme",
                        tint = themeTint,
                        tag = "dashboard_theme_toggle_btn",
                        iconRotation = themeRot,
                        onClick = onCycleTheme
                    )
                    Spacer(Modifier.width(6.dp))
                    GlassIconPill(
                        icon = Icons.Outlined.Notifications,
                        contentDescription = s.remindersTitle,
                        tint = if (isDark) GoldLight else GoldDeep,
                        tag = "dashboard_reminders_btn",
                        onClick = { onNavigate(Routes.REMINDERS) }
                    )
                }

                // Glossy Translucent Royal Blue & Gold Hero Balance Card
                val incomeMinor = m?.totalIncomeMinor ?: 0L
                val expenseMinor = m?.totalExpenseMinor ?: 0L
                val spendRatio = if (incomeMinor > 0L) (expenseMinor.toDouble() / incomeMinor.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
                val spendPct = (spendRatio * 100).toInt()
                val remainingFromIncome = incomeMinor - expenseMinor
                val healthLabel = when {
                    incomeMinor == 0L && expenseMinor == 0L -> if (isBn) "হিসাব শুরু করুন" else "Ready"
                    remainingFromIncome > 0L && spendPct <= 70 -> if (isBn) "স্বাস্থ্যকর সঞ্চয়" else "Healthy Surplus"
                    remainingFromIncome >= 0L -> if (isBn) "ভারসাম্যপূর্ণ" else "Balanced"
                    else -> if (isBn) "আয়ের চেয়ে ব্যয় বেশি" else "Over Income"
                }
                val healthColor = when {
                    remainingFromIncome > 0L && spendPct <= 70 -> Color(0xFF4ADE80)
                    remainingFromIncome >= 0L -> GoldLight
                    else -> Color(0xFFFF8A80)
                }

                // Metallic VISA / Mastercard Branded Balance Card (Name: NoteBook Mini)
                val isMastercard = settings.balanceCardStyle == BalanceCardStyle.MASTERCARD
                val cardGradient = when {
                    isMastercard && settings.themeMode == AppThemeMode.AMOLED -> listOf(
                        Color(0xFF0A0A0D), Color(0xFF1F161B), Color(0xFF2D1714)
                    )
                    isMastercard -> listOf(
                        Color(0xFF16181F), Color(0xFF252834), Color(0xFF3A1F24)
                    )
                    settings.themeMode == AppThemeMode.AMOLED -> listOf(
                        Color(0xFF071122), Color(0xFF0E234E), Color(0xFF183A76)
                    )
                    else -> listOf(
                        fc.navyDeep,
                        RoyalBlue,
                        Color(0xFF1D66D4)
                    )
                }
                val cardBorderColors = if (isMastercard) {
                    listOf(Color(0xFFFFB74D).copy(alpha = 0.72f), Color(0xFFEF5350).copy(alpha = 0.55f), Color.White.copy(alpha = 0.16f))
                } else {
                    listOf(Color.White.copy(alpha = 0.68f), GoldLight.copy(alpha = 0.78f), Color.White.copy(alpha = 0.16f))
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(Brush.linearGradient(colors = cardGradient))
                        .border(
                            width = 1.4.dp,
                            brush = Brush.linearGradient(cardBorderColors),
                            shape = RoundedCornerShape(26.dp)
                        )
                ) {
                    // Subtle metallic holographic sheen arcs
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawCircle(
                            color = (if (isMastercard) Color(0xFFEB001B) else Color(0xFF60A5FA)).copy(alpha = 0.16f),
                            radius = size.minDimension * 0.85f,
                            center = Offset(size.width * 0.92f, size.height * 0.10f)
                        )
                        drawCircle(
                            color = (if (isMastercard) Color(0xFFF79E1B) else GoldLight).copy(alpha = 0.12f),
                            radius = size.minDimension * 0.65f,
                            center = Offset(size.width * 0.08f, size.height * 0.96f)
                        )
                        drawArc(
                            color = Color.White.copy(alpha = 0.09f),
                            startAngle = -35f,
                            sweepAngle = 140f,
                            useCenter = false,
                            topLeft = Offset(-size.width * 0.15f, -size.height * 0.45f),
                            size = Size(size.width * 1.15f, size.height * 1.35f),
                            style = Stroke(width = 2.5f)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Top Row: App Brand Name ("NoteBook Mini") + Tappable VISA / Mastercard Emblem
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Realistic Metallic Gold EMV Chip
                                Canvas(modifier = Modifier.size(width = 36.dp, height = 26.dp)) {
                                    drawRoundRect(
                                        brush = Brush.linearGradient(listOf(Color(0xFFFFE57F), Color(0xFFD4A017), Color(0xFFFFF1A8))),
                                        cornerRadius = CornerRadius(6f, 6f)
                                    )
                                    drawRoundRect(
                                        color = Color(0xFF8C6200).copy(alpha = 0.55f),
                                        cornerRadius = CornerRadius(6f, 6f),
                                        style = Stroke(width = 1.4f)
                                    )
                                    drawLine(Color(0xFF8C6200).copy(alpha = 0.5f), Offset(0f, size.height * 0.35f), Offset(size.width, size.height * 0.35f), 1.1f)
                                    drawLine(Color(0xFF8C6200).copy(alpha = 0.5f), Offset(0f, size.height * 0.65f), Offset(size.width, size.height * 0.65f), 1.1f)
                                    drawLine(Color(0xFF8C6200).copy(alpha = 0.5f), Offset(size.width * 0.34f, 0f), Offset(size.width * 0.34f, size.height), 1.1f)
                                    drawLine(Color(0xFF8C6200).copy(alpha = 0.5f), Offset(size.width * 0.66f, 0f), Offset(size.width * 0.66f, size.height), 1.1f)
                                }
                                Icon(
                                    imageVector = Icons.Filled.Wifi,
                                    contentDescription = "Contactless",
                                    tint = Color.White.copy(alpha = 0.72f),
                                    modifier = Modifier
                                        .size(18.dp)
                                        .graphicsLayer { rotationZ = 90f }
                                )
                                Column {
                                    Text(
                                        text = "NoteBook Mini",
                                        fontFamily = PlusJakartaFamily,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = if (isMastercard) "MASTERCARD PLATINUM" else "VISA SIGNATURE",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, letterSpacing = 1.sp),
                                        color = GoldLight.copy(alpha = 0.9f),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Tappable Network Badge (switches VISA ↔ Mastercard!)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onToggleCardStyle() }
                                    .testTag("balance_card_network_toggle")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isMastercard) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .background(Color(0xFFEB001B), CircleShape)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .offset(x = (-7).dp)
                                                    .size(20.dp)
                                                    .background(Color(0xFFF79E1B).copy(alpha = 0.92f), CircleShape)
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "VISA",
                                            fontFamily = PlusJakartaFamily,
                                            fontStyle = FontStyle.Italic,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 18.sp,
                                            letterSpacing = 1.2.sp,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        // Balance Tap Zone (Tap to Show / Hide Balance)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onTogglePrivacy() }
                                .testTag("dashboard_balance_tap_zone")
                                .padding(vertical = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = s.availableBalance.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
                                        color = GoldLight,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Icon(
                                        imageVector = if (hideBal) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (isBn) "ব্যালেন্স লুকান/দেখান" else "Hide/Show Balance",
                                        tint = Color.White.copy(alpha = 0.80f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.White.copy(alpha = 0.14f),
                                    border = BorderStroke(0.8.dp, healthColor.copy(alpha = 0.6f)),
                                    modifier = Modifier.clickable { onNavigate(Routes.CURRENCY) }
                                ) {
                                    Text(
                                        text = "${baseCur.flagEmoji} ${baseCur.code} • $healthLabel",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = healthColor,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = fmt(m?.availableBalanceMinor ?: 0L),
                                fontFamily = if (bnDigits && !hideBal) HindSiliguriFamily else DisplayNumberFamily,
                                fontSize = 31.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.testTag("dashboard_available_balance")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "••••  ••••  ••••  2027",
                                    fontFamily = DisplayNumberFamily,
                                    fontSize = 13.sp,
                                    letterSpacing = 1.6.sp,
                                    color = Color.White.copy(alpha = 0.82f),
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "VALID THRU 12/30",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, letterSpacing = 0.8.sp),
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        // Live Income − Expense Visual Ratio Bar
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isBn)
                                        "আয় থেকে খরচ: ${if (bnDigits) Money.toBengaliDigits(spendPct.toString()) else spendPct}%"
                                    else
                                        "Spent of Income: $spendPct%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.86f)
                                )
                                Text(
                                    text = if (isBn) "বাকি আয়: ${fmt(remainingFromIncome)}" else "Left: ${fmt(remainingFromIncome)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = healthColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.20f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(spendRatio)
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            Brush.horizontalGradient(
                                                if (spendPct > 90) listOf(Color(0xFFFB923C), Color(0xFFEF4444))
                                                else listOf(Color(0xFF34D399), GoldLight)
                                            )
                                        )
                                )
                            }
                        }

                        HorizontalDivider(color = Color.White.copy(alpha = 0.18f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HeroMiniMetric(
                                label = s.totalIncome,
                                value = fmt(incomeMinor),
                                icon = Icons.Filled.ArrowDownward,
                                topColor = Color(0xFF34D399),
                                bottomColor = Color(0xFF047857),
                                useLatinFont = !bnDigits || hideBal,
                                animPhase = 0,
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
                                value = fmt(expenseMinor),
                                icon = Icons.Filled.ArrowUpward,
                                topColor = Color(0xFFFB7185),
                                bottomColor = Color(0xFFBE123C),
                                useLatinFont = !bnDigits || hideBal,
                                animPhase = 450,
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
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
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

        // 2. Remaining Summary Cards with Live Animated 3D Icons
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SmallSummaryGlassCard(
                    title = s.totalSavings,
                    value = fmt(m?.totalSavingsMinor ?: 0L),
                    icon = Icons.Filled.Savings,
                    topColor = GoldLight,
                    bottomColor = GoldDeep,
                    useLatinFont = !bnDigits || hideBal,
                    animOffsetMs = 0,
                    onClick = { onNavigate(Routes.SAVINGS) },
                    modifier = Modifier.weight(1f).testTag("dashboard_savings_card")
                )
                SmallSummaryGlassCard(
                    title = s.prevMonthBalance,
                    value = fmt(m?.previousMonthBalanceMinor ?: 0L),
                    icon = Icons.Filled.History,
                    topColor = RoyalBlueBright,
                    bottomColor = RoyalBlue,
                    useLatinFont = !bnDigits || hideBal,
                    animOffsetMs = 300,
                    onClick = { onNavigate(Routes.REPORTS) },
                    modifier = Modifier.weight(1f).testTag("dashboard_prev_month_card")
                )
                SmallSummaryGlassCard(
                    title = s.currMonthBalance,
                    value = fmt(m?.currentMonthBalanceMinor ?: 0L),
                    icon = Icons.Filled.CalendarToday,
                    topColor = Color(0xFF34D399),
                    bottomColor = Color(0xFF047857),
                    useLatinFont = !bnDigits || hideBal,
                    animOffsetMs = 600,
                    onClick = { onNavigate(Routes.REPORTS) },
                    modifier = Modifier.weight(1f).testTag("dashboard_curr_month_card")
                )
            }
        }

        // 2b. 3-Month Expense Planner Card (Previous | Current | Upcoming with quick Add)
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                cornerRadius = 24.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isBn) "মাসিক খরচের হিসাব (গত • এই • আগামী)" else "Monthly Expenses (Prev • Curr • Next)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isBn) "খাত" else "Categories",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onNavigate(Routes.CATEGORIES) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val monthCards = listOf(
                            Triple(
                                "PREV",
                                if (isBn) "গত মাস" else "Previous",
                                Pair(prevMonthExp, DateUtil.monthStartMs(prevY, prevM) + DateUtil.DAY_MS * 14)
                            ),
                            Triple(
                                "MONTH",
                                if (isBn) "এই মাস" else "Current",
                                Pair(currMonthExp, System.currentTimeMillis())
                            ),
                            Triple(
                                "UPCOMING",
                                if (isBn) "আগামী মাস" else "Upcoming",
                                Pair(nextMonthExp, DateUtil.monthStartMs(nextY, nextM) + DateUtil.DAY_MS)
                            )
                        )
                        monthCards.forEach { (key, label, pair) ->
                            val (amt, addDateMs) = pair
                            val accent = when (key) {
                                "PREV" -> RoyalBlue
                                "UPCOMING" -> Color(0xFF7C3AED)
                                else -> fc.expense
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onOpenExpenseMonth(key) }
                                    .testTag("home_exp_${key.lowercase()}"),
                                shape = RoundedCornerShape(16.dp),
                                color = accent.copy(alpha = if (isDark) 0.22f else 0.10f),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(accent.copy(alpha = 0.18f))
                                                .clickable { onNavigate(Routes.editTx(TxType.EXPENSE, txId = 0L, dateMs = addDateMs)) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Filled.Add, contentDescription = "Add $label expense", tint = accent, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                    Text(
                                        text = fmt(amt),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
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

        // 3. 8 Quick Actions Grid with Staggered Live Floating 3D Icons
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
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
                        QAction3D(s.addIncome, Icons.Filled.ArrowDownward, Color(0xFF34D399), Color(0xFF047857), Routes.ADD_INCOME, "qa_income", 0),
                        QAction3D(s.addExpense, Icons.Filled.ArrowUpward, Color(0xFFFB7185), Color(0xFFBE123C), Routes.ADD_EXPENSE, "qa_expense", 180),
                        QAction3D(s.addRent, Icons.Filled.Home, RoyalBlueBright, RoyalBlue, Routes.RENT, "qa_rent", 360),
                        QAction3D(s.addMarket, Icons.Filled.ShoppingCart, Color(0xFFFB923C), Color(0xFFC2410C), Routes.MARKET, "qa_market", 540),
                        QAction3D(s.addBill, Icons.Filled.ReceiptLong, Color(0xFF818CF8), Color(0xFF3730A3), Routes.BILLS, "qa_bill", 720),
                        QAction3D(s.addLoan, Icons.Filled.Handshake, Color(0xFFC084FC), Color(0xFF6B21A8), Routes.LOANS, "qa_loan", 900),
                        QAction3D(s.addNote, Icons.Filled.EditNote, Color(0xFF2DD4BF), Color(0xFF0F766E), Routes.NOTEBOOK, "qa_note", 1080),
                        QAction3D(s.addPhoto, Icons.Filled.PhotoCamera, Color(0xFF38BDF8), Color(0xFF0369A1), Routes.GALLERY, "qa_photo", 1260)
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
                                        cornerRadius = 15.dp,
                                        liveAnimation = Icon3DAnimation.FLOAT,
                                        animPhaseOffsetMs = qa.phaseMs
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
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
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
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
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
                                    cornerRadius = 11.dp,
                                    liveAnimation = Icon3DAnimation.BREATHE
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
                            modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)),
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
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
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
                            Text("${fmt(spent)} / ${fmt(b.limitMinor)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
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
                            if (hideBal) "${cur.symbol} •••" else Money.format(rem, cur.symbol, cur.decimalDigits, bnDigits),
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
                                        if (hideBal) "••••" else Money.format(cb.netBalanceMinor, cur?.symbol ?: cb.currencyCode, cur?.decimalDigits ?: 2, bnDigits),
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
                            size = 56.dp,
                            iconSize = 28.dp,
                            cornerRadius = 18.dp,
                            iconTint = GoldLight,
                            liveAnimation = Icon3DAnimation.FLOAT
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
                    onLongClick = { longPressedTx = tx },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }

    longPressedTx?.let { tx ->
        TxHoldActionDialog(
            tx = tx,
            isBn = isBn,
            onView = {
                longPressedTx = null
                onNavigate(Routes.txDetail(tx.id))
            },
            onAddNew = {
                longPressedTx = null
                onNavigate(Routes.editTx(tx.type, txId = 0L, dateMs = tx.dateMs))
            },
            onEdit = {
                longPressedTx = null
                onNavigate(Routes.editTx(tx.type, txId = tx.id))
            },
            onDelete = {
                longPressedTx = null
                confirmingDeleteTx = tx
            },
            onDismiss = { longPressedTx = null }
        )
    }

    confirmingDeleteTx?.let { tx ->
        AlertDialog(
            onDismissRequest = { confirmingDeleteTx = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text(if (isBn) "লেনদেন মুছে ফেলবেন?" else "Delete Transaction?") },
            text = {
                Text(
                    if (isBn) "\"${tx.title.ifBlank { tx.categoryNameSnapshot }}\" স্থায়ীভাবে মুছে ফেলা হবে।"
                    else "Permanently delete \"${tx.title.ifBlank { tx.categoryNameSnapshot }}\"?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmingDeleteTx = null
                        onDeleteTx?.invoke(tx.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = fc.expense)
                ) { Text(s.delete, color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDeleteTx = null }) { Text(s.cancel) }
            }
        )
    }
}

private data class QAction3D(
    val label: String,
    val icon: ImageVector,
    val topColor: Color,
    val bottomColor: Color,
    val route: String,
    val tag: String,
    val phaseMs: Int
)

@Composable
private fun GlassIconPill(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    tag: String,
    iconRotation: Float = 0f,
    onClick: () -> Unit
) {
    val isDark = LocalGlassSettings.current.themeMode != AppThemeMode.LIGHT
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(42.dp)
            .clip(CircleShape)
            .background(if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.80f))
            .border(1.1.dp, if (isDark) Color.White.copy(alpha = 0.28f) else Color.White, CircleShape)
            .testTag(tag)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier
                .size(21.dp)
                .graphicsLayer { rotationZ = iconRotation }
        )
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
    animPhase: Int,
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
            size = 34.dp,
            iconSize = 17.dp,
            cornerRadius = 11.dp,
            liveAnimation = Icon3DAnimation.BREATHE,
            animPhaseOffsetMs = animPhase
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
    animOffsetMs: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier, cornerRadius = 20.dp, onClick = onClick) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Icon3DBadge(
                icon = icon,
                topColor = topColor,
                bottomColor = bottomColor,
                contentDescription = title,
                size = 36.dp,
                iconSize = 18.dp,
                cornerRadius = 12.dp,
                liveAnimation = Icon3DAnimation.BREATHE,
                animPhaseOffsetMs = animOffsetMs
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
    GlassCard(modifier = modifier, cornerRadius = 20.dp, onClick = onClick) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon3DBadge(
                    icon = icon,
                    topColor = topColor,
                    bottomColor = bottomColor,
                    contentDescription = title,
                    size = 32.dp,
                    iconSize = 16.dp,
                    cornerRadius = 10.dp,
                    liveAnimation = Icon3DAnimation.BREATHE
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
