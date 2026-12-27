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
import com.example.data.db.MarketItemEntity
import com.example.data.db.MarketRecordEntity
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
import kotlinx.coroutines.launch

@Composable
fun MarketManagementScreen(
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
    var deleteTarget by remember { mutableStateOf<MarketRecordEntity?>(null) }

    Scaffold(
        topBar = { NoteBookTopBar(title = s.marketTitle, onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }, containerColor = Color(0xFFE65100)) {
                Icon(Icons.Filled.Add, contentDescription = s.add, tint = Color.White)
            }
        }
    ) { pad ->
        if (state.marketRecords.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background).padding(16.dp)) {
                EmptyStateCard(
                    icon = Icons.Filled.ShoppingCart,
                    title = if (isBn) "কোনো বাজারের হিসাব নেই" else "No market records yet",
                    subtitle = if (isBn) "পণ্য, পরিমাণ (kg/g/L/pcs), একক দাম এবং মোট হিসাব সহ বাজার তালিকা যোগ করুন।" else "Create shopping lists with kg, g, L, pieces, exact item totals, and auto-sync to expenses.",
                    actionLabel = s.addMarket,
                    onAction = { showAddDialog = true }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.marketRecords, key = { it.id }) { rec ->
                    val itemsFor = state.marketItems.filter { it.marketRecordId == rec.id }
                    val cur = state.currenciesByCode[rec.currencyCode] ?: baseCur
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(rec.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${DateUtil.formatDate(rec.shoppingDateMs, state.settings.dateFormat, isBn)}${if (rec.shopName.isNotBlank()) " • ${rec.shopName}" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    Money.format(rec.totalMinor, cur.symbol, cur.decimalDigits, state.settings.useBengaliDigits),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = fc.expense,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            if (itemsFor.isNotEmpty()) {
                                HorizontalDivider()
                                itemsFor.forEach { it ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${it.productName} (${it.quantityDecimal} ${it.unit})", style = MaterialTheme.typography.bodySmall)
                                        Text(Money.format(it.totalPriceMinor, cur.symbol, cur.decimalDigits, state.settings.useBengaliDigits), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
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

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var shop by remember { mutableStateOf("") }
        var prodName by remember { mutableStateOf("") }
        var qty by remember { mutableStateOf("1") }
        var unit by remember { mutableStateOf("kg") }
        var unitPrice by remember { mutableStateOf("") }
        val draftItems = remember { mutableStateListOf<MarketItemEntity>() }
        val units = listOf("kg", "g", "L", "ml", "pcs", "dozen", "pack")
        val draftTotal = draftItems.fold(0L) { acc, i -> Money.safeAdd(acc, i.totalPriceMinor) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(s.addMarket, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(if (isBn) "বাজারের শিরোনাম" else "List Title") }, singleLine = true)
                    OutlinedTextField(value = shop, onValueChange = { shop = it }, label = { Text(if (isBn) "দোকানের নাম" else "Shop Name") }, singleLine = true)
                    HorizontalDivider()
                    OutlinedTextField(value = prodName, onValueChange = { prodName = it }, label = { Text(if (isBn) "পণ্যের নাম" else "Product") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text(if (isBn) "পরিমাণ" else "Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text(if (isBn) "একক" else "Unit") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = unitPrice, onValueChange = { unitPrice = it }, label = { Text(if (isBn) "দর" else "Price") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1.2f), singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        units.take(5).forEach { u ->
                            AssistChip(onClick = { unit = u }, label = { Text(u, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    FilledTonalButton(
                        onClick = {
                            val up = Money.parseToMinor(unitPrice, baseCur.decimalDigits) ?: return@FilledTonalButton
                            val itemTot = Money.multiplyQuantity(up, qty, baseCur.decimalDigits)
                            if (prodName.isNotBlank() && itemTot > 0L) {
                                draftItems.add(MarketItemEntity(marketRecordId = 0L, productName = prodName.trim(), quantityDecimal = qty.trim(), unit = unit.trim(), unitPriceMinor = up, totalPriceMinor = itemTot))
                                prodName = ""; qty = "1"; unitPrice = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "তালিকায় পণ্য যোগ করুন" else "Add Item to List")
                    }
                    if (draftItems.isNotEmpty()) {
                        Text("${if (isBn) "মোট" else "Total"}: ${Money.format(draftTotal, baseCur.symbol, baseCur.decimalDigits, state.settings.useBengaliDigits)} (${draftItems.size})", fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (draftItems.isEmpty()) return@Button
                    scope.launch {
                        vm.repo.saveMarketRecord(
                            record = MarketRecordEntity(
                                title = title.ifBlank { if (isBn) "দৈনিক বাজার" else "Daily Market" },
                                shopName = shop.trim(),
                                currencyCode = baseCur.code,
                                shoppingDateMs = System.currentTimeMillis()
                            ),
                            items = draftItems.toList(),
                            baseCurrency = state.settings.baseCurrency,
                            recordAsExpense = true
                        )
                        vm.showToast(if (isBn) "বাজারের হিসাব সংরক্ষিত" else "Market list saved")
                        showAddDialog = false
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text(s.cancel) } }
        )
    }

    deleteTarget?.let { r ->
        ConfirmDeleteDialog(
            title = s.delete,
            message = s.confirmDelete,
            onConfirm = { scope.launch { vm.repo.deleteMarketRecord(r) }; deleteTarget = null },
            onDismiss = { deleteTarget = null }
        )
    }
}
