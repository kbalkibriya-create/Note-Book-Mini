package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.DateUtil
import com.example.core.Money
import com.example.data.db.BudgetEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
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
    val scope = rememberCoroutineScope()
    val baseCur = state.baseCurrencyEntity
    val (cy, cm) = remember { DateUtil.currentYearMonth() }
    val monthKey = remember { DateUtil.yearMonthKey(cy, cm) }
    val summary = remember(state.transactions, state.settings.baseCurrency) { vm.monthlySummary(cy, cm) }

    var showAdd by remember { mutableStateOf(false) }
    val monthBudgets = remember(state.budgets, monthKey) { state.budgets.filter { it.yearMonth == monthKey } }

    Scaffold(
        topBar = { NoteBookTopBar(title = "${s.budgetTitle} ($monthKey)", onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }, containerColor = MaterialTheme.colorScheme.primary) {
                Icon(Icons.Filled.Add, contentDescription = s.add, tint = Color.White)
            }
        }
    ) { pad ->
        if (monthBudgets.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background).padding(16.dp)) {
                EmptyStateCard(
                    icon = Icons.Filled.TrackChanges,
                    title = if (isBn) "কোনো বাজেট সেট করা নেই" else "No budget set for this month",
                    subtitle = if (isBn) "মাসিক মোট, ভাড়া, বাজার বা বিলের জন্য নিজের বাজেট সীমা নির্ধারণ করুন।" else "Set monthly overall, rent, grocery, bills, or custom category limits.",
                    actionLabel = if (isBn) "বাজেট যোগ করুন" else "Add Budget",
                    onAction = { showAdd = true }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(monthBudgets, key = { it.id }) { b ->
                    val spent = when (b.scopeKey) {
                        "OVERALL" -> summary.expenseMinor
                        "RENT" -> summary.rentPaidMinor
                        "BILLS" -> summary.billsPaidMinor
                        "GROCERY" -> summary.marketExpenseMinor
                        else -> summary.expenseByCategory.firstOrNull { it.categoryName.equals(b.displayName, true) }?.amountMinor ?: 0L
                    }
                    val ratio = if (b.limitMinor > 0L) (spent.toDouble() / b.limitMinor.toDouble()).toFloat() else 0f
                    val isOver = ratio >= 1f
                    val isWarn = ratio * 100 >= b.warningPercent
                    val barColor = when {
                        isOver -> fc.expense
                        isWarn -> fc.warning
                        else -> fc.income
                    }
                    val rem = Money.safeSubtract(b.limitMinor, spent)
                    val fmt = { m: Long -> Money.format(m, baseCur.symbol, baseCur.decimalDigits, state.settings.useBengaliDigits) }

                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(b.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                IconButton(onClick = { scope.launch { vm.repo.deleteBudget(b.id) } }) {
                                    Icon(Icons.Filled.Delete, contentDescription = s.delete, tint = fc.expense)
                                }
                            }
                            LinearProgressIndicator(
                                progress = { ratio.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)),
                                color = barColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${if (isBn) "খরচ" else "Spent"}: ${fmt(spent)}", style = MaterialTheme.typography.bodySmall, color = barColor)
                                Text("${if (isBn) "বাকি" else "Left"}: ${fmt(rem)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            }
                            if (isOver || isWarn) {
                                Text(
                                    if (isOver) (if (isBn) "⚠ বাজেট অতিক্রম করেছে!" else "⚠ Budget exceeded!")
                                    else (if (isBn) "⚠ বাজেট সীমার কাছাকাছি" else "⚠ Approaching budget limit"),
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

    if (showAdd) {
        val scopes = listOf(
            "OVERALL" to (if (isBn) "মাসিক মোট বাজেট" else "Overall Monthly"),
            "RENT" to (if (isBn) "বাসা ভাড়া বাজেট" else "Rent Budget"),
            "GROCERY" to (if (isBn) "বাজার বাজেট" else "Grocery Budget"),
            "BILLS" to (if (isBn) "বিল বাজেট" else "Bills Budget")
        )
        var selectedScope by remember { mutableStateOf(scopes.first()) }
        var limitText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(if (isBn) "বাজেট সীমা নির্ধারণ" else "Set Budget Limit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    scopes.forEach { sc ->
                        FilterChip(
                            selected = selectedScope.first == sc.first,
                            onClick = { selectedScope = sc },
                            label = { Text(sc.second) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(value = limitText, onValueChange = { limitText = it }, label = { Text("${if (isBn) "সীমা" else "Limit"} (${baseCur.symbol})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val minor = Money.parseToMinor(limitText, baseCur.decimalDigits) ?: return@Button
                    if (minor <= 0L) return@Button
                    scope.launch {
                        vm.repo.saveBudget(
                            BudgetEntity(
                                yearMonth = monthKey,
                                scopeKey = selectedScope.first,
                                displayName = selectedScope.second,
                                limitMinor = minor,
                                currencyCode = baseCur.code
                            )
                        )
                        showAdd = false
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(s.cancel) } }
        )
    }
}
