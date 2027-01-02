package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.core.DateUtil
import com.example.core.Money
import com.example.data.db.BudgetEntity
import com.example.data.prefs.AppThemeMode
import com.example.ui.components.CategoryIconCatalog
import com.example.ui.components.GlassCard
import com.example.ui.components.Icon3DAnimation
import com.example.ui.components.Icon3DBadge
import com.example.ui.components.LocalGlassSettings
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.*
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
import com.example.ui.vm.ToastType
import kotlinx.coroutines.launch
import java.util.Calendar

private data class BudgetScopeOption(
    val scopeKey: String,
    val displayName: String,
    val icon: ImageVector,
    val colorHex: Long,
    val categoryId: Long? = null
)

@Composable
fun BudgetScreen(
    state: AppUiState,
    vm: AppViewModel,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val isDark = LocalGlassSettings.current.themeMode != AppThemeMode.LIGHT
    val isBn = s.isBn
    val bnDigits = state.settings.useBengaliDigits
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val baseCur = state.baseCurrencyEntity
    val (cy, cm) = remember { DateUtil.currentYearMonth() }
    val monthKey = remember { DateUtil.yearMonthKey(cy, cm) }
    val summary = remember(state.transactions, state.settings.baseCurrency, state.currenciesByCode) {
        vm.monthlySummary(cy, cm)
    }

    val daysRemaining = remember(cy, cm) {
        val cal = Calendar.getInstance()
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val today = cal.get(Calendar.DAY_OF_MONTH)
        (maxDay - today + 1).coerceAtLeast(1)
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    var editingBudget by remember { mutableStateOf<BudgetEntity?>(null) }
    var preselectedScopeKey by remember { mutableStateOf<String?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var statusFilter by remember { mutableStateOf("ALL") } // ALL, WARN, SAFE

    val allScopeOptions = remember(state.expenseCategories, isBn) {
        buildList {
            add(BudgetScopeOption("OVERALL", if (isBn) "মাসিক মোট বাজেট" else "Overall Monthly", Icons.Filled.AccountBalanceWallet, 0xFF0D47A1))
            add(BudgetScopeOption("GROCERY", if (isBn) "বাজার / মুদি বাজেট" else "Market / Grocery", Icons.Filled.ShoppingCart, 0xFFE65100))
            add(BudgetScopeOption("RENT", if (isBn) "বাসা ভাড়া বাজেট" else "House Rent", Icons.Filled.Home, 0xFF1565C0))
            add(BudgetScopeOption("BILLS", if (isBn) "বিলসমূহ বাজেট" else "Utility Bills", Icons.Filled.ReceiptLong, 0xFF3949AB))
            state.expenseCategories.forEach { cat ->
                val label = if (isBn) cat.nameBn.ifBlank { cat.nameEn } else cat.nameEn.ifBlank { cat.nameBn }
                add(
                    BudgetScopeOption(
                        scopeKey = "CAT:${cat.id}",
                        displayName = label,
                        icon = CategoryIconCatalog.iconFor(cat.iconKey),
                        colorHex = cat.colorHex,
                        categoryId = cat.id
                    )
                )
            }
        }
    }

    val monthBudgets = remember(state.budgets, monthKey) {
        state.budgets.filter { it.yearMonth == monthKey }
    }

    val budgetRows = remember(monthBudgets, state.transactions, state.expenseCategories, state.settings.baseCurrency) {
        monthBudgets.map { b ->
            val spent = vm.computeBudgetSpentMinor(b, cy, cm, state, summary)
            val ratio = if (b.limitMinor > 0L) (spent.toDouble() / b.limitMinor.toDouble()).toFloat() else 0f
            val pct = (ratio * 100).toInt()
            val isOver = ratio >= 1f
            val isWarn = pct >= b.warningPercent
            val opt = allScopeOptions.firstOrNull { it.scopeKey == b.scopeKey }
                ?: allScopeOptions.firstOrNull { it.categoryId != null && it.categoryId == b.categoryId }
            BudgetCardData(b, spent, ratio, pct, isOver, isWarn, opt)
        }.sortedByDescending { it.pct }
    }

    val filteredRows = remember(budgetRows, statusFilter) {
        when (statusFilter) {
            "WARN" -> budgetRows.filter { it.isWarn || it.isOver }
            "SAFE" -> budgetRows.filter { !it.isWarn && !it.isOver }
            else -> budgetRows
        }
    }

    val overallRow = budgetRows.firstOrNull { it.budget.scopeKey == "OVERALL" }
    val totalLimitMinor = overallRow?.budget?.limitMinor
        ?: budgetRows.fold(0L) { acc, r -> Money.safeAdd(acc, r.budget.limitMinor) }
    val totalSpentMinor = overallRow?.spentMinor ?: summary.expenseMinor
    val totalRatio = if (totalLimitMinor > 0L) (totalSpentMinor.toDouble() / totalLimitMinor.toDouble()).toFloat() else 0f
    val totalPct = (totalRatio * 100).toInt()
    val warnCount = budgetRows.count { it.isWarn || it.isOver }
    val totalLeftMinor = Money.safeSubtract(totalLimitMinor, totalSpentMinor)
    val dailySafeMinor = if (totalLeftMinor > 0L) totalLeftMinor / daysRemaining else 0L

    val fmt = { m: Long -> Money.format(m, baseCur.symbol, baseCur.decimalDigits, bnDigits) }
    val fmtInt = { v: Int -> if (bnDigits) Money.toBengaliDigits(v.toString()) else v.toString() }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { NoteBookTopBar(title = "${s.budgetTitle} • ${DateUtil.shortMonthName(cm, isBn)} ${fmtInt(cy)}", onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingBudget = null; preselectedScopeKey = null; showDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("budget_add_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = s.add)
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .background(Color.Transparent),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Hero Monthly Budget Summary Card
            if (budgetRows.isNotEmpty()) {
                item {
                    val heroColor = when {
                        totalRatio >= 1f -> Color(0xFFBE123C)
                        totalRatio >= 0.8f -> Color(0xFFD97706)
                        else -> MaterialTheme.colorScheme.primary
                    }
                    val animHeroRatio by animateFloatAsState(
                        targetValue = totalRatio.coerceIn(0f, 1f),
                        animationSpec = tween(700, easing = FastOutSlowInEasing),
                        label = "heroBudgetProg"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                            .background(
                                Brush.linearGradient(
                                    if (isDark) listOf(Color(0xFF0A162E), heroColor.copy(alpha = 0.72f))
                                    else listOf(fc.navyDeep, heroColor)
                                )
                            )
                            .border(
                                1.3.dp,
                                Brush.linearGradient(listOf(Color.White.copy(alpha = 0.55f), GoldLight.copy(alpha = 0.65f), Color.White.copy(alpha = 0.14f))),
                                RoundedCornerShape(26.dp)
                            )
                            .padding(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon3DBadge(
                                        icon = Icons.Filled.TrackChanges,
                                        topColor = GoldLight,
                                        bottomColor = GoldDeep,
                                        size = 42.dp,
                                        iconSize = 21.dp,
                                        cornerRadius = 13.dp,
                                        liveAnimation = if (warnCount > 0) Icon3DAnimation.PULSE else Icon3DAnimation.SHIMMER
                                    )
                                    Column {
                                        Text(
                                            if (isBn) "মাসিক বাজেট পর্যবেক্ষণ" else "Monthly Budget Overview",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                        Text(
                                            if (warnCount > 0) {
                                                if (isBn) "${fmtInt(warnCount)} টি খাতে সতর্কতা চালু!" else "$warnCount category alert(s) active!"
                                            } else {
                                                if (isBn) "সব খাত নিরাপদ সীমায় আছে" else "All categories within safe limit"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (warnCount > 0) Color(0xFFFFD54F) else Color(0xFF86EFAC),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.18f)) {
                                    Text(
                                        "${fmtInt(totalPct)}%",
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.22f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(animHeroRatio)
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            Brush.horizontalGradient(
                                                if (totalRatio >= 1f) listOf(Color(0xFFFB923C), Color(0xFFEF4444))
                                                else if (totalRatio >= 0.8f) listOf(GoldLight, Color(0xFFF97316))
                                                else listOf(Color(0xFF34D399), GoldLight)
                                            )
                                        )
                                )
                            }

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text(if (isBn) "মোট খরচ" else "Spent", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
                                    Text(fmt(totalSpentMinor), fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(if (isBn) "মোট বাজেট" else "Total Limit", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
                                    Text(fmt(totalLimitMinor), fontWeight = FontWeight.Bold, color = GoldLight, fontSize = 14.sp)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(if (isBn) "দৈনিক নিরাপদ" else "Daily Safe", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
                                    Text(fmt(dailySafeMinor), fontWeight = FontWeight.Bold, color = Color(0xFF86EFAC), fontSize = 14.sp)
                                }
                            }
                        }
                    }
                }
            }

            // 2. Notification alert bar + quick category budget shortcuts
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon3DBadge(
                            icon = Icons.Filled.NotificationsActive,
                            topColor = GoldLight,
                            bottomColor = GoldDeep,
                            size = 38.dp,
                            iconSize = 19.dp,
                            cornerRadius = 12.dp,
                            liveAnimation = if (warnCount > 0) Icon3DAnimation.BOUNCE else Icon3DAnimation.NONE
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (isBn) "অটো বাজেট সতর্কতা অ্যালার্ট" else "Auto Category Limit Alerts",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (isBn) "খাতভিত্তিক সীমার কাছাকাছি গেলেই পুশ নোটিফিকেশন পাবেন।"
                                else "Instant push warning when any category nears its limit.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    vm.sendBudgetTestAlert()
                                }
                            },
                            modifier = Modifier.testTag("budget_test_alert_btn")
                        ) {
                            Text(if (isBn) "টেস্ট" else "Test", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 3. Quick Category Setup Carousel (unset major scopes / categories)
            val unsetQuick = allScopeOptions.filter { opt -> monthBudgets.none { it.scopeKey == opt.scopeKey } }.take(6)
            if (unsetQuick.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (isBn) "দ্রুত খাতভিত্তিক বাজেট যোগ করুন" else "Quick Add Category Budget",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(unsetQuick, key = { it.scopeKey }) { opt ->
                                val (topC, botC) = CategoryIconCatalog.gradientPairFor(opt.colorHex)
                                GlassCard(
                                    cornerRadius = 16.dp,
                                    onClick = {
                                        editingBudget = null
                                        preselectedScopeKey = opt.scopeKey
                                        showDialog = true
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon3DBadge(
                                            icon = opt.icon,
                                            topColor = topC,
                                            bottomColor = botC,
                                            size = 30.dp,
                                            iconSize = 15.dp,
                                            cornerRadius = 9.dp,
                                            liveAnimation = Icon3DAnimation.SHIMMER
                                        )
                                        Text(opt.displayName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (budgetRows.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 26.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon3DBadge(
                                icon = Icons.Filled.TrackChanges,
                                topColor = MaterialTheme.colorScheme.primary,
                                bottomColor = fc.navyDeep,
                                size = 62.dp,
                                iconSize = 31.dp,
                                cornerRadius = 18.dp,
                                iconTint = GoldLight,
                                liveAnimation = Icon3DAnimation.FLOAT
                            )
                            Text(
                                if (isBn) "কোনো খাতভিত্তিক বাজেট নেই" else "No category budgets set",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (isBn) "বাজার, বাসা ভাড়া, বিল বা যেকোনো খরচের খাতের জন্য মাসিক সীমা নির্ধারণ করুন।"
                                else "Set monthly limits for market, rent, bills, or any custom expense category.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { editingBudget = null; preselectedScopeKey = "GROCERY"; showDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isBn) "প্রথম বাজেট যোগ করুন" else "Add Category Budget")
                            }
                        }
                    }
                }
            } else {
                // Status Filter Tabs
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "ALL" to (if (isBn) "সব (${fmtInt(budgetRows.size)})" else "All (${budgetRows.size})"),
                            "WARN" to (if (isBn) "সতর্কতা (${fmtInt(warnCount)})" else "Alerts ($warnCount)"),
                            "SAFE" to (if (isBn) "নিরাপদ (${fmtInt(budgetRows.size - warnCount)})" else "Safe (${budgetRows.size - warnCount})")
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = statusFilter == key,
                                onClick = { statusFilter = key },
                                label = { Text(label, fontWeight = FontWeight.SemiBold) },
                                modifier = Modifier.testTag("budget_filter_${key.lowercase()}")
                            )
                        }
                    }
                }

                items(filteredRows, key = { it.budget.id }) { row ->
                    val b = row.budget
                    val barTargetColor = when {
                        row.isOver -> fc.expense
                        row.isWarn -> fc.warning
                        else -> fc.income
                    }
                    val barColor by animateColorAsState(barTargetColor, tween(320), label = "barCol")
                    val animProgress by animateFloatAsState(
                        targetValue = row.ratio.coerceIn(0f, 1f),
                        animationSpec = tween(650, easing = FastOutSlowInEasing),
                        label = "catProg"
                    )
                    val rem = Money.safeSubtract(b.limitMinor, row.spentMinor)
                    val (iconTop, iconBot) = if (row.isOver || row.isWarn) {
                        barColor.copy(alpha = 0.85f) to barColor
                    } else {
                        CategoryIconCatalog.gradientPairFor(row.option?.colorHex ?: 0xFF1565C0)
                    }
                    val badgeIcon = if (row.isOver) Icons.Filled.Error
                    else if (row.isWarn) Icons.Filled.Warning
                    else row.option?.icon ?: Icons.Filled.TrackChanges

                    GlassCard(
                        modifier = Modifier.fillMaxWidth().testTag("budget_card_${b.scopeKey}"),
                        cornerRadius = 22.dp,
                        onClick = { editingBudget = b; preselectedScopeKey = null; showDialog = true }
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon3DBadge(
                                        icon = badgeIcon,
                                        topColor = iconTop,
                                        bottomColor = iconBot,
                                        size = 44.dp,
                                        iconSize = 21.dp,
                                        cornerRadius = 14.dp,
                                        liveAnimation = when {
                                            row.isOver -> Icon3DAnimation.PULSE
                                            row.isWarn -> Icon3DAnimation.BOUNCE
                                            else -> Icon3DAnimation.SHIMMER
                                        }
                                    )
                                    Column {
                                        Text(
                                            b.displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            if (isBn) "সতর্কতা থ্রেশহোল্ড: ${fmtInt(b.warningPercent)}%"
                                            else "Alert threshold: ${b.warningPercent}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Surface(shape = RoundedCornerShape(50), color = barColor.copy(alpha = 0.16f)) {
                                    Text(
                                        "${fmtInt(row.pct)}%",
                                        color = barColor,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                IconButton(onClick = { editingBudget = b; preselectedScopeKey = null; showDialog = true }) {
                                    Icon(Icons.Filled.Edit, contentDescription = s.edit, tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = {
                                    scope.launch {
                                        vm.repo.deleteBudget(b.id)
                                        vm.showToast(if (isBn) "বাজেট মুছে ফেলা হয়েছে" else "Budget deleted", ToastType.DELETED)
                                    }
                                }) {
                                    Icon(Icons.Filled.Delete, contentDescription = s.delete, tint = fc.expense)
                                }
                            }

                            // Gradient Progress Bar with Warning Threshold Tick Marker
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(animProgress)
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(barColor.copy(alpha = 0.72f), barColor)
                                            )
                                        )
                                )
                                val tickFraction = (b.warningPercent / 100f).coerceIn(0.05f, 0.98f)
                                Box(
                                    modifier = Modifier
                                        .offset(x = maxWidth * tickFraction - 1.dp)
                                        .width(2.dp)
                                        .fillMaxHeight()
                                        .background(if (isDark) Color.White.copy(alpha = 0.75f) else DeepNavy.copy(alpha = 0.5f))
                                )
                            }

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    "${if (isBn) "খরচ" else "Spent"}: ${fmt(row.spentMinor)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = barColor,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "${if (isBn) "সীমা" else "Limit"}: ${fmt(b.limitMinor)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    if (rem >= 0L) "${if (isBn) "বাকি" else "Left"}: ${fmt(rem)}"
                                    else "${if (isBn) "বেশি" else "Over"}: ${fmt(-rem)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (rem >= 0L) MaterialTheme.colorScheme.onSurface else fc.expense,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (row.isOver || row.isWarn) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = barColor.copy(alpha = 0.14f),
                                    border = BorderStroke(0.9.dp, barColor.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = barColor, modifier = Modifier.size(16.dp))
                                        Text(
                                            if (row.isOver) {
                                                if (isBn) "সতর্কতা! এই খাতের বাজেট সীমা অতিক্রম করেছে।"
                                                else "Warning! Budget limit exceeded for this category."
                                            } else {
                                                if (isBn) "সাবধান! খরচের পরিমাণ ${fmtInt(b.warningPercent)}% সীমা ছুঁয়েছে।"
                                                else "Approaching limit! Crossed ${b.warningPercent}% alert threshold."
                                            },
                                            color = barColor,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        val e = editingBudget
        var selectedScope by remember(e, preselectedScopeKey) {
            mutableStateOf(
                allScopeOptions.firstOrNull { it.scopeKey == (e?.scopeKey ?: preselectedScopeKey) }
                    ?: allScopeOptions.first()
            )
        }
        var catSearch by remember { mutableStateOf("") }
        var limitText by remember(e) {
            mutableStateOf(e?.let { Money.formatInputString(it.limitMinor, baseCur.decimalDigits) } ?: "")
        }
        var warnPercent by remember(e) {
            mutableIntStateOf((e?.warningPercent ?: 80).coerceIn(50, 100))
        }
        val filteredScopes = remember(allScopeOptions, catSearch) {
            val q = catSearch.trim().lowercase()
            if (q.isEmpty()) allScopeOptions else allScopeOptions.filter { it.displayName.lowercase().contains(q) }
        }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            shape = RoundedCornerShape(26.dp),
            title = {
                Text(
                    if (e == null) (if (isBn) "খাতভিত্তিক বাজেট নির্ধারণ" else "Set Category Budget")
                    else (if (isBn) "বাজেট সম্পাদনা" else "Edit Budget"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = catSearch,
                        onValueChange = { catSearch = it },
                        placeholder = { Text(if (isBn) "খাত খুঁজুন (বাজার, ভাড়া, বিল...)" else "Search category...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(filteredScopes, key = { it.scopeKey }) { sc ->
                            val sel = selectedScope.scopeKey == sc.scopeKey
                            val (tc, bc) = CategoryIconCatalog.gradientPairFor(sc.colorHex)
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { selectedScope = sc },
                                shape = RoundedCornerShape(14.dp),
                                color = if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = BorderStroke(
                                    if (sel) 1.5.dp else 0.8.dp,
                                    if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon3DBadge(
                                        icon = sc.icon,
                                        topColor = tc,
                                        bottomColor = bc,
                                        size = 26.dp,
                                        iconSize = 14.dp,
                                        cornerRadius = 8.dp
                                    )
                                    Text(
                                        sc.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val (stc, sbc) = CategoryIconCatalog.gradientPairFor(selectedScope.colorHex)
                        Icon3DBadge(selectedScope.icon, stc, sbc, size = 34.dp, iconSize = 17.dp, cornerRadius = 10.dp, liveAnimation = Icon3DAnimation.SHIMMER)
                        Text(
                            "${if (isBn) "নির্বাচিত খাত:" else "Selected:"} ${selectedScope.displayName}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    OutlinedTextField(
                        value = limitText,
                        onValueChange = { limitText = it },
                        label = { Text("${if (isBn) "মাসিক সীমা" else "Monthly Limit"} (${baseCur.symbol})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("budget_limit_input")
                    )

                    Text(
                        "${if (isBn) "সতর্কতা নোটিফিকেশন থ্রেশহোল্ড" else "Warning Alert Threshold"}: ${fmtInt(warnPercent)}%",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Slider(
                        value = warnPercent.toFloat(),
                        onValueChange = { warnPercent = it.toInt() },
                        valueRange = 50f..100f,
                        steps = 9,
                        modifier = Modifier.testTag("budget_threshold_slider")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val minor = Money.parseToMinor(limitText, baseCur.decimalDigits) ?: return@Button
                        if (minor <= 0L) return@Button
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                            if (!granted) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        scope.launch {
                            vm.repo.saveBudget(
                                BudgetEntity(
                                    id = e?.id ?: 0L,
                                    yearMonth = monthKey,
                                    scopeKey = selectedScope.scopeKey,
                                    displayName = selectedScope.displayName,
                                    limitMinor = minor,
                                    currencyCode = baseCur.code,
                                    warningPercent = warnPercent,
                                    categoryId = selectedScope.categoryId
                                )
                            )
                            vm.recheckBudgetAlerts(monthKey, selectedScope.scopeKey)
                            vm.showToast(
                                if (e == null) (if (isBn) "বাজেট সংরক্ষিত হয়েছে" else "Budget saved")
                                else (if (isBn) "বাজেট আপডেট হয়েছে" else "Budget updated"),
                                if (e == null) ToastType.SAVED else ToastType.EDITED
                            )
                            showDialog = false
                        }
                    },
                    modifier = Modifier.testTag("budget_save_btn")
                ) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text(s.cancel) } }
        )
    }
}

private data class BudgetCardData(
    val budget: BudgetEntity,
    val spentMinor: Long,
    val ratio: Float,
    val pct: Int,
    val isOver: Boolean,
    val isWarn: Boolean,
    val option: BudgetScopeOption?
)
