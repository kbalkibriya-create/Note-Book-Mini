package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.DateUtil
import com.example.core.Money
import com.example.data.db.BudgetEntity
import com.example.ui.components.GlassCard
import com.example.ui.components.Icon3DAnimation
import com.example.ui.components.Icon3DBadge
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldLight
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueBright
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
import com.example.ui.vm.ToastType
import kotlinx.coroutines.launch

@Composable
fun BudgetScreen(
    state: AppUiState,
    vm: AppViewModel,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val isBn = s.isBn
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val baseCur = state.baseCurrencyEntity
    val (cy, cm) = remember { DateUtil.currentYearMonth() }
    val monthKey = remember { DateUtil.yearMonthKey(cy, cm) }
    val summary = remember(state.transactions, state.settings.baseCurrency) { vm.monthlySummary(cy, cm) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    var editingBudget by remember { mutableStateOf<BudgetEntity?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    val monthBudgets = remember(state.budgets, monthKey) { state.budgets.filter { it.yearMonth == monthKey } }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { NoteBookTopBar(title = "${s.budgetTitle} ($monthKey)", onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingBudget = null; showDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("budget_add_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = s.add, tint = Color.White)
            }
        }
    ) { pad ->
        if (monthBudgets.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(pad).background(Color.Transparent).padding(16.dp)) {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 26.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon3DBadge(
                            icon = Icons.Filled.TrackChanges,
                            topColor = RoyalBlueBright,
                            bottomColor = RoyalBlue,
                            size = 58.dp,
                            iconSize = 30.dp,
                            cornerRadius = 18.dp,
                            iconTint = GoldLight,
                            liveAnimation = Icon3DAnimation.FLOAT
                        )
                        Text(
                            if (isBn) "কোনো বাজেট সেট করা নেই" else "No budget set for this month",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (isBn) "মাসিক মোট, ভাড়া, বাজার বা বিলের জন্য সীমা এবং সতর্কতা নোটিফিকেশন নির্ধারণ করুন।"
                            else "Set monthly limits with custom warning threshold notifications.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = { editingBudget = null; showDialog = true }, shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBn) "বাজেট যোগ করুন" else "Add Budget")
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(pad).background(Color.Transparent),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon3DBadge(
                                icon = Icons.Filled.NotificationsActive,
                                topColor = GoldLight,
                                bottomColor = GoldDeep,
                                size = 38.dp,
                                iconSize = 19.dp,
                                cornerRadius = 12.dp
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (isBn) "অফলাইন বাজেট অ্যালার্ট সক্রিয়" else "Offline Budget Alerts Active",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    if (isBn) "খরচ সীমা ছুঁলেই স্বয়ংক্রিয় নোটিফিকেশন পাবেন।" else "Triggers instant local warning when crossed.",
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
                items(monthBudgets, key = { it.id }) { b ->
                    val spent = when (b.scopeKey) {
                        "OVERALL" -> summary.expenseMinor
                        "RENT" -> summary.rentPaidMinor
                        "BILLS" -> summary.billsPaidMinor
                        "GROCERY" -> summary.marketExpenseMinor
                        else -> summary.expenseByCategory.firstOrNull { it.categoryName.equals(b.displayName, true) }?.amountMinor ?: 0L
                    }
                    val ratio = if (b.limitMinor > 0L) (spent.toDouble() / b.limitMinor.toDouble()).toFloat() else 0f
                    val pct = (ratio * 100).toInt()
                    val isOver = ratio >= 1f
                    val isWarn = pct >= b.warningPercent
                    val barColor = when {
                        isOver -> fc.expense
                        isWarn -> fc.warning
                        else -> fc.income
                    }
                    val rem = Money.safeSubtract(b.limitMinor, spent)
                    val fmt = { m: Long -> Money.format(m, baseCur.symbol, baseCur.decimalDigits, state.settings.useBengaliDigits) }

                    GlassCard(
                        modifier = Modifier.fillMaxWidth().testTag("budget_card_${b.scopeKey}"),
                        cornerRadius = 22.dp,
                        onClick = { editingBudget = b; showDialog = true }
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                                    Icon3DBadge(
                                        icon = if (isOver || isWarn) Icons.Filled.Warning else Icons.Filled.TrackChanges,
                                        topColor = barColor.copy(alpha = 0.85f),
                                        bottomColor = barColor,
                                        size = 38.dp,
                                        iconSize = 19.dp,
                                        cornerRadius = 12.dp,
                                        liveAnimation = if (isOver || isWarn) Icon3DAnimation.PULSE else Icon3DAnimation.NONE
                                    )
                                    Column {
                                        Text(b.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            if (isBn) "সতর্কতা সীমা: ${Money.toBengaliDigits(b.warningPercent.toString())}%"
                                            else "Alert threshold: ${b.warningPercent}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Surface(shape = RoundedCornerShape(50), color = barColor.copy(alpha = 0.16f)) {
                                    Text(
                                        if (state.settings.useBengaliDigits) "${Money.toBengaliDigits(pct.toString())}%" else "$pct%",
                                        color = barColor,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                IconButton(onClick = { editingBudget = b; showDialog = true }) {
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
                            LinearProgressIndicator(
                                progress = { ratio.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(11.dp).clip(RoundedCornerShape(50)),
                                color = barColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${if (isBn) "খরচ" else "Spent"}: ${fmt(spent)}", style = MaterialTheme.typography.bodySmall, color = barColor, fontWeight = FontWeight.SemiBold)
                                Text("${if (isBn) "সীমা" else "Limit"}: ${fmt(b.limitMinor)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${if (isBn) "বাকি" else "Left"}: ${fmt(rem)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            }
                            if (isOver || isWarn) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = barColor.copy(alpha = 0.14f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = barColor, modifier = Modifier.size(16.dp))
                                        Text(
                                            if (isOver) (if (isBn) "বাজেট সীমা অতিক্রম করেছে! খরচ নিয়ন্ত্রণ করুন।" else "Budget exceeded! Review your spending.")
                                            else (if (isBn) "সতর্কতা সীমা অতিক্রম করেছে (${b.warningPercent}%)।" else "Approaching budget limit (${b.warningPercent}%)."),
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
        val scopes = listOf(
            "OVERALL" to (if (isBn) "মাসিক মোট বাজেট" else "Overall Monthly"),
            "RENT" to (if (isBn) "বাসা ভাড়া বাজেট" else "Rent Budget"),
            "GROCERY" to (if (isBn) "বাজার বাজেট" else "Grocery Budget"),
            "BILLS" to (if (isBn) "বিল বাজেট" else "Bills Budget")
        )
        val e = editingBudget
        var selectedScope by remember(e) {
            mutableStateOf(scopes.firstOrNull { it.first == e?.scopeKey } ?: scopes.first())
        }
        var limitText by remember(e) {
            mutableStateOf(e?.let { Money.formatInputString(it.limitMinor, baseCur.decimalDigits) } ?: "")
        }
        var warnPercent by remember(e) {
            mutableIntStateOf((e?.warningPercent ?: 80).coerceIn(50, 100))
        }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (e == null) (if (isBn) "বাজেট সীমা নির্ধারণ" else "Set Budget Limit") else (if (isBn) "বাজেট সম্পাদনা" else "Edit Budget")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    scopes.forEach { sc ->
                        FilterChip(
                            selected = selectedScope.first == sc.first,
                            onClick = { selectedScope = sc },
                            label = { Text(sc.second) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = limitText,
                        onValueChange = { limitText = it },
                        label = { Text("${if (isBn) "সীমা" else "Limit"} (${baseCur.symbol})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("budget_limit_input")
                    )
                    Text(
                        "${if (isBn) "সতর্কতা নোটিফিকেশন থ্রেশহোল্ড" else "Warning Alert Threshold"}: $warnPercent%",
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
                Button(onClick = {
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
                                scopeKey = selectedScope.first,
                                displayName = selectedScope.second,
                                limitMinor = minor,
                                currencyCode = baseCur.code,
                                warningPercent = warnPercent
                            )
                        )
                        vm.recheckBudgetAlerts(monthKey, selectedScope.first)
                        vm.showToast(
                            if (e == null) (if (isBn) "বাজেট সংরক্ষিত হয়েছে" else "Budget saved")
                            else (if (isBn) "বাজেট আপডেট হয়েছে" else "Budget updated"),
                            if (e == null) ToastType.SAVED else ToastType.EDITED
                        )
                        showDialog = false
                    }
                }, modifier = Modifier.testTag("budget_save_btn")) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text(s.cancel) } }
        )
    }
}
