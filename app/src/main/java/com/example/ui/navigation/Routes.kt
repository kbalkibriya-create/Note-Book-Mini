package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

object Routes {
    const val SPLASH = "splash"
    const val HOME = "home"
    const val BAKI = "baki_khata"
    const val HISAB = "hisab"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"

    const val ADD_INCOME = "tx_editor/INCOME"
    const val ADD_EXPENSE = "tx_editor/EXPENSE"
    const val EDIT_TX = "tx_editor/{type}?txId={txId}&dateMs={dateMs}"
    const val TX_LIST_INCOME = "tx_list/INCOME"
    const val TX_LIST_EXPENSE = "tx_list/EXPENSE"
    const val TX_DETAIL = "tx_detail/{txId}"

    const val RENT = "rent"
    const val BILLS = "bills"
    const val MARKET = "market"
    const val LOANS = "loans"
    const val SAVINGS = "savings"
    const val BUDGETS = "budgets"
    const val CATEGORIES = "categories"
    const val YEARLY_REPORT = "yearly_report"
    const val CURRENCY = "currency"
    const val CALENDAR = "calendar"
    const val NOTEBOOK = "notebook"
    const val GALLERY = "gallery"
    const val SEARCH = "search"
    const val REMINDERS = "reminders"
    const val BACKUP = "backup"
    const val LEGAL_INFO = "legal_info"
    const val APP_RULES = "app_rules"
    const val RECURRING = "recurring_expenses"

    fun editTx(type: String, txId: Long = 0L, dateMs: Long = 0L) = "tx_editor/$type?txId=$txId&dateMs=$dateMs"
    fun txDetail(txId: Long) = "tx_detail/$txId"
}

enum class BottomNavTab(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME(Routes.HOME, Icons.Filled.Home, Icons.Outlined.Home),
    BAKI(Routes.BAKI, Icons.Filled.MenuBook, Icons.Outlined.MenuBook),
    ADD("__add__", Icons.Filled.Add, Icons.Filled.Add),
    HISAB(Routes.HISAB, Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    REPORTS(Routes.REPORTS, Icons.Filled.Assessment, Icons.Outlined.Assessment),
    SETTINGS(Routes.SETTINGS, Icons.Filled.Settings, Icons.Outlined.Settings)
}
