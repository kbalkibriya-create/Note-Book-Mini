package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.GlassCard
import com.example.ui.components.Icon3DBadge
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.navigation.Routes
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldLight
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueBright
import com.example.ui.vm.AppUiState

private data class HubItem3D(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val topColor: Color,
    val bottomColor: Color,
    val route: String,
    val tag: String
)

@Composable
fun HisabHubScreen(
    state: AppUiState,
    onNavigate: (String) -> Unit
) {
    val s = LocalStrings.current
    val isBn = s.isBn

    val modules = listOf(
        HubItem3D(s.incomeTitle, if (isBn) "আয় যোগ, খাত ও ইতিহাস" else "Income records & categories", Icons.Filled.ArrowDownward, Color(0xFF34D399), Color(0xFF047857), Routes.TX_LIST_INCOME, "hub_income"),
        HubItem3D(s.expenseTitle, if (isBn) "দৈনিক ব্যয় ও কাস্টম খাত" else "Daily expenses & categories", Icons.Filled.ArrowUpward, Color(0xFFFB7185), Color(0xFFBE123C), Routes.TX_LIST_EXPENSE, "hub_expense"),
        HubItem3D(s.rentTitle, if (isBn) "ভাড়া, বকেয়া ও আংশিক পরিশোধ" else "Properties, dues & receipts", Icons.Filled.Home, RoyalBlueBright, RoyalBlue, Routes.RENT, "hub_rent"),
        HubItem3D(s.billsTitle, if (isBn) "বিদ্যুৎ, গ্যাস, পানি ও ইন্টারনেট" else "Utility & recurring bills", Icons.Filled.ReceiptLong, Color(0xFF818CF8), Color(0xFF3730A3), Routes.BILLS, "hub_bills"),
        HubItem3D(if (isBn) "পুনরাবৃত্ত খরচ" else "Recurring", if (isBn) "অটো মাসিক ভাড়া, বিল ও খরচ" else "Auto monthly rent, bills & more", Icons.Filled.EventRepeat, Color(0xFF2DD4BF), Color(0xFF0F766E), Routes.RECURRING, "hub_recurring"),
        HubItem3D(s.marketTitle, if (isBn) "পণ্যভিত্তিক বাজার তালিকা ও হিসাব" else "Shopping lists & item pricing", Icons.Filled.ShoppingCart, Color(0xFFFB923C), Color(0xFFC2410C), Routes.MARKET, "hub_market"),
        HubItem3D(s.loansTitle, if (isBn) "পাওনা ও দেনা আলাদা হিসাব" else "Money given & borrowed", Icons.Filled.Handshake, Color(0xFFC084FC), Color(0xFF6B21A8), Routes.LOANS, "hub_loans"),
        HubItem3D(s.savingsTitle, if (isBn) "লক্ষ্য ও সঞ্চয় অগ্রগতি" else "Goals, deposits & withdraws", Icons.Filled.Savings, GoldLight, GoldDeep, Routes.SAVINGS, "hub_savings"),
        HubItem3D(s.budgetTitle, if (isBn) "মাসিক ও খাতভিত্তিক সীমা" else "Monthly & category limits", Icons.Filled.TrackChanges, Color(0xFF2DD4BF), Color(0xFF0F766E), Routes.BUDGETS, "hub_budgets"),
        HubItem3D(s.currencyTitle, if (isBn) "ISO 4217 মুদ্রা ও কনভার্টার" else "Worldwide rates & converter", Icons.Filled.CurrencyExchange, Color(0xFF38BDF8), Color(0xFF0369A1), Routes.CURRENCY, "hub_currency"),
        HubItem3D(s.calendarTitle, if (isBn) "তারিখভিত্তিক লেনদেন ও নোট" else "Daily ledger calendar view", Icons.Filled.CalendarMonth, Color(0xFFA78BFA), Color(0xFF5B21B6), Routes.CALENDAR, "hub_calendar"),
        HubItem3D(s.notebookTitle, if (isBn) "রিচ নোট, চেকলিস্ট ও লক" else "Rich notes, checklists & lock", Icons.Filled.EditNote, Color(0xFF34D399), Color(0xFF065F46), Routes.NOTEBOOK, "hub_notebook"),
        HubItem3D(s.galleryTitle, if (isBn) "সকল রসিদ ও ডকুমেন্ট ছবি" else "All receipts & documents", Icons.Filled.PhotoLibrary, Color(0xFFF472B6), Color(0xFF9D174D), Routes.GALLERY, "hub_gallery")
    )

    Scaffold(
        containerColor = Color.Transparent,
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
                .background(Color.Transparent),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            modules.chunked(2).forEach { pair ->
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEachIndexed { colIdx, item ->
                            GlassCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(item.tag),
                                cornerRadius = 22.dp,
                                onClick = { onNavigate(item.route) }
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(15.dp),
                                    verticalArrangement = Arrangement.spacedBy(9.dp)
                                ) {
                                    Icon3DBadge(
                                        icon = item.icon,
                                        topColor = item.topColor,
                                        bottomColor = item.bottomColor,
                                        contentDescription = item.title,
                                        size = 48.dp,
                                        iconSize = 23.dp,
                                        cornerRadius = 15.dp,
                                        liveAnimation = com.example.ui.components.Icon3DAnimation.BREATHE,
                                        animPhaseOffsetMs = colIdx * 360
                                    )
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
