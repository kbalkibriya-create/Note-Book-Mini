package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.DateUtil
import com.example.core.Money
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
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

    var tab by remember { mutableIntStateOf(0) } // 0 = All Currencies, 1 = Converter & Manual Rates
    var query by remember { mutableStateOf("") }

    Scaffold(topBar = { NoteBookTopBar(title = s.currencyTitle, onBack = onBack) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background)) {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(if (isBn) "সব মুদ্রা (${state.currencies.size})" else "All (${state.currencies.size})") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(if (isBn) "কনভার্টার ও রেট" else "Converter & Rates") })
            }

            if (tab == 0) {
                val filtered = remember(query, state.currencies) {
                    val q = query.trim().lowercase()
                    if (q.isEmpty()) state.currencies
                    else state.currencies.filter {
                        it.code.lowercase().contains(q) || it.nameEn.lowercase().contains(q) || it.nameBn.contains(q) || it.symbol.contains(q)
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(s.search) },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(16.dp)
                )
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.code }) { c ->
                        val isBase = c.code == state.settings.baseCurrency
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable {
                                vm.setBaseCurrency(c.code)
                                vm.showToast(if (isBn) "বেস মুদ্রা ${c.code} সেট হয়েছে" else "Base currency set to ${c.code}")
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isBase) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(c.flagEmoji, style = MaterialTheme.typography.headlineSmall)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("${c.code} • ${c.symbol}", fontWeight = FontWeight.Bold)
                                    Text(if (isBn) c.nameBn else c.nameEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (isBase) Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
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
                    item {
                        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(if (isBn) "অফলাইন মুদ্রা কনভার্টার" else "Offline Currency Converter", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AssistChip(onClick = { pickTarget = "FROM" }, label = { Text("${fromCur.flagEmoji} $fromCode") }, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { val t = fromCode; fromCode = toCode; toCode = t }) {
                                        Icon(Icons.Filled.SwapHoriz, "Swap")
                                    }
                                    AssistChip(onClick = { pickTarget = "TO" }, label = { Text("${toCur.flagEmoji} $toCode") }, modifier = Modifier.weight(1f))
                                }
                                OutlinedTextField(value = amountText, onValueChange = { amountText = it }, label = { Text("${s.amount} ($fromCode)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = rateText, onValueChange = { rateText = it }, label = { Text("1 $fromCode = ? $toCode") }, supportingText = { Text(if (isBn) "ভুয়া লাইভ রেট ব্যবহার করা হয় না—সঠিক ম্যানুয়াল রেট লিখুন।" else "No fake live rates. Enter your manual offline rate.") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                                if (converted != null) {
                                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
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
                                                vm.repo.saveExchangeRate(fromCode, toCode, rateText)
                                                vm.showToast(if (isBn) "রেট ইতিহাসে সংরক্ষিত" else "Manual rate saved to history")
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isBn) "রেট সংরক্ষণ করুন" else "Save Rate Snapshot")
                                }
                            }
                        }
                    }

                    item {
                        Text(if (isBn) "সংরক্ষিত রেট ইতিহাস" else "Exchange Rate History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    items(state.exchangeRates, key = { it.id }) { r ->
                        Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("1 ${r.fromCode} = ${r.rateDecimal} ${r.toCode}", fontWeight = FontWeight.Bold)
                                    Text(DateUtil.formatDateTime(r.effectiveAtMs, isBn), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { scope.launch { vm.repo.deleteExchangeRate(r.id) } }) {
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
