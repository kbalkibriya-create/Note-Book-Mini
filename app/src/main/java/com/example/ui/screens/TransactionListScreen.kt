package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.DateUtil
import com.example.core.Money
import com.example.data.db.TransactionEntity
import com.example.data.db.TxType
import com.example.domain.AccountingEngine
import com.example.ui.components.DatePickerDialogSimple
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.NoteBookTopBar
import com.example.ui.components.TransactionRowCard
import com.example.ui.i18n.LocalStrings
import com.example.ui.navigation.Routes
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState

@Composable
fun TransactionListScreen(
    type: String,
    state: AppUiState,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
    initialDateFilter: String = "MONTH",
    onDeleteTx: ((Long) -> Unit)? = null
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val isBn = s.isBn
    val isIncome = type == TxType.INCOME

    val (curY, curM) = remember { DateUtil.currentYearMonth() }
    val (prevY, prevM) = remember(curY, curM) { DateUtil.prevMonth(curY, curM) }
    val (nextY, nextM) = remember(curY, curM) { DateUtil.nextMonth(curY, curM) }

    var query by remember { mutableStateOf("") }
    var dateFilter by remember(initialDateFilter) { mutableStateOf(initialDateFilter) } // ALL, TODAY, WEEK, PREV, MONTH, UPCOMING, CUSTOM
    var customStartMs by remember { mutableStateOf(DateUtil.monthStartMs(curY, curM)) }
    var customEndMs by remember { mutableStateOf(DateUtil.nowMs()) }
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }

    var selectedCategory by remember { mutableStateOf("ALL") }
    var sortBy by remember { mutableStateOf("NEWEST") } // NEWEST, OLDEST, AMT_DESC, AMT_ASC
    var longPressedTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var confirmingDeleteTx by remember { mutableStateOf<TransactionEntity?>(null) }

    val availableCategories = remember(state.transactions, type) {
        state.transactions
            .asSequence()
            .filter { it.type == type && it.categoryNameSnapshot.isNotBlank() }
            .map { it.categoryNameSnapshot.trim() }
            .distinct()
            .sorted()
            .toList()
    }

    // Target default date when clicking "+" FAB inside Previous / Current / Upcoming month
    val targetAddDateMs = remember(dateFilter, prevY, prevM, nextY, nextM) {
        when (dateFilter) {
            "PREV" -> DateUtil.monthStartMs(prevY, prevM) + DateUtil.DAY_MS * 14
            "UPCOMING" -> DateUtil.monthStartMs(nextY, nextM) + DateUtil.DAY_MS
            else -> System.currentTimeMillis()
        }
    }

    val filtered = remember(
        state.transactions, type, query, dateFilter, customStartMs, customEndMs,
        selectedCategory, sortBy, state.settings.baseCurrency, state.currenciesByCode
    ) {
        val now = DateUtil.nowMs()
        val q = query.trim().lowercase()
        val cStart = DateUtil.startOfDayMs(minOf(customStartMs, customEndMs))
        val cEnd = DateUtil.endOfDayMs(maxOf(customStartMs, customEndMs))

        val base = state.transactions.filter { tx ->
            if (tx.type != type) return@filter false
            val matchesDate = when (dateFilter) {
                "TODAY" -> tx.dateMs in DateUtil.startOfDayMs(now)..DateUtil.endOfDayMs(now)
                "WEEK" -> tx.dateMs >= DateUtil.startOfDayMs(now - 6 * DateUtil.DAY_MS)
                "PREV" -> tx.dateMs in DateUtil.monthStartMs(prevY, prevM)..DateUtil.monthEndMs(prevY, prevM)
                "MONTH" -> tx.dateMs in DateUtil.monthStartMs(curY, curM)..DateUtil.monthEndMs(curY, curM)
                "UPCOMING" -> tx.dateMs in DateUtil.monthStartMs(nextY, nextM)..DateUtil.monthEndMs(nextY, nextM)
                "CUSTOM" -> tx.dateMs in cStart..cEnd
                else -> true
            }
            if (!matchesDate) return@filter false
            if (selectedCategory != "ALL" && !tx.categoryNameSnapshot.equals(selectedCategory, ignoreCase = true)) {
                return@filter false
            }
            if (q.isEmpty()) true
            else tx.title.lowercase().contains(q) ||
                tx.categoryNameSnapshot.lowercase().contains(q) ||
                tx.description.lowercase().contains(q) ||
                tx.tags.lowercase().contains(q)
        }

        val amountValue: (TransactionEntity) -> Long = { tx ->
            AccountingEngine.resolveBaseMinor(tx, state.settings.baseCurrency, state.currenciesByCode) ?: tx.amountMinor
        }

        when (sortBy) {
            "OLDEST" -> base.sortedBy { it.dateMs }
            "AMT_DESC" -> base.sortedByDescending(amountValue)
            "AMT_ASC" -> base.sortedBy(amountValue)
            else -> base.sortedByDescending { it.dateMs }
        }
    }

    val totalMinor = remember(filtered, state.settings.baseCurrency, state.currenciesByCode) {
        filtered.fold(0L) { acc, tx ->
            val b = AccountingEngine.resolveBaseMinor(tx, state.settings.baseCurrency, state.currenciesByCode)
            if (b != null) Money.safeAdd(acc, b) else acc
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            NoteBookTopBar(title = if (isIncome) s.incomeTitle else s.expenseTitle, onBack = onBack)
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onNavigate(Routes.editTx(type, txId = 0L, dateMs = targetAddDateMs)) },
                containerColor = if (isIncome) fc.income else fc.expense,
                contentColor = Color.White,
                modifier = Modifier.testTag("tx_list_add_fab")
            ) { Icon(Icons.Filled.Add, contentDescription = s.add) }
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .background(Color.Transparent)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // iPhone-style 3-Month Segmented Switcher (Previous | Current | Upcoming)
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val monthTabs = listOf(
                            "PREV" to if (isBn) "গত মাস" else "Previous",
                            "MONTH" to if (isBn) "এই মাস" else "Current",
                            "UPCOMING" to if (isBn) "আগামী মাস" else "Upcoming"
                        )
                        monthTabs.forEach { (key, label) ->
                            val selected = dateFilter == key
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 42.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { dateFilter = key }
                                    .testTag("tx_month_seg_${key.lowercase()}"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) {
                                    if (isIncome) fc.income else fc.expense
                                } else Color.Transparent,
                                border = if (selected) BorderStroke(1.dp, GoldAccent.copy(alpha = 0.65f)) else null
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Search Bar inside frosted glass container
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(if (isBn) "নাম, খাত, ট্যাগ দিয়ে খুঁজুন..." else "Search title, category, tag...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = s.search) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(
                                    onClick = { query = "" },
                                    modifier = Modifier.testTag("tx_search_clear")
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = if (isBn) "মুছুন" else "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("tx_search_input")
                    )
                }

                // Extra Date Range Filter Chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        Icon(
                            Icons.Filled.DateRange,
                            contentDescription = if (isBn) "তারিখ সীমা" else "Date range",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    val chips = listOf(
                        "TODAY" to if (isBn) "আজ" else "Today",
                        "WEEK" to if (isBn) "৭ দিন" else "Week",
                        "CUSTOM" to if (isBn) "কাস্টম" else "Custom",
                        "ALL" to s.all
                    )
                    items(chips) { (key, label) ->
                        FilterChip(
                            selected = dateFilter == key,
                            onClick = {
                                dateFilter = key
                                if (key == "CUSTOM") showStartPicker = true
                            },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.testTag("tx_date_chip_${key.lowercase()}")
                        )
                    }
                }

                if (dateFilter == "CUSTOM") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showStartPicker = true },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("tx_custom_start_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                "${if (isBn) "শুরু" else "From"}: ${DateUtil.formatDate(customStartMs, "dd MMM", state.settings.useBengaliDigits)}",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        OutlinedButton(
                            onClick = { showEndPicker = true },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("tx_custom_end_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                "${if (isBn) "শেষ" else "To"}: ${DateUtil.formatDate(customEndMs, "dd MMM", state.settings.useBengaliDigits)}",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                // Category Chips
                if (availableCategories.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            Icon(
                                Icons.Filled.FilterList,
                                contentDescription = if (isBn) "খাত" else "Category",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        item {
                            FilterChip(
                                selected = selectedCategory == "ALL",
                                onClick = { selectedCategory = "ALL" },
                                label = { Text(if (isBn) "সব খাত" else "All Categories", maxLines = 1) },
                                modifier = Modifier.testTag("tx_cat_all")
                            )
                        }
                        items(availableCategories) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = if (selectedCategory == cat) "ALL" else cat },
                                label = { Text(cat, maxLines = 1) }
                            )
                        }
                    }
                }

                // Sort Chips (Date & Amount)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        Icon(
                            Icons.Filled.SwapVert,
                            contentDescription = if (isBn) "সাজান" else "Sort",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    val sorts = listOf(
                        "NEWEST" to if (isBn) "নতুন আগে" else "Newest",
                        "OLDEST" to if (isBn) "পুরোনো আগে" else "Oldest",
                        "AMT_DESC" to if (isBn) "বেশি টাকা" else "Amount ↓",
                        "AMT_ASC" to if (isBn) "কম টাকা" else "Amount ↑"
                    )
                    items(sorts) { (key, label) ->
                        FilterChip(
                            selected = sortBy == key,
                            onClick = { sortBy = key },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.testTag("tx_sort_${key.lowercase()}")
                        )
                    }
                }

                // Summary GlassCard
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background((if (isIncome) fc.incomeContainer else fc.expenseContainer).copy(alpha = 0.55f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "${if (state.settings.useBengaliDigits) Money.toBengaliDigits(filtered.size.toString()) else filtered.size} ${if (isBn) "টি এন্ট্রি" else "entries"}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                if (isBn) "এডিট/ডিলিট করতে চেপে ধরুন" else "Hold any item to add, edit or delete",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            Money.format(totalMinor, state.baseCurrencyEntity.symbol, state.baseCurrencyEntity.decimalDigits, state.settings.useBengaliDigits),
                            style = MaterialTheme.typography.titleMedium,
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
                    subtitle = if (dateFilter == "UPCOMING") {
                        if (isBn) "আগামী মাসের পরিকল্পিত খরচ বা আয় এখনই যোগ করুন।" else "Plan upcoming month expenses or income right here."
                    } else s.noTransactionsDesc,
                    actionLabel = if (isIncome) s.addIncome else s.addExpense,
                    onAction = { onNavigate(Routes.editTx(type, txId = 0L, dateMs = targetAddDateMs)) },
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { tx ->
                        TransactionRowCard(
                            tx = tx,
                            currency = state.currenciesByCode[tx.currencyCode],
                            useBengaliDigits = state.settings.useBengaliDigits,
                            isBengali = isBn,
                            onClick = { onNavigate(Routes.txDetail(tx.id)) },
                            onLongClick = { longPressedTx = tx }
                        )
                    }
                }
            }
        }
    }

    // iPhone-style Hold/Long-Press Action Menu
    longPressedTx?.let { tx ->
        TxHoldActionDialog(
            tx = tx,
            isBn = isBn,
            onView = {
                longPressedTx = null
                onNavigate(Routes.txDetail(tx.id))
            },
            onAddNew = {
                longPressedTx = null
                onNavigate(Routes.editTx(tx.type, txId = 0L, dateMs = tx.dateMs))
            },
            onEdit = {
                longPressedTx = null
                onNavigate(Routes.editTx(tx.type, txId = tx.id))
            },
            onDelete = {
                longPressedTx = null
                confirmingDeleteTx = tx
            },
            onDismiss = { longPressedTx = null }
        )
    }

    confirmingDeleteTx?.let { tx ->
        AlertDialog(
            onDismissRequest = { confirmingDeleteTx = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text(if (isBn) "লেনদেন মুছে ফেলবেন?" else "Delete Transaction?") },
            text = {
                Text(
                    if (isBn) "\"${tx.title.ifBlank { tx.categoryNameSnapshot }}\" স্থায়ীভাবে মুছে ফেলা হবে।"
                    else "Permanently delete \"${tx.title.ifBlank { tx.categoryNameSnapshot }}\"?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmingDeleteTx = null
                        onDeleteTx?.invoke(tx.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = fc.expense)
                ) { Text(s.delete, color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDeleteTx = null }) { Text(s.cancel) }
            }
        )
    }

    if (showStartPicker) {
        DatePickerDialogSimple(
            initialMs = customStartMs,
            onSelected = { customStartMs = it },
            onDismiss = { showStartPicker = false }
        )
    }
    if (showEndPicker) {
        DatePickerDialogSimple(
            initialMs = customEndMs,
            onSelected = { customEndMs = it },
            onDismiss = { showEndPicker = false }
        )
    }
}

