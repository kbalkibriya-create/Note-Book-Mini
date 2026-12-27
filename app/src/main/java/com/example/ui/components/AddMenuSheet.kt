package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.prefs.AppThemeMode
import com.example.ui.i18n.LocalStrings
import com.example.ui.navigation.Routes
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldLight
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueBright

private data class QuickAddItem(
    val label: String,
    val icon: ImageVector,
    val topColor: Color,
    val bottomColor: Color,
    val route: String,
    val tag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMenuBottomSheet(
    onNavigate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val settings = LocalGlassSettings.current
    val isDark = settings.themeMode != AppThemeMode.LIGHT
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val items = listOf(
        QuickAddItem(s.addIncome, Icons.Filled.ArrowDownward, Color(0xFF34D399), Color(0xFF047857), Routes.ADD_INCOME, "quick_sheet_income"),
        QuickAddItem(s.addExpense, Icons.Filled.ArrowUpward, Color(0xFFFB7185), Color(0xFFBE123C), Routes.ADD_EXPENSE, "quick_sheet_expense"),
        QuickAddItem(s.addRent, Icons.Filled.Home, RoyalBlueBright, RoyalBlue, Routes.RENT, "quick_sheet_rent"),
        QuickAddItem(s.addMarket, Icons.Filled.ShoppingCart, Color(0xFFFB923C), Color(0xFFC2410C), Routes.MARKET, "quick_sheet_market"),
        QuickAddItem(s.addBill, Icons.Filled.ReceiptLong, Color(0xFF818CF8), Color(0xFF3730A3), Routes.BILLS, "quick_sheet_bill"),
        QuickAddItem(s.addLoan, Icons.Filled.Handshake, Color(0xFFC084FC), Color(0xFF6B21A8), Routes.LOANS, "quick_sheet_loan"),
        QuickAddItem(s.savingsTitle, Icons.Filled.Savings, GoldLight, GoldAccent, Routes.SAVINGS, "quick_sheet_savings"),
        QuickAddItem(s.addNote, Icons.Filled.EditNote, Color(0xFF2DD4BF), Color(0xFF0F766E), Routes.NOTEBOOK, "quick_sheet_note"),
        QuickAddItem(s.addPhoto, Icons.Filled.PhotoCamera, Color(0xFF38BDF8), Color(0xFF0369A1), Routes.GALLERY, "quick_sheet_photo")
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        containerColor = if (isDark) Color(0xFF101C33).copy(alpha = 0.94f) else Color(0xFFF6F9FF).copy(alpha = 0.95f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 26.dp)
        ) {
            Text(
                text = if (s.isBn) "নতুন হিসাব যোগ করুন" else "Quick Create",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (s.isBn) "আপনি কী যোগ করতে চান তা নির্বাচন করুন" else "Choose what you would like to record",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(18.dp))

            items.chunked(3).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    row.forEach { item ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .testTag(item.tag)
                                .clickable {
                                    onDismiss()
                                    onNavigate(item.route)
                                },
                            shape = RoundedCornerShape(20.dp),
                            color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.85f),
                            border = BorderStroke(
                                1.dp,
                                if (isDark) Color.White.copy(alpha = 0.14f) else Color.White
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon3DBadge(
                                    icon = item.icon,
                                    topColor = item.topColor,
                                    bottomColor = item.bottomColor,
                                    contentDescription = item.label,
                                    size = 46.dp,
                                    iconSize = 22.dp,
                                    cornerRadius = 15.dp
                                )
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
