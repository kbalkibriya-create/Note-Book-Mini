package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.DateUtil
import com.example.core.Money
import com.example.ui.components.GlassCard
import com.example.ui.components.Icon3DBadge
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueBright
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
import com.example.ui.vm.ToastType
import kotlinx.coroutines.launch

@Composable
fun CurrencyScreen(
    state: AppUiState,
    vm: AppViewModel,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val isBn = s.isBn
    val scope = rememberCoroutineScope()

    var tab by remember { mutableIntStateOf(0) } // 0 = All Currencies, 1 = Converter & Live Rates
    var query by remember { mutableStateOf("") }
    var syncing by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { NoteBookTopBar(title = s.currencyTitle, onBack = onBack) }
    ) { pad ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .background(Color.Transparent)
        ) {
            PrimaryTabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
                Tab(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    text = { Text(if (isBn) "সব মুদ্রা (${state.currencies.size})" else "All (${state.currencies.size})") }
                )
                Tab(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    text = { Text(if (isBn) "অটো রেট ও কনভার্টার" else "Live Rates & Converter") }
                )
            }

            if (tab == 0) {
                val filtered = remember(query, state.currencies) {
                    val q = query.trim().lowercase()
                    if (q.isEmpty()) state.currencies
                    else state.currencies.filter {
                        it.code.lowercase().contains(q) || it.nameEn.lowercase().contains(q) || it.nameBn.contains(q) || it.symbol.contains(q)
                    }
                }
                GlassCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    cornerRadius = 18.dp
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(s.search) },
                        leadingIcon = { Icon(Icons.Filled.Search, null) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.code }) { c ->
                        val isBase = c.code == state.settings.baseCurrency
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 18.dp,
                            tintOverride = if (isBase) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f) else null,
                            onClick = {
                                vm.setBaseCurrency(c.code)
                                vm.showToast(if (isBn) "বেস মুদ্রা ${c.code} সেট হয়েছে" else "Base currency set to ${c.code}", ToastType.SAVED)
                            }
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(c.flagEmoji, style = MaterialTheme.typography.headlineSmall)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("${c.code} • ${c.symbol}", fontWeight = FontWeight.Bold)
                                    Text(
                                        if (isBn) c.nameBn else c.nameEn,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isBase) Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            } else {
                var fromCode by remember { mutableStateOf("USD") }
                var toCode by remember { mutableStateOf(state.settings.baseCurrency) }
                var amountText by remember { mutableStateOf("100") }
                var rateText by remember { mutableStateOf("") }
                var pickTarget by remember { mutableStateOf<String?>(null) }

                LaunchedEffect(fromCode, toCode, state.exchangeRates) {
                    rateText = vm.repo.getLatestRateDecimal(fromCode, toCode) ?: ""
                }

                val fromCur = state.currenciesByCode[fromCode] ?: state.baseCurrencyEntity
                val toCur = state.currenciesByCode[toCode] ?: state.baseCurrencyEntity
                val converted = remember(amountText, rateText, fromCur, toCur) {
                    val m = Money.parseToMinor(amountText, fromCur.decimalDigits) ?: return@remember null
                    if (rateText.isBlank()) return@remember null
                    Money.convertMinor(m, fromCur.decimalDigits, toCur.decimalDigits, rateText)
                }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Auto Live Market FX Rate Card
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon3DBadge(
                                        icon = Icons.Filled.AutoAwesome,
                                        topColor = RoyalBlueBright,
                                        bottomColor = RoyalBlue,
                                        size = 40.dp,
                                        iconSize = 20.dp,
                                        cornerRadius = 12.dp
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            if (isBn) "অটো মার্কেট কারেন্সি রেট" else "Auto Market Exchange Rates",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (state.settings.lastRateSyncMs > 0L) {
                                                "${if (isBn) "শেষ আপডেট" else "Updated"}: ${DateUtil.formatDateTime(state.settings.lastRateSyncMs, isBn)}"
                                            } else {
                                                if (isBn) "ইন্টারনেট থাকলে স্বয়ংক্রিয়ভাবে আপডেট হয়, অফলাইনে সংরক্ষিত রেট ব্যবহার হয়।"
                                                else "Auto-updates when online; uses cached rates seamlessly offline."
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = state.settings.onlineRatesEnabled,
                                        onCheckedChange = { vm.setOnlineRatesEnabled(it) }
                                    )
                                }

                                Button(
                                    onClick = {
                                        if (!syncing) {
                                            syncing = true
                                            vm.syncLiveCurrencyRates(silent = false) { _, _ ->
                                                syncing = false
                                            }
                                        }
                                    },
                                    enabled = !syncing,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("sync_live_rates_btn"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    if (syncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = Color.White
                                        )
                                    } else {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        if (syncing) (if (isBn) "আপডেট হচ্ছে..." else "Updating...")
                                        else (if (isBn) "লাইভ মার্কেট রেট আপডেট করুন" else "Sync Live Market Rates Now")
                                    )
                                }
                            }
                        }
                    }

                    // Converter Card
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    if (isBn) "মুদ্রা কনভার্টার" else "Currency Converter",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AssistChip(onClick = { pickTarget = "FROM" }, label = { Text("${fromCur.flagEmoji} $fromCode") }, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { val t = fromCode; fromCode = toCode; toCode = t }) {
                                        Icon(Icons.Filled.SwapHoriz, contentDescription = "Swap")
                                    }
                                    AssistChip(onClick = { pickTarget = "TO" }, label = { Text("${toCur.flagEmoji} $toCode") }, modifier = Modifier.weight(1f))
                                }
                                OutlinedTextField(
                                    value = amountText,
                                    onValueChange = { amountText = it },
                                    label = { Text("${s.amount} ($fromCode)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = rateText,
                                    onValueChange = { rateText = it },
                                    label = { Text("1 $fromCode = ? $toCode") },
                                    supportingText = {
                                        Text(
                                            if (isBn) "মার্কেট থেকে অটো আপডেট হয় অথবা নিজে কাস্টম রেট লিখতে পারেন।"
                                            else "Synced from live market or enter your own rate."
                                        )
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (converted != null) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            Money.format(converted, toCur.symbol, toCur.decimalDigits, state.settings.useBengaliDigits),
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(14.dp)
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        if (rateText.isNotBlank()) {
                                            scope.launch {
                                                vm.repo.saveExchangeRate(fromCode, toCode, rateText, note = "Manual")
                                                vm.showToast(if (isBn) "রেট ইতিহাসে সংরক্ষিত" else "Rate saved to history", ToastType.SAVED)
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isBn) "রেট সংরক্ষণ করুন" else "Save Rate Snapshot")
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            if (isBn) "সংরক্ষিত রেট ইতিহাস" else "Exchange Rate History",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(state.exchangeRates, key = { it.id }) { r ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("1 ${r.fromCode} = ${r.rateDecimal} ${r.toCode}", fontWeight = FontWeight.Bold)
                                    Text(
                                        "${if (r.note.isNotBlank()) "${r.note} • " else ""}${DateUtil.formatDateTime(r.effectiveAtMs, isBn)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = {
                                    scope.launch {
                                        vm.repo.deleteExchangeRate(r.id)
                                        vm.showToast(if (isBn) "রেট মুছে ফেলা হয়েছে" else "Rate deleted", ToastType.DELETED)
                                    }
                                }) {
                                    Icon(Icons.Filled.Delete, contentDescription = s.delete, tint = fc.expense)
                                }
                            }
                        }
                    }
                }

                pickTarget?.let { target ->
                    SimpleCurrencyPickerDialog(
                        currencies = state.currencies,
                        isBn = isBn,
                        onSelect = {
                            if (target == "FROM") fromCode = it.code else toCode = it.code
                            pickTarget = null
                        },
                        onDismiss = { pickTarget = null }
                    )
                }
            }
        }
    }
}
