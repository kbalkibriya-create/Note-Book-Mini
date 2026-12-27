package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.DateUtil
import com.example.core.Money
import com.example.data.db.BillEntity
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
import kotlinx.coroutines.launch

@Composable
fun BillManagementScreen(
    state: AppUiState,
    vm: AppViewModel,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val isBn = s.isBn
    val scope = rememberCoroutineScope()
    val baseCur = state.baseCurrencyEntity

    var showAddDialog by remember { mutableStateOf(false) }
    var payTarget by remember { mutableStateOf<BillEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<BillEntity?>(null) }

    Scaffold(
        topBar = {
            NoteBookTopBar(
                title = s.billsTitle,
                onBack = onBack,
                actions = {
                    IconButton(onClick = {
                        val (cy, cm) = DateUtil.currentYearMonth()
                        val key = DateUtil.yearMonthKey(cy, cm)
                        scope.launch {
                            val count = vm.repo.generateRecurringBillsForMonth(key)
                            vm.showToast(if (isBn) "$count টি পুনরাবৃত্ত বিল তৈরি হয়েছে" else "Generated $count recurring bill(s)")
                        }
                    }) {
                        Icon(Icons.Filled.Autorenew, contentDescription = "Generate recurring bills")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }, containerColor = MaterialTheme.colorScheme.primary) {
                Icon(Icons.Filled.Add, contentDescription = s.add, tint = Color.White)
            }
        }
    ) { pad ->
        if (state.bills.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background).padding(16.dp)) {
                EmptyStateCard(
                    icon = Icons.Filled.ReceiptLong,
                    title = if (isBn) "কোনো বিল যোগ করা হয়নি" else "No bills recorded",
                    subtitle = if (isBn) "বিদ্যুৎ, গ্যাস, পানি, ইন্টারনেট, মোবাইল বা অন্যান্য মাসিক বিল যোগ করুন।" else "Track electricity, gas, water, internet, mobile, TV, and maintenance bills without duplicates.",
                    actionLabel = s.addBill,
                    onAction = { showAddDialog = true }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.bills, key = { it.id }) { bill ->
                    val cur = state.currenciesByCode[bill.currencyCode] ?: baseCur
                    val rem = Money.safeSubtract(bill.amountMinor, bill.paidMinor).coerceAtLeast(0L)
                    val color = if (bill.isPaid) fc.income else fc.expense
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(bill.billName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${bill.billType} • ${bill.billingMonth}${if (bill.providerName.isNotBlank()) " • ${bill.providerName}" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    Money.format(bill.amountMinor, cur.symbol, cur.decimalDigits, state.settings.useBengaliDigits),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = color,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${if (bill.isPaid) s.paid else "${s.due}: ${Money.format(rem, cur.symbol, cur.decimalDigits, state.settings.useBengaliDigits)}"}${if (bill.isRecurring) " • ↻" else ""}",
                                    color = color,
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Row {
                                    if (!bill.isPaid) {
                                        TextButton(onClick = { payTarget = bill }) { Text(s.recordPayment) }
                                    }
                                    IconButton(onClick = { deleteTarget = bill }) {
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
        val types = listOf("Electricity", "Gas", "Water", "Internet", "Mobile", "TV/Cable", "Maintenance", "Other")
        var selectedType by remember { mutableStateOf("Electricity") }
        var billName by remember { mutableStateOf("") }
        var provider by remember { mutableStateOf("") }
        var amountText by remember { mutableStateOf("") }
        val (cy, cm) = DateUtil.currentYearMonth()
        var monthKey by remember { mutableStateOf(DateUtil.yearMonthKey(cy, cm)) }
        var isRecurring by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(s.addBill, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(types) { t ->
                            FilterChip(selected = selectedType == t, onClick = { selectedType = t }, label = { Text(t) })
                        }
                    }
                    OutlinedTextField(value = billName, onValueChange = { billName = it }, label = { Text(s.title) }, singleLine = true)
                    OutlinedTextField(value = provider, onValueChange = { provider = it }, label = { Text(if (isBn) "প্রতিষ্ঠান (DESCO/Titas...)" else "Provider") }, singleLine = true)
                    OutlinedTextField(value = monthKey, onValueChange = { monthKey = it }, label = { Text("YYYY-MM") }, singleLine = true)
                    OutlinedTextField(value = amountText, onValueChange = { amountText = it }, label = { Text("${s.amount} (${baseCur.symbol})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isRecurring, onCheckedChange = { isRecurring = it })
                        Text(if (isBn) "প্রতি মাসে পুনরাবৃত্ত" else "Recurring Monthly")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val minor = Money.parseToMinor(amountText, baseCur.decimalDigits) ?: return@Button
                    if (minor <= 0L) return@Button
                    scope.launch {
                        val id = vm.repo.addBill(
                            BillEntity(
                                billName = billName.ifBlank { "$selectedType Bill" },
                                billType = selectedType,
                                providerName = provider.trim(),
                                billingMonth = monthKey.trim(),
                                amountMinor = minor,
                                currencyCode = baseCur.code,
                                dueDateMs = System.currentTimeMillis() + 7 * DateUtil.DAY_MS,
                                isRecurring = isRecurring
                            )
                        )
                        if (id == -1L) {
                            vm.showToast(if (isBn) "এই মাসের একই বিল আগেই আছে!" else "Duplicate bill for this month prevented!")
                        } else {
                            vm.showToast(if (isBn) "বিল সংরক্ষিত হয়েছে" else "Bill added")
                            showAddDialog = false
                        }
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text(s.cancel) } }
        )
    }

    payTarget?.let { bill ->
        val cur = state.currenciesByCode[bill.currencyCode] ?: baseCur
        val rem = Money.safeSubtract(bill.amountMinor, bill.paidMinor).coerceAtLeast(0L)
        var amtText by remember { mutableStateOf(Money.formatInputString(rem, cur.decimalDigits)) }
        var method by remember { mutableStateOf("Cash") }
        AlertDialog(
            onDismissRequest = { payTarget = null },
            title = { Text("${s.recordPayment}: ${bill.billName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amtText, onValueChange = { amtText = it }, label = { Text("${s.amount} (${cur.symbol})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = method, onValueChange = { method = it }, label = { Text(s.paymentMethod) }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val minor = Money.parseToMinor(amtText, cur.decimalDigits) ?: return@Button
                    if (minor <= 0L) return@Button
                    scope.launch {
                        vm.repo.recordBillPayment(bill.id, minor, System.currentTimeMillis(), method, "", state.settings.baseCurrency)
                        vm.showToast(if (isBn) "বিল পরিশোধ সংরক্ষিত" else "Bill payment recorded")
                        payTarget = null
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { payTarget = null }) { Text(s.cancel) } }
        )
    }

    deleteTarget?.let { b ->
        ConfirmDeleteDialog(
            title = s.delete,
            message = s.confirmDelete,
            onConfirm = { scope.launch { vm.repo.deleteBill(b.id) }; deleteTarget = null },
            onDismiss = { deleteTarget = null }
        )
    }
}
