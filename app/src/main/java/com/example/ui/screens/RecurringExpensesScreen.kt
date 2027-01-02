package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.DateUtil
import com.example.core.Money
import com.example.core.RecurringExpenseRule
import com.example.core.RecurringType
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.GlassCard
import com.example.ui.components.Icon3DBadge
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldLight
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueBright
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel

@Composable
fun RecurringExpensesScreen(
    state: AppUiState,
    vm: AppViewModel,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val isBn = s.isBn
    val bnDigits = state.settings.useBengaliDigits
    val baseCur = state.baseCurrencyEntity

    val rules by vm.recurringRules.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.loadRecurringRules() }

    val (cy, cm) = remember { DateUtil.currentYearMonth() }
    val currentMonthKey = remember { DateUtil.yearMonthKey(cy, cm) }
    val activeRules = remember(rules) { rules.filter { it.enabled } }
    val monthlyEstimateMinor = remember(activeRules, state.settings.baseCurrency) {
        activeRules.fold(0L) { acc, r ->
            if (r.currencyCode == state.settings.baseCurrency) Money.safeAdd(acc, r.amountMinor) else acc
        }
    }
    val pendingThisMonth = remember(activeRules, currentMonthKey) {
        activeRules.count { it.lastGeneratedMonth != currentMonthKey }
    }

    var showEditor by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<RecurringExpenseRule?>(null) }
    var presetType by remember { mutableStateOf(RecurringType.RENT) }
    var presetTitle by remember { mutableStateOf("") }
    var presetBillType by remember { mutableStateOf("Electricity") }
    var deleteTarget by remember { mutableStateOf<RecurringExpenseRule?>(null) }

    val fmt = { m: Long -> Money.format(m, baseCur.symbol, baseCur.decimalDigits, bnDigits) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            NoteBookTopBar(
                title = if (isBn) "পুনরাবৃত্ত মাসিক খরচ" else "Recurring Monthly Expenses",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = { vm.loadAndRunRecurringExpenses(currentMonthKey) },
                        modifier = Modifier.testTag("recurring_run_all_btn")
                    ) {
                        Icon(Icons.Filled.Autorenew, contentDescription = "Generate due entries")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingRule = null
                    presetType = RecurringType.EXPENSE
                    presetTitle = ""
                    showEditor = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("recurring_add_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = s.add, tint = Color.White)
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad).background(Color.Transparent),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Summary Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.2.dp, GoldLight.copy(alpha = 0.45f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.linearGradient(listOf(RoyalBlueBright, RoyalBlue, DeepNavy)))
                            .padding(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        if (isBn) "মাসিক আনুমানিক স্থির খরচ" else "Estimated Monthly Fixed Total",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                    Text(
                                        fmt(monthlyEstimateMinor),
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = GoldLight
                                    )
                                }
                                Icon3DBadge(
                                    icon = Icons.Filled.EventRepeat,
                                    topColor = GoldLight,
                                    bottomColor = GoldAccent,
                                    size = 46.dp,
                                    iconSize = 23.dp,
                                    cornerRadius = 14.dp,
                                    iconTint = DeepNavy
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (isBn) "সক্রিয় নিয়ম: ${activeRules.size} • বাকি ($currentMonthKey): $pendingThisMonth"
                                    else "Active: ${activeRules.size} • Pending ($currentMonthKey): $pendingThisMonth",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                                Button(
                                    onClick = { vm.loadAndRunRecurringExpenses(currentMonthKey) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = DeepNavy),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("recurring_generate_now_btn")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "এখনই তৈরি" else "Generate", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // One-tap Quick Presets
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (isBn) "দ্রুত যোগ করুন (Presets)" else "Quick Presets",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val presets = listOf(
                        Triple(if (isBn) "বাসা ভাড়া" else "House Rent", RecurringType.RENT, "Rent"),
                        Triple(if (isBn) "বিদ্যুৎ বিল" else "Electricity Bill", RecurringType.BILL, "Electricity"),
                        Triple(if (isBn) "গ্যাস বিল" else "Gas Bill", RecurringType.BILL, "Gas"),
                        Triple(if (isBn) "পানি বিল" else "Water Bill", RecurringType.BILL, "Water"),
                        Triple(if (isBn) "ইন্টারনেট" else "Internet Bill", RecurringType.BILL, "Internet"),
                        Triple(if (isBn) "মোবাইল বিল" else "Mobile Bill", RecurringType.BILL, "Mobile")
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(presets) { (label, type, bType) ->
                            AssistChip(
                                onClick = {
                                    editingRule = null
                                    presetType = type
                                    presetTitle = label
                                    presetBillType = bType
                                    showEditor = true
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = when (type) {
                                            RecurringType.RENT -> Icons.Filled.Home
                                            RecurringType.BILL -> Icons.Filled.ReceiptLong
                                            RecurringType.EXPENSE -> Icons.Filled.Repeat
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            if (rules.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon3DBadge(
                                icon = Icons.Filled.EventRepeat,
                                topColor = RoyalBlueBright,
                                bottomColor = RoyalBlue,
                                size = 56.dp,
                                iconSize = 28.dp,
                                cornerRadius = 18.dp,
                                iconTint = GoldLight
                            )
                            Text(
                                if (isBn) "কোনো পুনরাবৃত্ত খরচ সেট করা নেই" else "No recurring rules yet",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (isBn) "বাসা ভাড়া, বিদ্যুৎ, গ্যাস, পানি বা ইন্টারনেট বিল একবার সেট করুন—প্রতি মাসে অ্যাপ স্বয়ংক্রিয়ভাবে এন্ট্রি তৈরি করবে।"
                                else "Set up house rent, utility bills, or subscriptions once—entries generate automatically each month offline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(rules, key = { it.id }) { rule ->
                    val cur = state.currenciesByCode[rule.currencyCode] ?: baseCur
                    val isGeneratedThisMonth = rule.lastGeneratedMonth == currentMonthKey
                    val (topCol, botCol, icon) = when (rule.type) {
                        RecurringType.RENT -> Triple(RoyalBlueBright, RoyalBlue, Icons.Filled.Home)
                        RecurringType.BILL -> Triple(Color(0xFF818CF8), Color(0xFF3730A3), Icons.Filled.ReceiptLong)
                        RecurringType.EXPENSE -> Triple(Color(0xFFFB7185), Color(0xFFBE123C), Icons.Filled.EventRepeat)
                    }
                    GlassCard(modifier = Modifier.fillMaxWidth().testTag("recurring_card_${rule.id}"), cornerRadius = 20.dp) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon3DBadge(icon = icon, topColor = topCol, bottomColor = botCol, size = 44.dp, iconSize = 21.dp, cornerRadius = 13.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(rule.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    val sub = buildString {
                                        append(
                                            when (rule.type) {
                                                RecurringType.RENT -> if (isBn) "বাসা ভাড়া" else "House Rent"
                                                RecurringType.BILL -> rule.billType
                                                RecurringType.EXPENSE -> rule.categoryName
                                            }
                                        )
                                        append(" • ")
                                        val dayStr = if (bnDigits) Money.toBengaliDigits(rule.dayOfMonth.toString()) else rule.dayOfMonth.toString()
                                        append(if (isBn) "মাসের $dayStr তারিখ" else "Day $dayStr")
                                    }
                                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        Money.format(rule.amountMinor, cur.symbol, cur.decimalDigits, bnDigits),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = fc.expense
                                    )
                                    Text(
                                        if (rule.autoPostTransaction || rule.type == RecurringType.EXPENSE) {
                                            if (isBn) "অটো পোস্ট" else "Auto-Post"
                                        } else {
                                            if (isBn) "বকেয়া তৈরি" else "Create Due"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isGeneratedThisMonth) fc.income.copy(alpha = 0.14f) else fc.warning.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = if (isGeneratedThisMonth) {
                                            if (isBn) "✓ $currentMonthKey তৈরি হয়েছে" else "✓ Generated for $currentMonthKey"
                                        } else {
                                            if (isBn) "⏳ $currentMonthKey অপেক্ষমাণ" else "⏳ Pending for $currentMonthKey"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isGeneratedThisMonth) fc.income else fc.warning,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { vm.loadAndRunRecurringExpenses(currentMonthKey, forceRuleId = rule.id) }) {
                                        Icon(Icons.Filled.PlayCircleOutline, contentDescription = "Run now", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { editingRule = rule; showEditor = true }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit")
                                    }
                                    IconButton(onClick = { deleteTarget = rule }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = s.delete, tint = fc.expense)
                                    }
                                    Switch(checked = rule.enabled, onCheckedChange = { vm.toggleRecurringRule(rule.id, it) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        val existing = editingRule
        var type by remember(existing, presetType) { mutableStateOf(existing?.type ?: presetType) }
        var title by remember(existing, presetTitle) { mutableStateOf(existing?.title ?: presetTitle) }
        var provider by remember(existing) { mutableStateOf(existing?.providerOrLandlord ?: "") }
        var billType by remember(existing, presetBillType) { mutableStateOf(existing?.billType ?: presetBillType) }
        var categoryName by remember(existing) {
            mutableStateOf(existing?.categoryName ?: state.expenseCategories.firstOrNull()?.nameEn ?: "Other")
        }
        var amountText by remember(existing) {
            mutableStateOf(existing?.let { Money.formatInputString(it.amountMinor, baseCur.decimalDigits) } ?: "")
        }
        var dayText by remember(existing) { mutableStateOf((existing?.dayOfMonth ?: 5).toString()) }
        var autoPost by remember(existing) { mutableStateOf(existing?.autoPostTransaction ?: false) }
        var note by remember(existing) { mutableStateOf(existing?.note ?: "") }
        val billTypes = listOf("Electricity", "Gas", "Water", "Internet", "Mobile", "TV/Cable", "Maintenance", "Other")

        AlertDialog(
            onDismissRequest = { showEditor = false },
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    if (existing == null) (if (isBn) "নতুন পুনরাবৃত্ত খরচ" else "Add Recurring Expense")
                    else (if (isBn) "পুনরাবৃত্ত খরচ এডিট" else "Edit Recurring Expense"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            RecurringType.RENT to (if (isBn) "ভাড়া" else "Rent"),
                            RecurringType.BILL to (if (isBn) "বিল" else "Bill"),
                            RecurringType.EXPENSE to (if (isBn) "অন্যান্য" else "Expense")
                        ).forEach { (rt, lbl) ->
                            FilterChip(
                                selected = type == rt,
                                onClick = { type = rt },
                                label = { Text(lbl, maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (type == RecurringType.BILL) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(billTypes) { bt ->
                                FilterChip(selected = billType == bt, onClick = { billType = bt }, label = { Text(bt) })
                            }
                        }
                    }
                    if (type == RecurringType.EXPENSE && state.expenseCategories.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.expenseCategories.take(12)) { cat ->
                                val cname = if (isBn && cat.nameBn.isNotBlank()) cat.nameBn else cat.nameEn
                                FilterChip(
                                    selected = categoryName == cat.nameEn || categoryName == cname,
                                    onClick = { categoryName = cat.nameEn },
                                    label = { Text(cname) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(if (type == RecurringType.RENT) (if (isBn) "বাড়ি/ফ্ল্যাটের নাম" else "Property Name") else s.title) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (type != RecurringType.EXPENSE) {
                        OutlinedTextField(
                            value = provider,
                            onValueChange = { provider = it },
                            label = {
                                Text(
                                    if (type == RecurringType.RENT) (if (isBn) "বাড়িওয়ালার নাম" else "Landlord Name")
                                    else (if (isBn) "প্রতিষ্ঠান (DESCO/Titas...)" else "Provider")
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it },
                            label = { Text("${s.amount} (${baseCur.symbol})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                        OutlinedTextField(
                            value = dayText,
                            onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) dayText = it },
                            label = { Text(if (isBn) "তারিখ (১-২৮)" else "Day (1-28)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(if (isBn) "মন্তব্য (ঐচ্ছিক)" else "Note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (type != RecurringType.EXPENSE) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { autoPost = !autoPost }.padding(end = 6.dp)
                        ) {
                            Checkbox(checked = autoPost, onCheckedChange = { autoPost = it })
                            Text(
                                if (isBn) "স্বয়ংক্রিয়ভাবে পরিশোধিত খরচ হিসেবে লেনদেনে যোগ করুন"
                                else "Auto-post as paid expense transaction",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amtMinor = Money.parseToMinor(amountText, baseCur.decimalDigits) ?: return@Button
                    if (amtMinor <= 0L) return@Button
                    val safeTitle = title.trim().ifBlank {
                        when (type) {
                            RecurringType.RENT -> if (isBn) "বাসা ভাড়া" else "House Rent"
                            RecurringType.BILL -> "$billType Bill"
                            RecurringType.EXPENSE -> categoryName
                        }
                    }
                    val safeDay = (dayText.toIntOrNull() ?: 1).coerceIn(1, 28)
                    vm.saveRecurringRule(
                        RecurringExpenseRule(
                            id = existing?.id ?: System.currentTimeMillis(),
                            title = safeTitle,
                            type = type,
                            billType = billType,
                            providerOrLandlord = provider.trim(),
                            categoryName = categoryName,
                            amountMinor = amtMinor,
                            currencyCode = baseCur.code,
                            dayOfMonth = safeDay,
                            autoPostTransaction = if (type == RecurringType.EXPENSE) true else autoPost,
                            enabled = existing?.enabled ?: true,
                            lastGeneratedMonth = existing?.lastGeneratedMonth ?: "",
                            note = note.trim()
                        )
                    )
                    showEditor = false
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showEditor = false }) { Text(s.cancel) } }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = if (isBn) "পুনরাবৃত্ত নিয়ম মুছবেন?" else "Delete Recurring Rule?",
            message = if (isBn) "\"${target.title}\" নিয়মটি মুছে ফেলবেন? আগে তৈরি হওয়া হিসাবগুলো অক্ষত থাকবে।"
            else "Delete \"${target.title}\"? Previously generated records will stay intact.",
            onConfirm = {
                vm.deleteRecurringRule(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}