@Composable
fun TxHoldActionDialog(
    tx: TransactionEntity,
    isBn: Boolean,
    onView: () -> Unit,
    onAddNew: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val fc = LocalFinanceColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        title = {
            Text(
                tx.title.ifBlank { tx.categoryNameSnapshot.ifBlank { tx.type } },
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    DateUtil.formatDate(tx.dateMs, "dd MMM yyyy", isBn),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider()
                HoldActionRow(Icons.Filled.Visibility, if (isBn) "বিস্তারিত দেখুন" else "View Details", MaterialTheme.colorScheme.primary, onView)
                HoldActionRow(Icons.Filled.Add, if (isBn) "এই মাসে নতুন যোগ করুন" else "Add New in This Month", fc.income, onAddNew)
                HoldActionRow(Icons.Filled.Edit, if (isBn) "সম্পাদনা (Edit)" else "Edit", Color(0xFF0288D1), onEdit)
                HoldActionRow(Icons.Filled.Delete, if (isBn) "মুছে ফেলুন (Delete)" else "Delete", fc.expense, onDelete)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (isBn) "বন্ধ করুন" else "Close") }
        }
    )
}

@Composable
private fun HoldActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = tint.copy(alpha = 0.10f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            Text(label, fontWeight = FontWeight.SemiBold, color = tint)
        }
    }
}
