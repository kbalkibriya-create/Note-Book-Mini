package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.Money
import com.example.data.db.SavingsGoalEntity
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
import kotlinx.coroutines.launch

@Composable
fun SavingsScreen(
    state: AppUiState,
    vm: AppViewModel,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val isBn = s.isBn
    val scope = rememberCoroutineScope()
    val baseCur = state.baseCurrencyEntity

    var showAddGoal by remember { mutableStateOf(false) }
    var moveTarget by remember { mutableStateOf<Pair<SavingsGoalEntity, Boolean>?>(null) } // goal to isDeposit
    var deleteTarget by remember { mutableStateOf<SavingsGoalEntity?>(null) }

    Scaffold(
        topBar = { NoteBookTopBar(title = s.savingsTitle, onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddGoal = true }, containerColor = GoldAccent) {
                Icon(Icons.Filled.Add, contentDescription = s.add, tint = fc.navyDeep)
            }
        }
    ) { pad ->
        if (state.savingsGoals.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background).padding(16.dp)) {
                EmptyStateCard(
                    icon = Icons.Filled.Savings,
                    title = if (isBn) "কোনো সঞ্চয় লক্ষ্য নেই" else "No savings goals yet",
                    subtitle = if (isBn) "সঞ্চয়ের জমা/উত্তোলন সাধারণ খরচ হিসেবে ডাবল-কাউন্ট হয় না।" else "Savings transfers are kept separate from ordinary expenses to prevent double-counting.",
                    actionLabel = if (isBn) "লক্ষ্য তৈরি করুন" else "Create Goal",
                    onAction = { showAddGoal = true }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.savingsGoals, key = { it.id }) { goal ->
                    val cur = state.currenciesByCode[goal.currencyCode] ?: baseCur
                    val pct = if (goal.targetMinor > 0L) (goal.currentMinor.toDouble() / goal.targetMinor.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
                    val fmt = { m: Long -> Money.format(m, cur.symbol, cur.decimalDigits, state.settings.useBengaliDigits) }

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, if (goal.isCompleted) fc.income else GoldAccent.copy(alpha = 0.45f))
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(goal.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${(pct * 100).toInt()}%", fontWeight = FontWeight.ExtraBold, color = if (goal.isCompleted) fc.income else GoldDeep)
                            }
                            LinearProgressIndicator(
                                progress = { pct },
                                modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)),
                                color = if (goal.isCompleted) fc.income else GoldAccent,
                                trackColor = fc.goldContainer
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${fmt(goal.currentMinor)}", fontWeight = FontWeight.Bold)
                                Text("${if (isBn) "লক্ষ্য" else "Target"}: ${fmt(goal.targetMinor)}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { moveTarget = goal to true }, modifier = Modifier.weight(1f)) {
                                    Text(if (isBn) "জমা দিন" else "Deposit")
                                }
                                OutlinedButton(onClick = { moveTarget = goal to false }, modifier = Modifier.weight(1f)) {
                                    Text(if (isBn) "উত্তোলন" else "Withdraw")
                                }
                                IconButton(onClick = { deleteTarget = goal }) {
                                    Icon(Icons.Filled.Delete, contentDescription = s.delete, tint = fc.expense)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddGoal) {
        var name by remember { mutableStateOf("") }
        var targetText by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddGoal = false },
            title = { Text(if (isBn) "নতুন সঞ্চয় লক্ষ্য" else "New Savings Goal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(if (isBn) "লক্ষ্যের নাম" else "Goal Name") }, singleLine = true)
                    OutlinedTextField(value = targetText, onValueChange = { targetText = it }, label = { Text("${if (isBn) "লক্ষ্য পরিমাণ" else "Target"} (${baseCur.symbol})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(s.description) }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val minor = Money.parseToMinor(targetText, baseCur.decimalDigits) ?: return@Button
                    if (name.isBlank() || minor <= 0L) return@Button
                    scope.launch {
                        vm.repo.saveSavingsGoal(SavingsGoalEntity(name = name.trim(), targetMinor = minor, currencyCode = baseCur.code, startDateMs = System.currentTimeMillis(), note = note.trim()))
                        vm.showToast(if (isBn) "লক্ষ্য তৈরি হয়েছে" else "Savings goal created")
                        showAddGoal = false
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showAddGoal = false }) { Text(s.cancel) } }
        )
    }

    moveTarget?.let { (goal, isDeposit) ->
        val cur = state.currenciesByCode[goal.currencyCode] ?: baseCur
        var amtText by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { moveTarget = null },
            title = { Text("${if (isDeposit) (if (isBn) "জমা দিন" else "Deposit") else (if (isBn) "উত্তোলন" else "Withdraw")} • ${goal.name}") },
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
                        vm.repo.recordSavingsMovement(goal.id, isDeposit, minor, System.currentTimeMillis(), note, state.settings.baseCurrency)
                        vm.showToast(if (isBn) "সঞ্চয় আপডেট হয়েছে" else "Savings updated")
                        moveTarget = null
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { moveTarget = null }) { Text(s.cancel) } }
        )
    }

    deleteTarget?.let { g ->
        ConfirmDeleteDialog(
            title = s.delete,
            message = s.confirmDelete,
            onConfirm = { scope.launch { vm.repo.deleteSavingsGoal(g.id) }; deleteTarget = null },
            onDismiss = { deleteTarget = null }
        )
    }
}
