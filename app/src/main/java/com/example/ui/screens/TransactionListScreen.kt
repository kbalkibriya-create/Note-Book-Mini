package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.DateUtil
import com.example.core.Money
import com.example.data.db.TxType
import com.example.domain.AccountingEngine
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NoteBookTopBar
import com.example.ui.components.TransactionRowCard
import com.example.ui.i18n.LocalStrings
import com.example.ui.navigation.Routes
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState

@Composable
fun TransactionListScreen(
    type: String,
    state: AppUiState,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val isBn = s.isBn
    val isIncome = type == TxType.INCOME

    var query by remember { mutableStateOf("") }
    var dateFilter by remember { mutableStateOf("MONTH") } // ALL, TODAY, WEEK, MONTH, PREV

    val filtered = remember(state.transactions, type, query, dateFilter) {
        val now = DateUtil.nowMs()
        val (curY, curM) = DateUtil.currentYearMonth()
        val (prevY, prevM) = DateUtil.prevMonth(curY, curM)
        val q = query.trim().lowercase()

        state.transactions.filter { tx ->
            if (tx.type != type) return@filter false
            val matchesDate = when (dateFilter) {
                "TODAY" -> tx.dateMs in DateUtil.startOfDayMs(now)..DateUtil.endOfDayMs(now)
                "WEEK" -> tx.dateMs >= DateUtil.startOfDayMs(now - 6 * DateUtil.DAY_MS)
                "MONTH" -> tx.dateMs in DateUtil.monthStartMs(curY, curM)..DateUtil.monthEndMs(curY, curM)
                "PREV" -> tx.dateMs in DateUtil.monthStartMs(prevY, prevM)..DateUtil.monthEndMs(prevY, prevM)
                else -> true
            }
            if (!matchesDate) return@filter false
            if (q.isEmpty()) true
            else tx.title.lowercase().contains(q) ||
                tx.categoryNameSnapshot.lowercase().contains(q) ||
                tx.description.lowercase().contains(q) ||
                tx.tags.lowercase().contains(q)
        }
    }

    val totalMinor = remember(filtered, state.settings.baseCurrency, state.currenciesByCode) {
        filtered.fold(0L) { acc, tx ->
            val b = AccountingEngine.resolveBaseMinor(tx, state.settings.baseCurrency, state.currenciesByCode)
            if (b != null) Money.safeAdd(acc, b) else acc
        }
    }

    Scaffold(
        topBar = {
            NoteBookTopBar(title = if (isIncome) s.incomeTitle else s.expenseTitle, onBack = onBack)
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onNavigate(if (isIncome) Routes.ADD_INCOME else Routes.ADD_EXPENSE) },
                containerColor = if (isIncome) fc.income else fc.expense,
                contentColor = androidx.compose.ui.graphics.Color.White
            ) { Icon(Icons.Filled.Add, contentDescription = s.add) }
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .background(MaterialTheme.colorScheme.background)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(s.search) },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val chips = listOf(
                        "TODAY" to if (isBn) "আজ" else "Today",
                        "WEEK" to if (isBn) "এই সপ্তাহ" else "Week",
                        "MONTH" to if (isBn) "এই মাস" else "This Month",
                        "PREV" to if (isBn) "গত মাস" else "Last Month",
                        "ALL" to s.all
                    )
                    items(chips) { (key, label) ->
                        FilterChip(selected = dateFilter == key, onClick = { dateFilter = key }, label = { Text(label) })
                    }
                }
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (isIncome) fc.incomeContainer else fc.expenseContainer
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${filtered.size} ${if (isBn) "টি এন্ট্রি" else "entries"}", style = MaterialTheme.typography.labelLarge)
                        Text(
                            Money.format(totalMinor, state.baseCurrencyEntity.symbol, state.baseCurrencyEntity.decimalDigits, state.settings.useBengaliDigits),
                            fontWeight = FontWeight.Bold,
                            color = if (isIncome) fc.income else fc.expense
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Filled.ReceiptLong,
                    title = s.noTransactionsTitle,
                    subtitle = s.noTransactionsDesc,
                    actionLabel = if (isIncome) s.addIncome else s.addExpense,
                    onAction = { onNavigate(if (isIncome) Routes.ADD_INCOME else Routes.ADD_EXPENSE) },
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { tx ->
                        TransactionRowCard(
                            tx = tx,
                            currency = state.currenciesByCode[tx.currencyCode],
                            useBengaliDigits = state.settings.useBengaliDigits,
                            isBengali = isBn,
                            onClick = { onNavigate(Routes.txDetail(tx.id)) }
                        )
                    }
                }
            }
        }
    }
}
