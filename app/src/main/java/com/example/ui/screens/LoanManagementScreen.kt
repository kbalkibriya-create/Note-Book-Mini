package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.DateUtil
import com.example.core.Money
import com.example.data.db.LoanEntity
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
import kotlinx.coroutines.launch

@Composable
fun LoanManagementScreen(
    state: AppUiState,
    vm: AppViewModel,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val isBn = s.isBn
    val scope = rememberCoroutineScope()
    val baseCur = state.baseCurrencyEntity

    var tab by remember { mutableIntStateOf(0) } // 0 = GIVEN (পাওনা), 1 = BORROWED (দেনা)
    var showAddDialog by remember { mutableStateOf(false) }
    var settleTarget by remember { mutableStateOf<LoanEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<LoanEntity?>(null) }

    val direction = if (tab == 0) "GIVEN" else "BORROWED"
    val filtered = remember(state.loans, direction) { state.loans.filter { it.direction == direction } }
    val totalRem = filtered.filter { it.currencyCode == baseCur.code }.fold(0L) { acc, l ->
        Money.safeAdd(acc, Money.safeSubtract(l.principalMinor, l.settledMinor).coerceAtLeast(0L))
    }

    Scaffold(
        topBar = { NoteBookTopBar(title = s.loansTitle, onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }, containerColor = Color(0xFF6A1B9A)) {
                Icon(Icons.Filled.Add, contentDescription = s.add, tint = Color.White)
            }
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background)) {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(s.moneyGiven) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(s.moneyBorrowed) })
            }
            Surface(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                shape = RoundedCornerShape(14.dp),
                color = if (tab == 0) fc.incomeContainer else fc.expenseContainer
            ) {
                Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (tab == 0) (if (isBn) "মোট পাওনা বাকি" else "Total Receivable") else (if (isBn) "মোট দেনা বাকি" else "Total Payable"), fontWeight = FontWeight.SemiBold)
                    Text(
                        Money.format(totalRem, baseCur.symbol, baseCur.decimalDigits, state.settings.useBengaliDigits),
                        color = if (tab == 0) fc.income else fc.expense,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            if (filtered.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Filled.Handshake,
                    title = if (tab == 0) (if (isBn) "কোনো পাওনা রেকর্ড নেই" else "No money given records") else (if (isBn) "কোনো দেনা রেকর্ড নেই" else "No borrowed records"),
                    subtitle = if (isBn) "ধারের টাকা সাধারণ আয় বা ব্যয় হিসেবে গণনা হয় না—এখানে আলাদাভাবে হিসাব সংরক্ষিত থাকে।" else "Borrowed money and loan repayments are tracked separately from earned income.",
                    actionLabel = s.addLoan,
                    onAction = { showAddDialog = true },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { loan ->
                        val cur = state.currenciesByCode[loan.currencyCode] ?: baseCur
                        val rem = Money.safeSubtract(loan.principalMinor, loan.settledMinor).coerceAtLeast(0L)
                        val fmt = { m: Long -> Money.format(m, cur.symbol, cur.decimalDigits, state.settings.useBengaliDigits) }
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(loan.personName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    AssistChip(onClick = {}, label = { Text(if (loan.isSettled) s.paid else s.due, color = if (loan.isSettled) fc.income else fc.warning) })
                                }
                                Text("${DateUtil.formatDate(loan.startDateMs, state.settings.dateFormat, isBn)} • ${if (isBn) "মূল" else "Principal"}: ${fmt(loan.principalMinor)}", style = MaterialTheme.typography.bodySmall)
                                Text("${if (isBn) "পরিশোধিত" else "Settled"}: ${fmt(loan.settledMinor)}  •  ${s.due}: ${fmt(rem)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = if (rem == 0L) fc.income else fc.expense)
                                if (loan.notes.isNotBlank()) Text(loan.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    if (!loan.isSettled) {
                                        TextButton(onClick = { settleTarget = loan }) {
                                            Text(if (tab == 0) (if (isBn) "ফেরত নিন" else "Record Return") else (if (isBn) "পরিশোধ করুন" else "Repay"))
                                        }
                                    }
                                    IconButton(onClick = { deleteTarget = loan }) {
                                        Icon(Icons.Filled.Delete, contentDescription = s.delete, tint = fc.expense)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var amountText by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(if (tab == 0) s.moneyGiven else s.moneyBorrowed) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(if (isBn) "ব্যক্তির নাম" else "Person Name") }, singleLine = true)
                    OutlinedTextField(value = amountText, onValueChange = { amountText = it }, label = { Text("${s.amount} (${baseCur.symbol})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(s.description) }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val minor = Money.parseToMinor(amountText, baseCur.decimalDigits) ?: return@Button
                    if (name.isBlank() || minor <= 0L) return@Button
                    scope.launch {
                        vm.repo.addLoan(
                            LoanEntity(direction = direction, personName = name.trim(), principalMinor = minor, currencyCode = baseCur.code, startDateMs = System.currentTimeMillis(), notes = notes.trim()),
                            baseCurrency = state.settings.baseCurrency
                        )
                        vm.showToast(if (isBn) "ধারের হিসাব সংরক্ষিত" else "Loan saved")
                        showAddDialog = false
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text(s.cancel) } }
        )
    }

    settleTarget?.let { loan ->
        val cur = state.currenciesByCode[loan.currencyCode] ?: baseCur
        val rem = Money.safeSubtract(loan.principalMinor, loan.settledMinor).coerceAtLeast(0L)
        var amtText by remember { mutableStateOf(Money.formatInputString(rem, cur.decimalDigits)) }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { settleTarget = null },
            title = { Text(loan.personName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amtText, onValueChange = { amtText = it }, label = { Text("${s.amount} (${cur.symbol})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(s.description) }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val minor = Money.parseToMinor(amtText, cur.decimalDigits) ?: return@Button
                    if (minor <= 0L) return@Button
                    scope.launch {
                        vm.repo.recordLoanPayment(loan.id, minor, System.currentTimeMillis(), note, state.settings.baseCurrency)
                        vm.showToast(if (isBn) "আপডেট হয়েছে" else "Payment recorded")
                        settleTarget = null
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { settleTarget = null }) { Text(s.cancel) } }
        )
    }

    deleteTarget?.let { l ->
        ConfirmDeleteDialog(
            title = s.delete,
            message = s.confirmDelete,
            onConfirm = { scope.launch { vm.repo.deleteLoan(l) }; deleteTarget = null },
            onDismiss = { deleteTarget = null }
        )
    }
}
