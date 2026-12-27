package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.DateUtil
import com.example.core.SecurityManager
import com.example.data.prefs.AppAccent
import com.example.data.prefs.AppThemeMode
import com.example.export.ReportExportRequest
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.navigation.Routes
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel

@Composable
fun SettingsScreen(
    state: AppUiState,
    vm: AppViewModel,
    onNavigate: (String) -> Unit
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val isBn = s.isBn
    val context = LocalContext.current
    val set = state.settings

    var showPinDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    val attachKb = remember(state.txAttachments, state.noteAttachments) { vm.storage.totalAttachmentBytes() / 1024L }
    val exportKb = remember { vm.storage.totalExportBytes() / 1024L }

    Scaffold(topBar = { NoteBookTopBar(title = s.settingsTitle) }) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Language & Region
            item {
                SettingsGroup(if (isBn) "ভাষা ও মুদ্রা" else "Language & Currency") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = set.language == "bn", onClick = { vm.setLanguage("bn") }, label = { Text("বাংলা") }, modifier = Modifier.weight(1f))
                        FilterChip(selected = set.language == "en", onClick = { vm.setLanguage("en") }, label = { Text("English") }, modifier = Modifier.weight(1f))
                    }
                    HorizontalDivider()
                    SettingsClickRow(Icons.Filled.CurrencyExchange, s.currencyTitle, "${state.baseCurrencyEntity.flagEmoji} ${state.baseCurrencyEntity.code} (${state.baseCurrencyEntity.symbol})") {
                        onNavigate(Routes.CURRENCY)
                    }
                    SettingsToggleRow(if (isBn) "বাংলা সংখ্যা ব্যবহার করুন" else "Use Bengali digits", set.useBengaliDigits) { vm.setUseBengaliDigits(it) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("dd MMM yyyy", "dd/MM/yyyy", "yyyy-MM-dd").forEach { fmt ->
                            FilterChip(selected = set.dateFormat == fmt, onClick = { vm.setDateFormat(fmt) }, label = { Text(fmt, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                }
            }

            // Appearance
            item {
                SettingsGroup(if (isBn) "থিম ও ডিজাইন" else "Appearance") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = set.themeMode == AppThemeMode.LIGHT, onClick = { vm.setThemeMode(AppThemeMode.LIGHT) }, label = { Text("Light") }, modifier = Modifier.weight(1f))
                        FilterChip(selected = set.themeMode == AppThemeMode.DARK, onClick = { vm.setThemeMode(AppThemeMode.DARK) }, label = { Text("Dark") }, modifier = Modifier.weight(1f))
                        FilterChip(selected = set.themeMode == AppThemeMode.AMOLED, onClick = { vm.setThemeMode(AppThemeMode.AMOLED) }, label = { Text("AMOLED") }, modifier = Modifier.weight(1f))
                    }
                    Text(if (isBn) "অ্যাকসেন্ট রঙ" else "Accent Color", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppAccent.entries.forEach { acc ->
                            FilterChip(
                                selected = set.accent == acc,
                                onClick = { vm.setAccent(acc) },
                                label = { Text(acc.name.substringBefore("_").lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Text("${if (isBn) "ফন্টের আকার" else "Font Size"}: ${set.fontScalePercent}%", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = set.fontScalePercent.toFloat(),
                        onValueChange = { vm.setFontScale(it.toInt()) },
                        valueRange = 85f..120f,
                        steps = 6
                    )
                }
            }

            // Dashboard Customization
            item {
                SettingsGroup(if (isBn) "ড্যাশবোর্ড কাস্টমাইজেশন" else "Dashboard Cards") {
                    SettingsToggleRow(s.monthlyTrend, set.showChartsOnDashboard) { vm.toggleDashboardCard("charts", it) }
                    SettingsToggleRow(s.savingsProgress, set.showSavingsOnDashboard) { vm.toggleDashboardCard("savings", it) }
                    SettingsToggleRow(s.budgetProgress, set.showBudgetOnDashboard) { vm.toggleDashboardCard("budget", it) }
                    SettingsToggleRow(s.pendingRent, set.showPendingRentOnDashboard) { vm.toggleDashboardCard("rent", it) }
                    SettingsToggleRow(s.upcomingBills, set.showUpcomingBillsOnDashboard) { vm.toggleDashboardCard("bills", it) }
                    SettingsToggleRow(s.outstandingLoans, set.showLoansOnDashboard) { vm.toggleDashboardCard("loans", it) }
                    SettingsToggleRow(s.currencyBalances, set.showCurrencyBalancesOnDashboard) { vm.toggleDashboardCard("currencies", it) }
                }
            }

            // Security
            item {
                SettingsGroup(if (isBn) "নিরাপত্তা (সম্পূর্ণ অফলাইন)" else "Security (Local)") {
                    val hasPin = !set.pinHash.isNullOrBlank()
                    SettingsClickRow(
                        Icons.Filled.Pin,
                        if (isBn) "অ্যাপ পিন লক" else "App PIN Lock",
                        if (hasPin) (if (isBn) "সক্রিয় (পরিবর্তন বা বন্ধ করুন)" else "Enabled (tap to change/disable)") else (if (isBn) "বন্ধ" else "Disabled")
                    ) { showPinDialog = true }
                    val bioAvail = remember { SecurityManager.isBiometricAvailable(context) }
                    SettingsToggleRow(
                        if (isBn) "বায়োমেট্রিক আনলক" else "Biometric Unlock",
                        set.biometricEnabled
                    ) { enabled ->
                        if (enabled && (!hasPin || !bioAvail)) {
                            vm.showToast(if (isBn) "প্রথমে পিন সেট করুন এবং বায়োমেট্রিক সক্রিয় থাকতে হবে" else "Set a PIN first and ensure device biometrics are enrolled")
                        } else {
                            vm.setBiometric(enabled)
                        }
                    }
                    SettingsClickRow(Icons.Filled.NotificationsActive, s.remindersTitle, if (set.remindersEnabled) "ON" else "OFF") {
                        onNavigate(Routes.REMINDERS)
                    }
                }
            }

            // Data, Backup & Storage
            item {
                SettingsGroup(if (isBn) "ডেটা, ব্যাকআপ ও স্টোরেজ" else "Data, Backup & Storage") {
                    SettingsClickRow(Icons.Filled.Backup, s.backupTitle, if (isBn) "ZIP ব্যাকআপ ও রিস্টোর" else "SAF ZIP backup & restore") {
                        onNavigate(Routes.BACKUP)
                    }
                    SettingsClickRow(Icons.Filled.FileDownload, if (isBn) "সব ডেটা এক্সপোর্ট (CSV)" else "Export All Data (CSV)", "${state.transactions.size} transactions") {
                        val m = state.dashboard
                        vm.exportReport(
                            "CSV",
                            ReportExportRequest(
                                reportTitle = "All Transactions Export",
                                dateRangeLabel = "All Time (${DateUtil.dateKey(System.currentTimeMillis())})",
                                baseCurrency = state.baseCurrencyEntity,
                                totalIncomeMinor = m?.totalIncomeMinor ?: 0L,
                                totalExpenseMinor = m?.totalExpenseMinor ?: 0L,
                                balanceMinor = m?.availableBalanceMinor ?: 0L,
                                transactions = state.transactions,
                                currenciesByCode = state.currenciesByCode,
                                isBengali = isBn,
                                useBengaliDigits = set.useBengaliDigits
                            )
                        )
                    }
                    SettingsClickRow(Icons.Filled.Storage, if (isBn) "স্টোরেজ ম্যানেজার" else "Storage Manager", "Receipts: ${attachKb} KB • Exports: ${exportKb} KB") {
                        val cleared = vm.storage.clearExportsAndCache() / 1024L
                        vm.showToast(if (isBn) "$cleared KB ক্যাশ পরিষ্কার হয়েছে" else "Cleared $cleared KB temp exports")
                    }
                    SettingsClickRow(Icons.Filled.DeleteForever, if (isBn) "অ্যাপ রিসেট করুন" else "Reset Application", if (isBn) "সব লোকাল ডেটা মুছে ফেলুন" else "Erase all local records", titleColor = fc.expense) {
                        showResetDialog = true
                    }
                }
            }

            // About & Privacy
            item {
                SettingsGroup(if (isBn) "তথ্য ও গোপনীয়তা" else "About & Privacy") {
                    SettingsClickRow(Icons.Filled.Info, if (isBn) "অ্যাপ সম্পর্কে" else "About NoteBook Mini", "v1.0.0 • Ultimate Edition") { showAboutDialog = true }
                    SettingsClickRow(Icons.Filled.PrivacyTip, if (isBn) "গোপনীয়তা নীতি" else "Privacy Policy", s.offlineBadge) { showPrivacyDialog = true }
                }
            }
        }
    }

    if (showPinDialog) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(if (isBn) "৪-সংখ্যার পিন সেট করুন" else "Set 4-Digit App PIN") },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPin = it },
                    label = { Text("PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newPin.length == 4) {
                        vm.setPin(newPin)
                        vm.showToast(if (isBn) "পিন সক্রিয় হয়েছে" else "PIN enabled")
                        showPinDialog = false
                    }
                }) { Text(s.save) }
            },
            dismissButton = {
                Row {
                    if (!set.pinHash.isNullOrBlank()) {
                        TextButton(onClick = {
                            vm.setPin(null)
                            vm.showToast(if (isBn) "পিন বন্ধ হয়েছে" else "PIN disabled")
                            showPinDialog = false
                        }) { Text(if (isBn) "বন্ধ করুন" else "Disable", color = fc.expense) }
                    }
                    TextButton(onClick = { showPinDialog = false }) { Text(s.cancel) }
                }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(if (isBn) "সব ডেটা মুছে ফেলবেন?" else "Reset All Data?") },
            text = { Text(if (isBn) "এতে আপনার সমস্ত লেনদেন, নোট, ভাড়া, বিল, ধার ও ছবি স্থায়ীভাবে মুছে যাবে।" else "This permanently deletes all local transactions, notes, rent, bills, loans, and images.") },
            confirmButton = {
                Button(
                    onClick = {
                        vm.resetAll { vm.showToast(if (isBn) "অ্যাপ রিসেট হয়েছে" else "App reset completed") }
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = fc.expense)
                ) { Text(if (isBn) "রিসেট" else "Reset", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { showResetDialog = false }) { Text(s.cancel) } }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("NoteBook Mini – Ultimate Edition") },
            text = { Text("${s.tagline}\n${s.taglineBottom}\n\nVersion: 1.0.0\n100% Offline • No Account • No Cloud • No Ads") },
            confirmButton = { TextButton(onClick = { showAboutDialog = false }) { Text(s.close) } }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text(if (isBn) "গোপনীয়তা নীতি" else "Privacy Policy") },
            text = {
                Text(
                    if (isBn) "NoteBook Mini সম্পূর্ণ অফলাইনে কাজ করে। আপনার কোনো তথ্য কোনো সার্ভারে পাঠানো হয় না, কোনো লগইন নেই এবং কোনো ট্র্যাকার নেই। সমস্ত হিসাব ও ছবি শুধুমাত্র আপনার ফোনের নিরাপদ লোকাল স্টোরেজে থাকে।"
                    else "NoteBook Mini operates 100% offline. No data is ever transmitted to any server, cloud, or third party. All records and receipt images stay strictly inside your device's private storage."
                )
            },
            confirmButton = { TextButton(onClick = { showPrivacyDialog = false }) { Text(s.close) } }
        )
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun SettingsClickRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = titleColor, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = titleColor)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsToggleRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
