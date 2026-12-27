package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.i18n.LocalStrings
import com.example.ui.navigation.Routes
import com.example.ui.theme.LocalFinanceColors

private data class QuickAddItem(
    val label: String,
    val icon: ImageVector,
    val color: Color,
    val bg: Color,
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
    val fc = LocalFinanceColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val items = listOf(
        QuickAddItem(s.addIncome, Icons.Filled.ArrowDownward, fc.income, fc.incomeContainer, Routes.ADD_INCOME, "quick_sheet_income"),
        QuickAddItem(s.addExpense, Icons.Filled.ArrowUpward, fc.expense, fc.expenseContainer, Routes.ADD_EXPENSE, "quick_sheet_expense"),
        QuickAddItem(s.addRent, Icons.Filled.Home, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer, Routes.RENT, "quick_sheet_rent"),
        QuickAddItem(s.addMarket, Icons.Filled.ShoppingCart, Color(0xFFE65100), Color(0xFFFFF0E0), Routes.MARKET, "quick_sheet_market"),
        QuickAddItem(s.addBill, Icons.Filled.ReceiptLong, Color(0xFF3949AB), Color(0xFFE8EAF6), Routes.BILLS, "quick_sheet_bill"),
        QuickAddItem(s.addLoan, Icons.Filled.Handshake, Color(0xFF6A1B9A), Color(0xFFF3E5F5), Routes.LOANS, "quick_sheet_loan"),
        QuickAddItem(s.savingsTitle, Icons.Filled.Savings, fc.gold, fc.goldContainer, Routes.SAVINGS, "quick_sheet_savings"),
        QuickAddItem(s.addNote, Icons.Filled.EditNote, Color(0xFF00695C), Color(0xFFE0F2F1), Routes.NOTEBOOK, "quick_sheet_note"),
        QuickAddItem(s.addPhoto, Icons.Filled.PhotoCamera, Color(0xFF0277BD), Color(0xFFE1F5FE), Routes.GALLERY, "quick_sheet_photo")
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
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
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .background(item.bg, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(item.icon, contentDescription = item.label, tint = item.color, modifier = Modifier.size(22.dp))
                                }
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
