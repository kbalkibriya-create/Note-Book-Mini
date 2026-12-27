package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.navigation.Routes
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.RoyalBlue
import com.example.ui.vm.AppUiState

private data class HubItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val bg: Color,
    val route: String,
    val tag: String
)

@Composable
fun HisabHubScreen(
    state: AppUiState,
    onNavigate: (String) -> Unit
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val isBn = s.isBn

    val modules = listOf(
        HubItem(s.incomeTitle, if (isBn) "আয় যোগ, খাত ও ইতিহাস" else "Income records & categories", Icons.Filled.ArrowDownward, fc.income, fc.incomeContainer, Routes.TX_LIST_INCOME, "hub_income"),
        HubItem(s.expenseTitle, if (isBn) "দৈনিক ব্যয় ও কাস্টম খাত" else "Daily expenses & categories", Icons.Filled.ArrowUpward, fc.expense, fc.expenseContainer, Routes.TX_LIST_EXPENSE, "hub_expense"),
        HubItem(s.rentTitle, if (isBn) "ভাড়া, বকেয়া ও আংশিক পরিশোধ" else "Properties, dues & receipts", Icons.Filled.Home, RoyalBlue, MaterialTheme.colorScheme.primaryContainer, Routes.RENT, "hub_rent"),
        HubItem(s.billsTitle, if (isBn) "বিদ্যুৎ, গ্যাস, পানি ও ইন্টারনেট" else "Utility & recurring bills", Icons.Filled.ReceiptLong, Color(0xFF3949AB), Color(0xFFE8EAF6), Routes.BILLS, "hub_bills"),
        HubItem(s.marketTitle, if (isBn) "পণ্যভিত্তিক বাজার তালিকা ও হিসাব" else "Shopping lists & item pricing", Icons.Filled.ShoppingCart, Color(0xFFE65100), Color(0xFFFFF0E0), Routes.MARKET, "hub_market"),
        HubItem(s.loansTitle, if (isBn) "পাওনা ও দেনা আলাদা হিসাব" else "Money given & borrowed", Icons.Filled.Handshake, Color(0xFF6A1B9A), Color(0xFFF3E5F5), Routes.LOANS, "hub_loans"),
        HubItem(s.savingsTitle, if (isBn) "লক্ষ্য ও সঞ্চয় অগ্রগতি" else "Goals, deposits & withdraws", Icons.Filled.Savings, GoldDeep, fc.goldContainer, Routes.SAVINGS, "hub_savings"),
        HubItem(s.budgetTitle, if (isBn) "মাসিক ও খাতভিত্তিক সীমা" else "Monthly & category limits", Icons.Filled.TrackChanges, Color(0xFF00796B), Color(0xFFE0F2F1), Routes.BUDGETS, "hub_budgets"),
        HubItem(s.currencyTitle, if (isBn) "ISO 4217 মুদ্রা ও কনভার্টার" else "Worldwide rates & converter", Icons.Filled.CurrencyExchange, Color(0xFF0277BD), Color(0xFFE1F5FE), Routes.CURRENCY, "hub_currency"),
        HubItem(s.calendarTitle, if (isBn) "তারিখভিত্তিক লেনদেন ও নোট" else "Daily ledger calendar view", Icons.Filled.CalendarMonth, Color(0xFF5E35B1), Color(0xFFEDE7F6), Routes.CALENDAR, "hub_calendar"),
        HubItem(s.notebookTitle, if (isBn) "রিচ নোট, চেকলিস্ট ও লক" else "Rich notes, checklists & lock", Icons.Filled.EditNote, Color(0xFF00695C), Color(0xFFE0F2F1), Routes.NOTEBOOK, "hub_notebook"),
        HubItem(s.galleryTitle, if (isBn) "সকল রসিদ ও ডকুমেন্ট ছবি" else "All receipts & documents", Icons.Filled.PhotoLibrary, Color(0xFFAD1457), Color(0xFFFCE4EC), Routes.GALLERY, "hub_gallery")
    )

    Scaffold(
        topBar = {
            NoteBookTopBar(
                title = s.navHisab,
                actions = {
                    IconButton(onClick = { onNavigate(Routes.SEARCH) }) {
                        Icon(Icons.Filled.Search, contentDescription = s.searchTitle)
                    }
                    IconButton(onClick = { onNavigate(Routes.REMINDERS) }) {
                        Icon(Icons.Filled.NotificationsActive, contentDescription = s.remindersTitle)
                    }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            modules.chunked(2).forEach { pair ->
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { item ->
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(item.tag)
                                    .clickable { onNavigate(item.route) },
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.size(42.dp).background(item.bg, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(item.icon, contentDescription = item.title, tint = item.tint, modifier = Modifier.size(22.dp))
                                    }
                                    Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
