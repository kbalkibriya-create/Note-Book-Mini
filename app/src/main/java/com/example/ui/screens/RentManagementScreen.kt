package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.DateUtil
import com.example.core.Money
import com.example.data.db.RentRecordEntity
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
import kotlinx.coroutines.launch

@Composable
fun RentManagementScreen(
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
    var payTarget by remember { mutableStateOf<RentRecordEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<RentRecordEntity?>(null) }
    var filterMode by remember { mutableStateOf("ALL") } // ALL, UNPAID, PAID

    val list = remember(state.rentRecords, filterMode) {
        state.rentRecords.filter {
            when (filterMode) {
                "PAID" -> it.isPaid
                "UNPAID" -> !it.isPaid
                else -> true
            }
        }
    }

    Scaffold(
        topBar = { NoteBookTopBar(title = s.rentTitle, onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("rent_add_fab")
            ) { Icon(Icons.Filled.Add, contentDescription = s.add, tint = Color.White) }
        }
    ) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background)) {
            Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = filterMode == "ALL", onClick = { filterMode = "ALL" }, label = { Text(s.all) })
                FilterChip(selected = filterMode == "UNPAID", onClick = { filterMode = "UNPAID" }, label = { Text(s.unpaid) })
                FilterChip(selected = filterMode == "PAID", onClick = { filterMode = "PAID" }, label = { Text(s.paid) })
            }

            if (list.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Filled.Home,
                    title = if (isBn) "কোনো বাসা ভাড়ার রেকর্ড নেই" else "No rent records yet",
                    subtitle = if (isBn) "নতুন বাড়ি/ফ্ল্যাটের মাসিক ভাড়া যোগ করুন। পরিশোধ না করা পর্যন্ত তা স্বয়ংক্রিয়ভাবে পরিশোধিত হবে না।" else "Add a property or monthly rent record. Rent is never marked paid without a recorded payment.",
                    actionLabel = s.addRent,
                    onAction = { showAddDialog = true },
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(list, key = { it.id }) { rec ->
                        val cur = state.currenciesByCode[rec.currencyCode] ?: baseCur
                        val totalDue = Money.safeAdd(rec.monthlyRentMinor, rec.previousDueMinor)
                        val paidSum = Money.safeAdd(rec.paidMinor, rec.advanceAppliedMinor)
                        val remaining = Money.safeSubtract(totalDue, paidSum).coerceAtLeast(0L)
                        val statusColor = when {
                            rec.isPaid || remaining == 0L -> fc.income
                            paidSum > 0L -> fc.warning
                            else -> fc.expense
                        }
                        val statusText = when {
                            rec.isPaid || remaining == 0L -> s.paid
                            paidSum > 0L -> s.partial
                            else -> s.unpaid
                        }
                        val fmt = { m: Long -> Money.format(m, cur.symbol, cur.decimalDigits, state.settings.useBengaliDigits) }

                        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(rec.propertyName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("${rec.billingMonth}${if (rec.landlordName.isNotBlank()) " • ${rec.landlordName}" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    AssistChip(
                                        onClick = {},
                                        label = { Text(statusText, color = statusColor, fontWeight = FontWeight.Bold) }
                                    )
                                }
                                HorizontalDivider()
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(if (isBn) "মাসিক ভাড়া" else "Monthly Rent", style = MaterialTheme.typography.bodySmall)
                                    Text(fmt(rec.monthlyRentMinor), fontWeight = FontWeight.SemiBold)
                                }
                                if (rec.previousDueMinor > 0L) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(if (isBn) "পূর্বের বকেয়া" else "Previous Due", style = MaterialTheme.typography.bodySmall)
                                        Text(fmt(rec.previousDueMinor), color = fc.expense)
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(if (isBn) "পরিশোধিত / অগ্রিম" else "Paid / Advance", style = MaterialTheme.typography.bodySmall)
                                    Text(fmt(paidSum), color = fc.income)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(s.due, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                    Text(fmt(remaining), color = statusColor, fontWeight = FontWeight.ExtraBold)
                                }
                                Text("${if (isBn) "শেষ তারিখ" else "Due Date"}: ${DateUtil.formatDate(rec.dueDateMs, state.settings.dateFormat, isBn)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (remaining > 0L) {
                                        Button(onClick = { payTarget = rec }, modifier = Modifier.weight(1f)) {
                                            Icon(Icons.Filled.Payments, null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(s.recordPayment)
                                        }
                                    }
                                    IconButton(onClick = { deleteTarget = rec }) {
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
        var property by remember { mutableStateOf("") }
        var landlord by remember { mutableStateOf("") }
        var rentText by remember { mutableStateOf("") }
        var prevDueText by remember { mutableStateOf("0") }
        val (cy, cm) = DateUtil.currentYearMonth()
        var monthKey by remember { mutableStateOf(DateUtil.yearMonthKey(cy, cm)) }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(s.addRent, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = property, onValueChange = { property = it }, label = { Text(if (isBn) "বাড়ি / ফ্ল্যাটের নাম" else "Property Name") }, singleLine = true)
                    OutlinedTextField(value = landlord, onValueChange = { landlord = it }, label = { Text(if (isBn) "বাড়িওয়ালার নাম" else "Landlord Name") }, singleLine = true)
                    OutlinedTextField(value = monthKey, onValueChange = { monthKey = it }, label = { Text(if (isBn) "মাস (YYYY-MM)" else "Month (YYYY-MM)") }, singleLine = true)
                    OutlinedTextField(value = rentText, onValueChange = { rentText = it }, label = { Text("${if (isBn) "মাসিক ভাড়া" else "Monthly Rent"} (${baseCur.symbol})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = prevDueText, onValueChange = { prevDueText = it }, label = { Text(if (isBn) "পূর্বের বকেয়া" else "Previous Due") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(s.description) }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val rentMinor = Money.parseToMinor(rentText, baseCur.decimalDigits) ?: return@Button
                    val dueMinor = Money.parseToMinor(prevDueText, baseCur.decimalDigits) ?: 0L
                    if (property.isBlank() || rentMinor <= 0L) return@Button
                    scope.launch {
                        vm.repo.addRentRecord(
                            RentRecordEntity(
                                propertyName = property.trim(),
                                landlordName = landlord.trim(),
                                billingMonth = monthKey.trim(),
                                monthlyRentMinor = rentMinor,
                                previousDueMinor = dueMinor,
                                currencyCode = baseCur.code,
                                dueDateMs = System.currentTimeMillis() + 5 * DateUtil.DAY_MS,
                                notes = notes.trim()
                            )
                        )
                        vm.showToast(if (isBn) "ভাড়া রেকর্ড যোগ হয়েছে" else "Rent record added")
                        showAddDialog = false
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text(s.cancel) } }
        )
    }

    payTarget?.let { rec ->
        val cur = state.currenciesByCode[rec.currencyCode] ?: baseCur
        val rem = Money.safeSubtract(
            Money.safeAdd(rec.monthlyRentMinor, rec.previousDueMinor),
            Money.safeAdd(rec.paidMinor, rec.advanceAppliedMinor)
        ).coerceAtLeast(0L)
        var amtText by remember { mutableStateOf(Money.formatInputString(rem, cur.decimalDigits)) }
        var isAdvance by remember { mutableStateOf(false) }
        var method by remember { mutableStateOf("Cash") }
        var note by remember { mutableStateOf("") }
        var receiptPath by remember { mutableStateOf<String?>(null) }

        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) scope.launch { receiptPath = vm.storage.importAndCompressUri(uri)?.filePath }
        }

        AlertDialog(
            onDismissRequest = { payTarget = null },
            title = { Text("${s.recordPayment}: ${rec.propertyName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amtText, onValueChange = { amtText = it }, label = { Text("${s.amount} (${cur.symbol})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isAdvance, onCheckedChange = { isAdvance = it })
                        Text(if (isBn) "অগ্রিম ভাড়া হিসেবে" else "Mark as Advance Rent")
                    }
                    OutlinedTextField(value = method, onValueChange = { method = it }, label = { Text(s.paymentMethod) }, singleLine = true)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(s.description) }, singleLine = true)
                    OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Icon(Icons.Filled.AttachFile, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (receiptPath == null) (if (isBn) "রসিদ ছবি যোগ করুন" else "Attach Receipt") else (if (isBn) "ছবি যুক্ত হয়েছে ✓" else "Receipt Attached ✓"))
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val minor = Money.parseToMinor(amtText, cur.decimalDigits) ?: return@Button
                    if (minor <= 0L) return@Button
                    scope.launch {
                        vm.repo.recordRentPayment(rec.id, minor, System.currentTimeMillis(), isAdvance, method, note, state.settings.baseCurrency, receiptPath)
                        vm.showToast(if (isBn) "ভাড়া পরিশোধ সংরক্ষিত" else "Rent payment recorded")
                        payTarget = null
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { payTarget = null }) { Text(s.cancel) } }
        )
    }

    deleteTarget?.let { rec ->
        ConfirmDeleteDialog(
            title = s.delete,
            message = s.confirmDelete,
            onConfirm = { scope.launch { vm.repo.deleteRentRecord(rec.id) }; deleteTarget = null },
            onDismiss = { deleteTarget = null }
        )
    }
}
