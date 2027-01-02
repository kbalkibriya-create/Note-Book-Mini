package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.BakiProductItem
import com.example.core.DateUtil
import com.example.core.Money
import com.example.data.db.LoanEntity
import com.example.data.db.ReminderEntity
import com.example.data.prefs.AppThemeMode
import com.example.ui.components.*
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.*
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
import com.example.ui.vm.ToastType
import kotlinx.coroutines.launch

/**
 * Upgraded iOS Frosted Glass "বাকি খাতা" (Baki Khata / Due Ledger) tab.
 * Features:
 * - Fixed pinned theme-aware Glass Header
 * - bKash-style animated Tap-to-Show Net Due Balance Pill
 * - Itemized Products with Quantity, Unit & Exact Minor-Unit Price attached to every customer/shop
 * - Expandable product receipt list on each card + quick "+ পণ্য" button
 * - Partial/full payments, overdue indicators, clickable phone dial + copy, offline due reminders
 */
@Composable
fun BakiKhataScreen(
    state: AppUiState,
    vm: AppViewModel,
    onTogglePrivacy: () -> Unit
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val settings = LocalGlassSettings.current
    val isDark = settings.themeMode != AppThemeMode.LIGHT
    val isBn = s.isBn
    val bnDigits = state.settings.useBengaliDigits
    val hideBal = settings.hideBalances
    val baseCur = state.baseCurrencyEntity
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val productsByLoan by vm.bakiProducts.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.loadBakiProducts() }

    var query by remember { mutableStateOf("") }
    var filterTab by remember { mutableStateOf("ALL") } // ALL, GIVEN, BORROWED, SETTLED
    var editingLoan by remember { mutableStateOf<LoanEntity?>(null) }
    var showAddEditDialog by remember { mutableStateOf(false) }
    var settleTarget by remember { mutableStateOf<LoanEntity?>(null) }
    var addProductTarget by remember { mutableStateOf<LoanEntity?>(null) }
    var holdTarget by remember { mutableStateOf<LoanEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<LoanEntity?>(null) }
    var expandedLoanIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var bkashRevealed by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    val fmt = { minor: Long ->
        if (hideBal) "${baseCur.symbol} ••••"
        else Money.format(minor, baseCur.symbol, baseCur.decimalDigits, bnDigits)
    }
    val fmtNum = { n: Int -> if (bnDigits) Money.toBengaliDigits(n.toString()) else n.toString() }

    val totalReceivable = remember(state.loans, baseCur.code) {
        state.loans.filter { it.direction == "GIVEN" && !it.isSettled && it.currencyCode == baseCur.code }
            .fold(0L) { acc, l -> Money.safeAdd(acc, Money.safeSubtract(l.principalMinor, l.settledMinor).coerceAtLeast(0L)) }
    }
    val totalPayable = remember(state.loans, baseCur.code) {
        state.loans.filter { it.direction == "BORROWED" && !it.isSettled && it.currencyCode == baseCur.code }
            .fold(0L) { acc, l -> Money.safeAdd(acc, Money.safeSubtract(l.principalMinor, l.settledMinor).coerceAtLeast(0L)) }
    }
    val netDue = totalReceivable - totalPayable
    val activeCount = remember(state.loans) { state.loans.count { !it.isSettled } }
    val overdueCount = remember(state.loans) {
        val now = System.currentTimeMillis()
        state.loans.count { !it.isSettled && it.dueDateMs != null && it.dueDateMs < now }
    }
    val totalVolume = (totalReceivable + totalPayable).coerceAtLeast(1L)
    val recRatio = (totalReceivable.toDouble() / totalVolume.toDouble()).toFloat().coerceIn(0f, 1f)

    val filtered = remember(state.loans, filterTab, query, productsByLoan) {
        val q = query.trim().lowercase()
        state.loans.filter { loan ->
            val matchTab = when (filterTab) {
                "GIVEN" -> loan.direction == "GIVEN" && !loan.isSettled
                "BORROWED" -> loan.direction == "BORROWED" && !loan.isSettled
                "SETTLED" -> loan.isSettled
                else -> true
            }
            if (!matchTab) return@filter false
            if (q.isEmpty()) true
            else {
                val productMatch = productsByLoan[loan.id].orEmpty().any { it.productName.lowercase().contains(q) }
                loan.personName.lowercase().contains(q) ||
                    loan.phone.lowercase().contains(q) ||
                    loan.notes.lowercase().contains(q) ||
                    productMatch
            }
        }
    }

    val scheduleBakiReminder: (LoanEntity) -> Unit = { loan ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        scope.launch {
            val remMinor = Money.safeSubtract(loan.principalMinor, loan.settledMinor).coerceAtLeast(0L)
            val amtText = Money.format(remMinor, baseCur.symbol, baseCur.decimalDigits, bnDigits)
            val triggerAt = (loan.dueDateMs ?: (System.currentTimeMillis() + DateUtil.DAY_MS))
                .coerceAtLeast(System.currentTimeMillis() + 60_000L)
            vm.repo.saveReminder(
                ReminderEntity(
                    title = if (loan.direction == "GIVEN") {
                        if (isBn) "বাকি আদায়: ${loan.personName}" else "Collect Due: ${loan.personName}"
                    } else {
                        if (isBn) "বাকি পরিশোধ: ${loan.personName}" else "Pay Due: ${loan.personName}"
                    },
                    message = if (isBn) "বাকি পরিমাণ: $amtText" else "Remaining balance: $amtText",
                    type = "LOAN",
                    triggerAtMs = triggerAt,
                    repeatRule = "NONE",
                    isEnabled = true
                )
            )
            vm.showToast(
                if (isBn) "অফলাইন বাকি রিমাইন্ডার সেট হয়েছে" else "Offline due reminder scheduled",
                ToastType.SAVED
            )
        }
    }

    val dialPhone: (String) -> Unit = { phone ->
        runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))) }
    }

    val copyPhone: (String) -> Unit = { phone ->
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Phone", phone))
        vm.showToast(if (isBn) "নম্বর কপি হয়েছে" else "Phone copied", ToastType.SAVED)
    }

    val headerBg by animateColorAsState(
        targetValue = when (settings.themeMode) {
            AppThemeMode.LIGHT -> Color.White.copy(alpha = 0.78f)
            AppThemeMode.DARK -> Color(0xFF0A1730).copy(alpha = 0.82f)
            AppThemeMode.AMOLED -> Color(0xFF05080F).copy(alpha = 0.90f)
        },
        animationSpec = tween(260),
        label = "bakiHeaderBg"
    )
    val headerDivider = if (isDark) Color.White.copy(alpha = 0.12f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)

    Box(modifier = Modifier.fillMaxSize().background(Color.Transparent)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // FIXED Pinned Glass Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBg)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon3DBadge(
                            icon = Icons.Filled.MenuBook,
                            topColor = GoldLight,
                            bottomColor = GoldDeep,
                            contentDescription = "Baki Khata",
                            size = 44.dp,
                            iconSize = 22.dp,
                            cornerRadius = 14.dp,
                            liveAnimation = Icon3DAnimation.SHIMMER
                        )
                        Column {
                            Text(
                                text = if (isBn) "বাকি খাতা" else "Baki Khata",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = if (isBn) "পণ্যভিত্তিক পাওনা ও দেনা হিসাব" else "Itemized Receivables & Payables",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (overdueCount > 0) {
                            Surface(shape = RoundedCornerShape(50), color = fc.expense.copy(alpha = 0.16f)) {
                                Text(
                                    text = "${fmtNum(overdueCount)} ${if (isBn) "মেয়াদোত্তীর্ণ" else "late"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = fc.expense,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "${fmtNum(activeCount)} ${if (isBn) "সক্রিয়" else "active"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 0.8.dp, color = headerDivider)
            }

            // Scrollable Baki Content underneath fixed header
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color.Transparent),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 124.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Luxury Theme-Aware Hero Due Card with bKash-style Tap-to-Show Pill
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                            .background(
                                Brush.linearGradient(
                                    if (settings.themeMode == AppThemeMode.AMOLED) {
                                        listOf(Color(0xFF060E1F), MaterialTheme.colorScheme.primaryContainer, Color(0xFF172C54))
                                    } else {
                                        listOf(fc.navyDeep, MaterialTheme.colorScheme.primary, fc.navy)
                                    }
                                )
                            )
                            .border(
                                1.3.dp,
                                Brush.linearGradient(listOf(Color.White.copy(alpha = 0.62f), GoldLight.copy(alpha = 0.72f), Color.White.copy(alpha = 0.16f))),
                                RoundedCornerShape(26.dp)
                            )
                            .padding(18.dp)
                            .testTag("baki_hero_card")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (isBn) "নিট বাকি ব্যালেন্স" else "NET DUE BALANCE",
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
                                    color = GoldLight,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.14f)) {
                                    Text(
                                        text = "${baseCur.flagEmoji} ${baseCur.code}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            BkashBalancePill(
                                isRevealed = bkashRevealed || !hideBal,
                                amountText = (if (netDue >= 0) "+" else "") + Money.format(netDue, baseCur.symbol, baseCur.decimalDigits, bnDigits),
                                currencySymbol = baseCur.symbol,
                                tapLabel = if (isBn) "নিট বাকি দেখতে ট্যাপ করুন" else "Tap for net due",
                                onToggle = {
                                    if (!hideBal) {
                                        onTogglePrivacy()
                                        bkashRevealed = false
                                    } else {
                                        bkashRevealed = !bkashRevealed
                                    }
                                },
                                pillBackground = Color.White.copy(alpha = 0.95f),
                                textColor = DeepNavy,
                                autoHideMs = if (hideBal) 6000L else 0L,
                                modifier = Modifier.fillMaxWidth()
                            )

                            // Receivable vs Payable Ratio Bar
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFFFF8A80).copy(alpha = 0.72f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(recRatio)
                                        .clip(RoundedCornerShape(50))
                                        .background(Brush.horizontalGradient(listOf(Color(0xFF34D399), Color(0xFF4ADE80))))
                                )
                            }

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(if (isBn) "মোট পাওনা (পাব)" else "Receivable", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
                                    Text(fmt(totalReceivable), fontWeight = FontWeight.ExtraBold, color = Color(0xFF4ADE80), fontSize = 15.sp)
                                }
                                Box(Modifier.width(1.dp).height(34.dp).background(Color.White.copy(alpha = 0.22f)))
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                    Text(if (isBn) "মোট দেনা (দিব)" else "Payable", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
                                    Text(fmt(totalPayable), fontWeight = FontWeight.ExtraBold, color = Color(0xFFFF8A80), fontSize = 15.sp)
                                }
                            }
                        }
                    }
                }

                // Search Box (searches person, shop, phone, note AND product names!)
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text(if (isBn) "নাম, ফোন বা পণ্যের নাম দিয়ে খুঁজুন..." else "Search person, phone or product...") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = s.search) },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = { query = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear")
                                    }
                                }
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("baki_search_input")
                        )
                    }
                }

                // iOS Segmented Filter Bar
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                        Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            val tabs = listOf(
                                "ALL" to if (isBn) "সব" else "All",
                                "GIVEN" to if (isBn) "পাওনা" else "Get",
                                "BORROWED" to if (isBn) "দেনা" else "Give",
                                "SETTLED" to if (isBn) "পরিশোধ" else "Paid"
                            )
                            tabs.forEach { (key, label) ->
                                val sel = filterTab == key
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 42.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { filterTab = key }
                                        .testTag("baki_tab_${key.lowercase()}"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (sel) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    border = if (sel) BorderStroke(1.dp, GoldAccent.copy(alpha = 0.55f)) else null
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                            color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.MenuBook,
                            title = if (isBn) "বাকি খাতা ফাঁকা" else "No due records found",
                            subtitle = if (isBn) "গ্রাহক বা দোকানের বাকি পণ্যের নাম, পরিমাণ ও দামসহ এখানে সংরক্ষণ করুন।" else "Track customers, itemized products with prices, partial payments, and due alerts.",
                            actionLabel = if (isBn) "নতুন বাকি যোগ করুন" else "Add Due Entry",
                            onAction = { editingLoan = null; showAddEditDialog = true }
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { loan ->
                        val isGive = loan.direction == "GIVEN"
                        val accent = if (loan.isSettled) Color(0xFF0F766E) else if (isGive) fc.income else fc.expense
                        val cur = state.currenciesByCode[loan.currencyCode] ?: baseCur
                        val rem = Money.safeSubtract(loan.principalMinor, loan.settledMinor).coerceAtLeast(0L)
                        val ratio = if (loan.principalMinor > 0L) (loan.settledMinor.toDouble() / loan.principalMinor.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
                        val itemFmt = { m: Long -> if (hideBal) "${cur.symbol} •••" else Money.format(m, cur.symbol, cur.decimalDigits, bnDigits) }
                        val initials = loan.personName.trim().take(2).uppercase().ifBlank { "BK" }
                        val overdue = !loan.isSettled && loan.dueDateMs != null && loan.dueDateMs < System.currentTimeMillis()
                        val productList = productsByLoan[loan.id].orEmpty()
                        val isExpanded = expandedLoanIds.contains(loan.id)

                        GlassCard(
                            modifier = Modifier.fillMaxWidth().testTag("baki_card_${loan.id}"),
                            cornerRadius = 24.dp,
                            onClick = {
                                expandedLoanIds = if (isExpanded) expandedLoanIds - loan.id else expandedLoanIds + loan.id
                            },
                            onLongClick = { holdTarget = loan }
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    // 3D Initials Avatar
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.78f), accent)))
                                            .border(1.2.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(initials, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                loan.personName,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (overdue) {
                                                Surface(shape = RoundedCornerShape(6.dp), color = fc.expense.copy(alpha = 0.16f)) {
                                                    Text(if (isBn) "মেয়াদোত্তীর্ণ" else "Overdue", style = MaterialTheme.typography.labelSmall, color = fc.expense, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                                                }
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                if (isGive) (if (isBn) "পাওনা" else "Receivable") else (if (isBn) "দেনা" else "Payable"),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = accent,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (productList.isNotEmpty()) {
                                                Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)) {
                                                    Text(
                                                        if (isBn) "${fmtNum(productList.size)} টি পণ্য" else "${productList.size} items",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            if (loan.phone.isNotBlank()) {
                                                Text(
                                                    loan.phone,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.clickable { dialPhone(loan.phone) }
                                                )
                                            }
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            if (loan.isSettled) (if (isBn) "পরিশোধিত" else "Settled") else itemFmt(rem),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = accent
                                        )
                                        Text(
                                            "${if (isBn) "মোট" else "of"} ${itemFmt(loan.principalMinor)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                // Animated Repayment Progress Bar
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(ratio)
                                            .clip(RoundedCornerShape(50))
                                            .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.7f), accent)))
                                    )
                                }

                                // Expandable Itemized Products Receipt Panel
                                AnimatedVisibility(visible = isExpanded) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (isDark) Color.White.copy(alpha = 0.06f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Icon(Icons.Filled.ShoppingBag, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                                    Text(
                                                        if (isBn) "নেওয়া পণ্যের তালিকা (${fmtNum(productList.size)})" else "Products Taken (${productList.size})",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                TextButton(
                                                    onClick = { addProductTarget = loan },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                    modifier = Modifier.testTag("baki_add_product_btn_${loan.id}")
                                                ) {
                                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(3.dp))
                                                    Text(if (isBn) "পণ্য যোগ" else "Add Item", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                            if (productList.isEmpty()) {
                                                Text(
                                                    if (isBn) "এখনও কোনো পণ্যের নাম যোগ করা হয়নি। \"+ পণ্য যোগ\" এ ট্যাপ করুন।" else "No itemized products yet. Tap \"Add Item\" above.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            } else {
                                                productList.forEach { prod ->
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Column(Modifier.weight(1f)) {
                                                            Text(prod.productName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                                            Text(
                                                                "${prod.quantityDecimal} ${prod.unit} × ${itemFmt(prod.unitPriceMinor)}",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            Text(
                                                                itemFmt(prod.totalMinor),
                                                                style = MaterialTheme.typography.labelLarge,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = accent
                                                            )
                                                            IconButton(onClick = { vm.deleteProductFromLoan(loan, prod.id) }) {
                                                                Icon(Icons.Filled.DeleteOutline, contentDescription = s.delete, tint = fc.expense, modifier = Modifier.size(17.dp))
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            if (loan.notes.isNotBlank()) {
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                                                Text(
                                                    "${if (isBn) "মন্তব্য:" else "Note:"} ${loan.notes}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }

                                // Action Bar Row
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = loan.dueDateMs?.let {
                                            "${if (isBn) "তারিখ" else "Due"}: ${DateUtil.formatDate(it, "dd MMM yyyy", bnDigits)}"
                                        } ?: DateUtil.formatDate(loan.startDateMs, "dd MMM yyyy", bnDigits),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (overdue) fc.expense else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(
                                            onClick = { addProductTarget = loan },
                                            contentPadding = PaddingValues(horizontal = 8.dp)
                                        ) {
                                            Text(if (isBn) "+ পণ্য" else "+ Item", fontWeight = FontWeight.Bold)
                                        }
                                        if (!loan.isSettled) {
                                            IconButton(onClick = { scheduleBakiReminder(loan) }) {
                                                Icon(Icons.Filled.NotificationsActive, contentDescription = "Remind", tint = if (isDark) GoldLight else GoldDeep, modifier = Modifier.size(18.dp))
                                            }
                                            TextButton(
                                                onClick = { settleTarget = loan },
                                                contentPadding = PaddingValues(horizontal = 8.dp)
                                            ) {
                                                Text(if (isGive) (if (isBn) "জমা" else "Collect") else (if (isBn) "শোধ" else "Pay"), fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        Icon(
                                            if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                            contentDescription = "Expand",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pinned Floating Action Button above Dock
        FloatingActionButton(
            onClick = { editingLoan = null; showAddEditDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = GoldLight,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(end = 16.dp, bottom = 96.dp)
                .testTag("baki_add_fab")
        ) {
            Icon(Icons.Filled.PersonAdd, contentDescription = if (isBn) "বাকি যোগ করুন" else "Add Due Entry")
        }
    }

    // Quick Add Product Dialog on Existing Customer
    addProductTarget?.let { loan ->
        var prodName by remember { mutableStateOf("") }
        var qtyText by remember { mutableStateOf("1") }
        var unit by remember { mutableStateOf("pcs") }
        var priceText by remember { mutableStateOf("") }
        val units = listOf("pcs", "kg", "g", "L", "pack", "dozen")
        val unitPriceMinor = Money.parseToMinor(priceText, baseCur.decimalDigits) ?: 0L
        val computedTotal = Money.multiplyQuantity(unitPriceMinor, qtyText, baseCur.decimalDigits)

        AlertDialog(
            onDismissRequest = { addProductTarget = null },
            shape = RoundedCornerShape(26.dp),
            title = {
                Text(
                    if (isBn) "পণ্য যোগ করুন • ${loan.personName}" else "Add Product • ${loan.personName}",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = prodName,
                        onValueChange = { prodName = it },
                        label = { Text(if (isBn) "পণ্যের নাম (যেমন: চাল, তেল, ডাল)" else "Product Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("baki_product_name_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = qtyText,
                            onValueChange = { qtyText = it },
                            label = { Text(if (isBn) "পরিমাণ" else "Qty") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = priceText,
                            onValueChange = { priceText = it },
                            label = { Text("${if (isBn) "দর" else "Price"} (${baseCur.symbol})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1.3f).testTag("baki_product_price_input")
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(units) { u ->
                            FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u) })
                        }
                    }
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (isBn) "মোট মূল্য" else "Line Total", fontWeight = FontWeight.SemiBold)
                            Text(
                                Money.format(computedTotal, baseCur.symbol, baseCur.decimalDigits, bnDigits),
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (prodName.isBlank() || computedTotal <= 0L) return@Button
                        val item = BakiProductItem(
                            id = System.currentTimeMillis(),
                            productName = prodName.trim(),
                            quantityDecimal = qtyText.trim().ifBlank { "1" },
                            unit = unit,
                            unitPriceMinor = unitPriceMinor,
                            totalMinor = computedTotal
                        )
                        vm.addProductToExistingLoan(loan, item)
                        expandedLoanIds = expandedLoanIds + loan.id
                        addProductTarget = null
                    },
                    modifier = Modifier.testTag("baki_product_save_btn")
                ) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { addProductTarget = null }) { Text(s.cancel) } }
        )
    }

    // Hold/Long-Press Action Menu
    holdTarget?.let { loan ->
        AlertDialog(
            onDismissRequest = { holdTarget = null },
            shape = RoundedCornerShape(26.dp),
            title = { Text(loan.personName, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BakiMenuRow(Icons.Filled.ShoppingBag, if (isBn) "নতুন পণ্য যোগ করুন" else "Add Product with Price", MaterialTheme.colorScheme.primary) {
                        holdTarget = null; addProductTarget = loan
                    }
                    if (!loan.isSettled) {
                        BakiMenuRow(Icons.Filled.Payments, if (loan.direction == "GIVEN") (if (isBn) "টাকা জমা নিন" else "Record Payment") else (if (isBn) "পরিশোধ করুন" else "Repay"), fc.income) {
                            holdTarget = null; settleTarget = loan
                        }
                        BakiMenuRow(Icons.Filled.NotificationsActive, if (isBn) "অফলাইন রিমাইন্ডার সেট করুন" else "Schedule Offline Reminder", GoldDeep) {
                            holdTarget = null; scheduleBakiReminder(loan)
                        }
                    }
                    if (loan.phone.isNotBlank()) {
                        BakiMenuRow(Icons.Filled.Call, if (isBn) "কল করুন (${loan.phone})" else "Call ${loan.phone}", MaterialTheme.colorScheme.primary) {
                            holdTarget = null; dialPhone(loan.phone)
                        }
                        BakiMenuRow(Icons.Filled.ContentCopy, if (isBn) "নম্বর কপি করুন" else "Copy Phone", MaterialTheme.colorScheme.primary) {
                            holdTarget = null; copyPhone(loan.phone)
                        }
                    }
                    BakiMenuRow(Icons.Filled.Edit, if (isBn) "সম্পাদনা (Edit)" else "Edit Entry", Color(0xFF0288D1)) {
                        holdTarget = null; editingLoan = loan; showAddEditDialog = true
                    }
                    BakiMenuRow(Icons.Filled.Delete, if (isBn) "মুছে ফেলুন (Delete)" else "Delete Entry", fc.expense) {
                        holdTarget = null; deleteTarget = loan
                    }
                }
            },
            confirmButton = { TextButton(onClick = { holdTarget = null }) { Text(s.cancel) } }
        )
    }

    // Add / Edit Baki Dialog WITH Itemized Products Builder
    if (showAddEditDialog) {
        val e = editingLoan
        var person by remember(e) { mutableStateOf(e?.personName ?: "") }
        var phone by remember(e) { mutableStateOf(e?.phone ?: "") }
        var direction by remember(e) { mutableStateOf(e?.direction ?: "GIVEN") }
        var amountText by remember(e) { mutableStateOf(e?.let { Money.formatInputString(it.principalMinor, baseCur.decimalDigits) } ?: "") }
        var notes by remember(e) { mutableStateOf(e?.notes ?: "") }
        var dueDateMs by remember(e) { mutableStateOf(e?.dueDateMs ?: (System.currentTimeMillis() + 7 * DateUtil.DAY_MS)) }
        var showDuePicker by remember { mutableStateOf(false) }
        var setReminder by remember(e) { mutableStateOf(e == null) }
        var recordCash by remember { mutableStateOf(e == null) }

        // Inline product list builder for new Baki entries
        var draftProducts by remember(e) {
            mutableStateOf(if (e != null) productsByLoan[e.id].orEmpty() else emptyList())
        }
        var dName by remember { mutableStateOf("") }
        var dQty by remember { mutableStateOf("1") }
        var dUnit by remember { mutableStateOf("pcs") }
        var dPrice by remember { mutableStateOf("") }
        val draftTotal = draftProducts.fold(0L) { acc, it -> Money.safeAdd(acc, it.totalMinor) }

        AlertDialog(
            onDismissRequest = { showAddEditDialog = false },
            shape = RoundedCornerShape(26.dp),
            title = { Text(if (e == null) (if (isBn) "নতুন বাকি যোগ করুন" else "New Baki Entry") else (if (isBn) "বাকি সম্পাদনা" else "Edit Baki Entry"), fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = direction == "GIVEN",
                            onClick = { direction = "GIVEN" },
                            label = { Text(if (isBn) "পাওনা (পাব)" else "Receivable") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = direction == "BORROWED",
                            onClick = { direction = "BORROWED" },
                            label = { Text(if (isBn) "দেনা (দিব)" else "Payable") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(value = person, onValueChange = { person = it }, label = { Text(if (isBn) "ব্যক্তি / দোকানের নাম" else "Person / Shop Name") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("baki_person_input"))
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(if (isBn) "মোবাইল নম্বর (ঐচ্ছিক)" else "Phone (optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())

                    // Itemized Product Entry Section
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                if (isBn) "পণ্যের তালিকা (ঐচ্ছিক — মোট স্বয়ংক্রিয়ভাবে বসবে)" else "Add Products (optional — auto-totals)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            OutlinedTextField(value = dName, onValueChange = { dName = it }, placeholder = { Text(if (isBn) "পণ্যের নাম" else "Product name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(value = dQty, onValueChange = { dQty = it }, label = { Text(if (isBn) "পরিমাণ" else "Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(0.9f))
                                OutlinedTextField(value = dPrice, onValueChange = { dPrice = it }, label = { Text(if (isBn) "দর" else "Price") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1.1f))
                                FilledIconButton(
                                    onClick = {
                                        val pMinor = Money.parseToMinor(dPrice, baseCur.decimalDigits) ?: return@FilledIconButton
                                        val lineTotal = Money.multiplyQuantity(pMinor, dQty, baseCur.decimalDigits)
                                        if (dName.isBlank() || lineTotal <= 0L) return@FilledIconButton
                                        val added = BakiProductItem(
                                            id = System.currentTimeMillis() + draftProducts.size,
                                            productName = dName.trim(),
                                            quantityDecimal = dQty.trim().ifBlank { "1" },
                                            unit = dUnit,
                                            unitPriceMinor = pMinor,
                                            totalMinor = lineTotal
                                        )
                                        val next = draftProducts + added
                                        draftProducts = next
                                        val newSum = next.fold(0L) { acc, i -> Money.safeAdd(acc, i.totalMinor) }
                                        amountText = Money.formatInputString(newSum, baseCur.decimalDigits)
                                        dName = ""; dQty = "1"; dPrice = ""
                                    }
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = "Add product")
                                }
                            }
                            if (draftProducts.isNotEmpty()) {
                                draftProducts.forEach { prod ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("${prod.productName} (${prod.quantityDecimal} ${prod.unit})", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                                        Text(Money.format(prod.totalMinor, baseCur.symbol, baseCur.decimalDigits, bnDigits), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        IconButton(onClick = {
                                            val next = draftProducts.filterNot { it.id == prod.id }
                                            draftProducts = next
                                            val newSum = next.fold(0L) { acc, i -> Money.safeAdd(acc, i.totalMinor) }
                                            amountText = if (newSum > 0L) Money.formatInputString(newSum, baseCur.decimalDigits) else ""
                                        }) {
                                            Icon(Icons.Filled.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp), tint = fc.expense)
                                        }
                                    }
                                }
                                Text(
                                    "${if (isBn) "পণ্যের মোট:" else "Items Total:"} ${Money.format(draftTotal, baseCur.symbol, baseCur.decimalDigits, bnDigits)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    OutlinedTextField(value = amountText, onValueChange = { amountText = it }, label = { Text("${s.amount} (${baseCur.symbol})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth().testTag("baki_amount_input"))
                    OutlinedButton(onClick = { showDuePicker = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Filled.Event, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("${if (isBn) "পরিশোধের তারিখ" else "Due Date"}: ${DateUtil.formatDate(dueDateMs, "dd MMM yyyy", bnDigits)}")
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(if (isBn) "মন্তব্য / বিবরণ" else "Note") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (e == null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = recordCash, onCheckedChange = { recordCash = it })
                            Text(if (isBn) "ব্যালেন্সে হিসাব রাখুন" else "Adjust liquid cash balance", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = setReminder, onCheckedChange = { setReminder = it })
                            Text(if (isBn) "নির্ধারিত তারিখে অফলাইন পুশ নোটিফিকেশন" else "Send offline push reminder on due date", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val minor = Money.parseToMinor(amountText, baseCur.decimalDigits) ?: draftTotal
                        if (person.isBlank() || minor <= 0L) return@Button
                        scope.launch {
                            if (e == null) {
                                val entity = LoanEntity(
                                    direction = direction,
                                    personName = person.trim(),
                                    phone = phone.trim(),
                                    principalMinor = minor,
                                    currencyCode = baseCur.code,
                                    startDateMs = System.currentTimeMillis(),
                                    dueDateMs = dueDateMs,
                                    notes = notes.trim()
                                )
                                val newId = vm.repo.addLoan(entity, baseCur.code, recordCashMovement = recordCash)
                                if (draftProducts.isNotEmpty()) {
                                    vm.saveProductsForLoan(newId, draftProducts)
                                    expandedLoanIds = expandedLoanIds + newId
                                }
                                if (setReminder) scheduleBakiReminder(entity.copy(id = newId))
                                vm.showToast(if (isBn) "বাকি খাতায় সংরক্ষিত হয়েছে" else "Baki entry added", ToastType.SAVED)
                            } else {
                                val updated = e.copy(
                                    direction = direction,
                                    personName = person.trim(),
                                    phone = phone.trim(),
                                    principalMinor = minor,
                                    dueDateMs = dueDateMs,
                                    notes = notes.trim(),
                                    isSettled = e.settledMinor >= minor
                                )
                                vm.repo.updateLoan(updated)
                                vm.saveProductsForLoan(e.id, draftProducts)
                                vm.showToast(if (isBn) "বাকি আপডেট হয়েছে" else "Baki entry updated", ToastType.EDITED)
                            }
                            showAddEditDialog = false
                        }
                    },
                    modifier = Modifier.testTag("baki_save_btn")
                ) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showAddEditDialog = false }) { Text(s.cancel) } }
        )

        if (showDuePicker) {
            DatePickerDialogSimple(
                initialMs = dueDateMs,
                onSelected = { dueDateMs = it },
                onDismiss = { showDuePicker = false }
            )
        }
    }

    // Partial / Full Payment Dialog
    settleTarget?.let { target ->
        val rem = Money.safeSubtract(target.principalMinor, target.settledMinor).coerceAtLeast(0L)
        var payText by remember(target) { mutableStateOf(Money.formatInputString(rem, baseCur.decimalDigits)) }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { settleTarget = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text(if (target.direction == "GIVEN") (if (isBn) "টাকা জমা নিন" else "Collect Payment") else (if (isBn) "বাকি পরিশোধ" else "Pay Due")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${target.personName} • ${if (isBn) "বাকি" else "Remaining"}: ${fmt(rem)}", fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(value = payText, onValueChange = { payText = it }, label = { Text("${s.amount} (${baseCur.symbol})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(if (isBn) "মন্তব্য" else "Note") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = Money.parseToMinor(payText, baseCur.decimalDigits) ?: return@Button
                    if (amt <= 0L) return@Button
                    scope.launch {
                        vm.repo.recordLoanPayment(target.id, amt, System.currentTimeMillis(), note.trim(), baseCur.code)
                        vm.showToast(if (isBn) "পরিশোধ সংরক্ষিত হয়েছে" else "Payment recorded", ToastType.SAVED)
                        settleTarget = null
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { settleTarget = null }) { Text(s.cancel) } }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = if (isBn) "বাকি হিসাব মুছবেন?" else "Delete Due Record?",
            message = if (isBn) "\"${target.personName}\" এর বাকি হিসাব ও পণ্যের তালিকা মুছে ফেলবেন?" else "Delete due record and products for \"${target.personName}\"?",
            onConfirm = {
                scope.launch {
                    vm.repo.deleteLoan(target)
                    vm.loadBakiProducts()
                    vm.showToast(if (isBn) "বাকি মুছে ফেলা হয়েছে" else "Baki deleted", ToastType.DELETED)
                    deleteTarget = null
                }
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun BakiMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = tint.copy(alpha = 0.10f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            Text(label, fontWeight = FontWeight.SemiBold, color = tint)
        }
    }
}
