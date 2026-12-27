package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.DateUtil
import com.example.core.Money
import com.example.data.db.TxType
import com.example.domain.AccountingEngine
import com.example.ui.components.NoteBookTopBar
import com.example.ui.components.TransactionRowCard
import com.example.ui.i18n.LocalStrings
import com.example.ui.navigation.Routes
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState
import java.util.Calendar

@Composable
fun CalendarScreen(
    state: AppUiState,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val isBn = s.isBn
    val bnDigits = state.settings.useBengaliDigits
    val baseCur = state.baseCurrencyEntity

    val todayCal = remember { Calendar.getInstance() }
    var year by remember { mutableIntStateOf(todayCal.get(Calendar.YEAR)) }
    var month by remember { mutableIntStateOf(todayCal.get(Calendar.MONTH) + 1) }
    var selectedDay by remember { mutableIntStateOf(todayCal.get(Calendar.DAY_OF_MONTH)) }

    val daysInMonth = remember(year, month) { DateUtil.daysInMonth(year, month) }
    val firstDow = remember(year, month) { DateUtil.firstDayOfWeekInMonth(year, month) }

    val selectedKey = remember(year, month, selectedDay) {
        String.format("%04d-%02d-%02d", year, month, selectedDay.coerceIn(1, daysInMonth))
    }

    val txDays = remember(state.transactions, year, month) {
        state.transactions.filter {
            val ym = DateUtil.yearMonthOf(it.dateMs)
            ym.first == year && ym.second == month
        }.groupBy { DateUtil.dateKey(it.dateMs) }
    }
    val dueBillDays = remember(state.bills, year, month) {
        state.bills.filter {
            val ym = DateUtil.yearMonthOf(it.dueDateMs)
            ym.first == year && ym.second == month && !it.isPaid
        }.map { DateUtil.dateKey(it.dueDateMs) }.toSet()
    }

    val dayTxs = txDays[selectedKey].orEmpty()
    val dayInc = dayTxs.filter { it.type == TxType.INCOME }.fold(0L) { acc, t ->
        Money.safeAdd(acc, AccountingEngine.resolveBaseMinor(t, baseCur.code, state.currenciesByCode) ?: 0L)
    }
    val dayExp = dayTxs.filter { it.type == TxType.EXPENSE }.fold(0L) { acc, t ->
        Money.safeAdd(acc, AccountingEngine.resolveBaseMinor(t, baseCur.code, state.currenciesByCode) ?: 0L)
    }

    Scaffold(topBar = { NoteBookTopBar(title = s.calendarTitle, onBack = onBack) }) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { val p = DateUtil.prevMonth(year, month); year = p.first; month = p.second; selectedDay = 1 }) { Icon(Icons.Filled.ChevronLeft, null) }
                            Text("${DateUtil.monthName(month, isBn)} $year", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { val n = DateUtil.nextMonth(year, month); year = n.first; month = n.second; selectedDay = 1 }) { Icon(Icons.Filled.ChevronRight, null) }
                        }
                        val headers = if (isBn) listOf("রবি", "সোম", "মঙ্গ", "বুধ", "বৃহ", "শুক্র", "শনি") else listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa")
                        Row(Modifier.fillMaxWidth()) {
                            headers.forEach {
                                Text(it, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        val totalCells = firstDow + daysInMonth
                        val rows = (totalCells + 6) / 7
                        repeat(rows) { r ->
                            Row(Modifier.fillMaxWidth()) {
                                repeat(7) { c ->
                                    val cell = r * 7 + c
                                    val d = cell - firstDow + 1
                                    if (d in 1..daysInMonth) {
                                        val key = String.format("%04d-%02d-%02d", year, month, d)
                                        val hasTx = txDays.containsKey(key)
                                        val hasDue = dueBillDays.contains(key)
                                        val isSelected = d == selectedDay
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                                .clickable { selectedDay = d },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    if (bnDigits) Money.toBengaliDigits(d.toString()) else "$d",
                                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                                if (hasTx || hasDue) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        if (hasTx) Box(Modifier.size(5.dp).background(if (isSelected) GoldAccent else fc.income, CircleShape))
                                                        if (hasDue) Box(Modifier.size(5.dp).background(fc.expense, CircleShape))
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(s.totalIncome, style = MaterialTheme.typography.labelSmall)
                            Text(Money.format(dayInc, baseCur.symbol, baseCur.decimalDigits, bnDigits), color = fc.income, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(s.totalExpense, style = MaterialTheme.typography.labelSmall)
                            Text(Money.format(dayExp, baseCur.symbol, baseCur.decimalDigits, bnDigits), color = fc.expense, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(selectedKey, style = MaterialTheme.typography.labelSmall)
                            Text(Money.format(Money.safeSubtract(dayInc, dayExp), baseCur.symbol, baseCur.decimalDigits, bnDigits), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (dayTxs.isEmpty()) {
                item {
                    Text(if (isBn) "এই তারিখে কোনো লেনদেন নেই" else "No transactions on this date", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                }
            } else {
                items(dayTxs, key = { it.id }) { tx ->
                    TransactionRowCard(tx, state.currenciesByCode[tx.currencyCode], bnDigits, isBn, onClick = { onNavigate(Routes.txDetail(tx.id)) })
                }
            }
        }
    }
}
