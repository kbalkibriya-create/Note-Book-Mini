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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
 * Dedicated iOS-style frosted glass "বাকি খাতা" (Baki Khata / Due Ledger) tab.
 * Persists all customer/shop/person receivables and payables in Room (`loans` & `loan_payments`),
 * supports partial/full payments, clickable phone dial + copy, due-date offline push reminders,
 * tap-to-hide hero balance, and long-press (hold) action menus.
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

    var query by remember { mutableStateOf("") }
    var filterTab by remember { mutableStateOf("ALL") } // ALL, GIVEN, BORROWED, SETTLED
    var editingLoan by remember { mutableStateOf<LoanEntity?>(null) }
    var showAddEditDialog by remember { mutableStateOf(false) }
    var settleTarget by remember { mutableStateOf<LoanEntity?>(null) }
    var holdTarget by remember { mutableStateOf<LoanEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<LoanEntity?>(null) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    val fmt = { minor: Long ->
        if (hideBal) "${baseCur.symbol} ••••"
        else Money.format(minor, baseCur.symbol, baseCur.decimalDigits, bnDigits)
    }

    val totalReceivable = remember(state.loans, baseCur.code) {
        state.loans.filter { it.direction == "GIVEN" && !it.isSettled && it.currencyCode == baseCur.code }
            .fold(0L) { acc, l -> Money.safeAdd(acc, Money.safeSubtract(l.principalMinor, l.settledMinor).coerceAtLeast(0L)) }
    }
    val totalPayable = remember(state.loans, baseCur.code) {
        state.loans.filter { it.direction == "BORROWED" && !it.isSettled && it.currencyCode == baseCur.code }
            .fold(0L) { acc, l -> Money.safeAdd(acc, Money.safeSubtract(l.principalMinor, l.settledMinor).coerceAtLeast(0L)) }
    }
    val netDue = totalReceivable - totalPayable

    val filtered = remember(state.loans, filterTab, query) {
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
            else loan.personName.lowercase().contains(q) ||
                loan.phone.lowercase().contains(q) ||
                loan.notes.lowercase().contains(q)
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
        runCatching {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
            context.startActivity(intent)
        }
    }

    val copyPhone: (String) -> Unit = { phone ->
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Phone", phone))
        vm.showToast(if (isBn) "নম্বর কপি হয়েছে" else "Phone copied", ToastType.SAVED)
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingLoan = null; showAddEditDialog = true },
                containerColor = RoyalBlue,
                contentColor = GoldLight,
                modifier = Modifier
                    .padding(bottom = 86.dp)
                    .testTag("baki_add_fab")
            ) {
                Icon(Icons.Filled.PersonAdd, contentDescription = if (isBn) "বাকি যোগ করুন" else "Add Due Entry")
            }
        }
    ) { _ ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Transparent),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 4.dp),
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
                            liveAnimation = Icon3DAnimation.FLOAT
                        )
                        Column {
                            Text(
                                text = if (isBn) "বাকি খাতা" else "Baki Khata",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = if (isBn) "গ্রাহক ও ব্যক্তির পাওনা-দেনা হিসাব" else "Receivables & Payables Ledger",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "${if (bnDigits) Money.toBengaliDigits(state.loans.count { !it.isSettled }.toString()) else state.loans.count { !it.isSettled }} ${if (isBn) "জন বাকি" else "active"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // iOS Translucent Hero Summary Card (Tap to show/hide amounts)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            Brush.linearGradient(
                                if (settings.themeMode == AppThemeMode.AMOLED) {
                                    listOf(Color(0xFF0A1428), Color(0xFF142A5E), Color(0xFF1F3C80))
                                } else {
                                    listOf(fc.navyDeep.copy(alpha = 0.94f), RoyalBlue.copy(alpha = 0.90f), Color(0xFF1E67D6).copy(alpha = 0.88f))
                                }
                            )
                        )
                        .border(
                            1.3.dp,
                            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.6f), GoldLight.copy(alpha = 0.68f), Color.White.copy(alpha = 0.15f))),
                            RoundedCornerShape(26.dp)
                        )
                        .clickable { onTogglePrivacy() }
                        .padding(18.dp)
                        .testTag("baki_hero_card")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (isBn) "নিট বাকি ব্যালেন্স" else "Net Due Balance",
                                style = MaterialTheme.typography.labelLarge,
                                color = GoldLight,
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(
                                if (hideBal) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (isBn) "লুকান/দেখান" else "Hide/Show",
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = (if (netDue >= 0) "+" else "") + fmt(netDue),
                            fontFamily = if (bnDigits && !hideBal) HindSiliguriFamily else DisplayNumberFamily,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        HorizontalDivider(color = Color.White.copy(alpha = 0.18f))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(if (isBn) "মোট পাওনা (পাব)" else "Receivable", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
                                Text(fmt(totalReceivable), fontWeight = FontWeight.Bold, color = Color(0xFF4ADE80), fontSize = 15.sp)
                            }
                            Box(Modifier.width(1.dp).height(34.dp).background(Color.White.copy(alpha = 0.22f)))
                            Column(Modifier.weight(1f)) {
                                Text(if (isBn) "মোট দেনা (দিব)" else "Payable", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
                                Text(fmt(totalPayable), fontWeight = FontWeight.Bold, color = Color(0xFFFF8A80), fontSize = 15.sp)
                            }
                        }
                    }
                }
            }

            // Search Box
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(if (isBn) "নাম বা মোবাইল নম্বর দিয়ে খুঁজুন..." else "Search person, shop or phone...") },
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
                                    .heightIn(min = 40.dp)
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
                                        color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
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
                        subtitle = if (isBn) "দোকান বা ব্যক্তির পাওনা ও দেনা হিসাব, আংশিক পরিশোধ ও রিমাইন্ডার এখানে রাখুন।" else "Track customer receivables, supplier payables, partial payments, and due alerts.",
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

                    GlassCard(
                        modifier = Modifier.fillMaxWidth().testTag("baki_card_${loan.id}"),
                        cornerRadius = 22.dp,
                        onClick = { if (!loan.isSettled) settleTarget = loan else holdTarget = loan },
                        onLongClick = { holdTarget = loan }
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                // 3D Initials Avatar
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.78f), accent))),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(initials, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(loan.personName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                        if (overdue) {
                                            Surface(shape = RoundedCornerShape(6.dp), color = fc.expense.copy(alpha = 0.16f)) {
                                                Text(if (isBn) "মেয়াদোত্তীর্ণ" else "Overdue", style = MaterialTheme.typography.labelSmall, color = fc.expense, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                                            }
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            if (isGive) (if (isBn) "পাওনা" else "Receivable") else (if (isBn) "দেনা" else "Payable"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent,
                                            fontWeight = FontWeight.Bold
                                        )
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

                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)),
                                color = accent,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            )

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = loan.dueDateMs?.let {
                                        "${if (isBn) "তারিখ" else "Due"}: ${DateUtil.formatDate(it, "dd MMM yyyy", bnDigits)}"
                                    } ?: DateUtil.formatDate(loan.startDateMs, "dd MMM yyyy", bnDigits),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (overdue) fc.expense else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (!loan.isSettled) {
                                        IconButton(onClick = { scheduleBakiReminder(loan) }) {
                                            Icon(Icons.Filled.NotificationsActive, contentDescription = "Remind", tint = if (isDark) GoldLight else GoldDeep, modifier = Modifier.size(19.dp))
                                        }
                                        TextButton(onClick = { settleTarget = loan }) {
                                            Text(if (isGive) (if (isBn) "জমা নিন" else "Collect") else (if (isBn) "পরিশোধ" else "Pay"), fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    if (loan.phone.isNotBlank()) {
                                        IconButton(onClick = { dialPhone(loan.phone) }) {
                                            Icon(Icons.Filled.Call, contentDescription = "Call", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Hold/Long-Press iOS Action Menu
    holdTarget?.let { loan ->
        AlertDialog(
            onDismissRequest = { holdTarget = null },
            shape = RoundedCornerShape(26.dp),
            title = { Text(loan.personName, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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

    // Add / Edit Baki Dialog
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

        AlertDialog(
            onDismissRequest = { showAddEditDialog = false },
            shape = RoundedCornerShape(26.dp),
            title = { Text(if (e == null) (if (isBn) "নতুন বাকি যোগ করুন" else "New Baki Entry") else (if (isBn) "বাকি সম্পাদনা" else "Edit Baki Entry"), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        val minor = Money.parseToMinor(amountText, baseCur.decimalDigits) ?: return@Button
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
                                vm.repo.addLoan(entity, baseCur.code, recordCashMovement = recordCash)
                                if (setReminder) scheduleBakiReminder(entity)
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
            message = if (isBn) "\"${target.personName}\" এর বাকি হিসাব মুছে ফেলবেন?" else "Delete due record for \"${target.personName}\"?",
            onConfirm = {
                scope.launch {
                    vm.repo.deleteLoan(target)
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
