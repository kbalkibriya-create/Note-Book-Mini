package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.Money
import com.example.data.db.TxType
import com.example.ui.components.NoteBookTopBar
import com.example.ui.components.TransactionRowCard
import com.example.ui.i18n.LocalStrings
import com.example.ui.navigation.Routes
import com.example.ui.vm.AppUiState

@Composable
fun SearchScreen(
    state: AppUiState,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val isBn = s.isBn
    val bnDigits = state.settings.useBengaliDigits

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") } // ALL, INCOME, EXPENSE, PAID, UNPAID

    val q = query.trim().lowercase()
    val txResults = remember(state.transactions, q, filter) {
        state.transactions.filter { tx ->
            if (filter == "INCOME" && tx.type != TxType.INCOME) return@filter false
            if (filter == "EXPENSE" && tx.type != TxType.EXPENSE) return@filter false
            if (filter == "PAID" || filter == "UNPAID") return@filter false
            if (q.isEmpty()) true
            else tx.title.lowercase().contains(q) ||
                tx.description.lowercase().contains(q) ||
                tx.categoryNameSnapshot.lowercase().contains(q) ||
                tx.currencyCode.lowercase().contains(q) ||
                tx.tags.lowercase().contains(q) ||
                tx.amountMinor.toString().contains(q)
        }
    }
    val rentResults = remember(state.rentRecords, q, filter) {
        if (filter == "INCOME" || filter == "EXPENSE") emptyList()
        else state.rentRecords.filter { r ->
            if (filter == "PAID" && !r.isPaid) return@filter false
            if (filter == "UNPAID" && r.isPaid) return@filter false
            q.isEmpty() || r.propertyName.lowercase().contains(q) || r.landlordName.lowercase().contains(q) || r.billingMonth.contains(q)
        }
    }
    val billResults = remember(state.bills, q, filter) {
        if (filter == "INCOME" || filter == "EXPENSE") emptyList()
        else state.bills.filter { b ->
            if (filter == "PAID" && !b.isPaid) return@filter false
            if (filter == "UNPAID" && b.isPaid) return@filter false
            q.isEmpty() || b.billName.lowercase().contains(q) || b.providerName.lowercase().contains(q) || b.billType.lowercase().contains(q)
        }
    }
    val noteResults = remember(state.notes, q, filter) {
        if (filter != "ALL") emptyList()
        else state.notes.filter { !it.isDeleted && (q.isEmpty() || it.title.lowercase().contains(q) || it.content.lowercase().contains(q)) }
    }

    Scaffold(topBar = { NoteBookTopBar(title = s.searchTitle, onBack = onBack) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(s.search) },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val chips = listOf("ALL" to s.all, "INCOME" to s.addIncome, "EXPENSE" to s.addExpense, "PAID" to s.paid, "UNPAID" to s.unpaid)
                    items(chips) { (k, lbl) ->
                        FilterChip(selected = filter == k, onClick = { filter = k }, label = { Text(lbl) })
                    }
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (txResults.isNotEmpty()) {
                    item { Text("${s.recentTransactions} (${txResults.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                    items(txResults.take(25), key = { "tx_${it.id}" }) { tx ->
                        TransactionRowCard(
                            tx = tx,
                            currency = state.currenciesByCode[tx.currencyCode],
                            useBengaliDigits = bnDigits,
                            isBengali = isBn,
                            onClick = { onNavigate(Routes.txDetail(tx.id)) }
                        )
                    }
                }
                if (rentResults.isNotEmpty()) {
                    item { Text("${s.rentTitle} (${rentResults.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                    items(rentResults, key = { "r_${it.id}" }) { r ->
                        Card(Modifier.fillMaxWidth().clickable { onNavigate(Routes.RENT) }, shape = RoundedCornerShape(12.dp)) {
                            Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${r.propertyName} (${r.billingMonth})", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Text(if (r.isPaid) s.paid else s.unpaid)
                            }
                        }
                    }
                }
                if (billResults.isNotEmpty()) {
                    item { Text("${s.billsTitle} (${billResults.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                    items(billResults, key = { "b_${it.id}" }) { b ->
                        val cur = state.currenciesByCode[b.currencyCode] ?: state.baseCurrencyEntity
                        Card(Modifier.fillMaxWidth().clickable { onNavigate(Routes.BILLS) }, shape = RoundedCornerShape(12.dp)) {
                            Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${b.billName} (${b.billingMonth})", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Text(Money.format(b.amountMinor, cur.symbol, cur.decimalDigits, bnDigits))
                            }
                        }
                    }
                }
                if (noteResults.isNotEmpty()) {
                    item { Text("${s.notebookTitle} (${noteResults.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                    items(noteResults, key = { "n_${it.id}" }) { n ->
                        Card(Modifier.fillMaxWidth().clickable { onNavigate(Routes.NOTEBOOK) }, shape = RoundedCornerShape(12.dp)) {
                            Column(Modifier.padding(14.dp)) {
                                Text(n.title, fontWeight = FontWeight.Bold)
                                Text(if (n.isLocked) "••••" else n.content.take(80), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
