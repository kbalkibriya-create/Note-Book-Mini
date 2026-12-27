package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.db.TxType
import com.example.ui.components.AddMenuBottomSheet
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalStrings
import com.example.ui.navigation.BottomNavTab
import com.example.ui.navigation.Routes
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.ui.vm.AppViewModel

/**
 * FragmentActivity host required for AndroidX BiometricPrompt support.
 */
class MainActivity : FragmentActivity() {

    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val strings = remember(state.settings.language) {
                AppStrings(isBn = state.settings.language == "bn")
            }

            NoteBookMiniTheme(
                themeMode = state.settings.themeMode,
                accent = state.settings.accent,
                fontScalePercent = state.settings.fontScalePercent
            ) {
                CompositionLocalProvider(LocalStrings provides strings) {
                    val snackbarHostState = remember { SnackbarHostState() }
                    LaunchedEffect(state.toastMessage) {
                        state.toastMessage?.let { msg ->
                            snackbarHostState.showSnackbar(msg)
                            viewModel.clearToast()
                        }
                    }

                    if (state.isLocked) {
                        LockScreen(
                            biometricEnabled = state.settings.biometricEnabled,
                            onVerifyPin = { viewModel.unlockWithPin(it) },
                            onBiometricSuccess = { viewModel.unlockWithBiometric() }
                        )
                    } else {
                        val navController = rememberNavController()
                        val navBackStack by navController.currentBackStackEntryAsState()
                        val currentRoute = navBackStack?.destination?.route
                        var showAddSheet by remember { mutableStateOf(false) }

                        val showBottomBar = currentRoute in setOf(
                            Routes.HOME, Routes.HISAB, Routes.REPORTS, Routes.SETTINGS
                        )

                        val navigateTo: (String) -> Unit = { route ->
                            if (route in setOf(Routes.HOME, Routes.HISAB, Routes.REPORTS, Routes.SETTINGS)) {
                                navController.navigate(route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            } else {
                                navController.navigate(route) { launchSingleTop = true }
                            }
                        }

                        Scaffold(
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            bottomBar = {
                                if (showBottomBar) {
                                    NoteBookBottomBar(
                                        currentRoute = currentRoute,
                                        onTabSelect = { tab ->
                                            if (tab == BottomNavTab.ADD) showAddSheet = true
                                            else navigateTo(tab.route)
                                        }
                                    )
                                }
                            }
                        ) { _ ->
                            NavHost(
                                navController = navController,
                                startDestination = Routes.SPLASH
                            ) {
                                composable(Routes.SPLASH) {
                                    SplashScreen(
                                        onFinished = {
                                            navController.navigate(Routes.HOME) {
                                                popUpTo(Routes.SPLASH) { inclusive = true }
                                            }
                                        }
                                    )
                                }
                                composable(Routes.HOME) {
                                    HomeDashboardScreen(state = state, onNavigate = navigateTo)
                                }
                                composable(Routes.HISAB) {
                                    HisabHubScreen(state = state, onNavigate = navigateTo)
                                }
                                composable(Routes.REPORTS) {
                                    MonthlyReportScreen(state = state, vm = viewModel, onNavigate = navigateTo)
                                }
                                composable(Routes.SETTINGS) {
                                    SettingsScreen(state = state, vm = viewModel, onNavigate = navigateTo)
                                }
                                composable(
                                    route = Routes.EDIT_TX,
                                    arguments = listOf(
                                        navArgument("type") { type = NavType.StringType; defaultValue = TxType.EXPENSE },
                                        navArgument("txId") { type = NavType.LongType; defaultValue = 0L }
                                    )
                                ) { entry ->
                                    val type = entry.arguments?.getString("type") ?: TxType.EXPENSE
                                    val txId = entry.arguments?.getLong("txId") ?: 0L
                                    TransactionEditorScreen(
                                        initialType = type,
                                        txId = txId,
                                        state = state,
                                        vm = viewModel,
                                        onSaved = { navController.popBackStack() },
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable(Routes.TX_LIST_INCOME) {
                                    TransactionListScreen(TxType.INCOME, state, navigateTo) { navController.popBackStack() }
                                }
                                composable(Routes.TX_LIST_EXPENSE) {
                                    TransactionListScreen(TxType.EXPENSE, state, navigateTo) { navController.popBackStack() }
                                }
                                composable(
                                    route = Routes.TX_DETAIL,
                                    arguments = listOf(navArgument("txId") { type = NavType.LongType })
                                ) { entry ->
                                    val txId = entry.arguments?.getLong("txId") ?: 0L
                                    TransactionDetailScreen(txId, state, viewModel, navigateTo) { navController.popBackStack() }
                                }
                                composable(Routes.RENT) {
                                    RentManagementScreen(state, viewModel) { navController.popBackStack() }
                                }
                                composable(Routes.BILLS) {
                                    BillManagementScreen(state, viewModel) { navController.popBackStack() }
                                }
                                composable(Routes.MARKET) {
                                    MarketManagementScreen(state, viewModel) { navController.popBackStack() }
                                }
                                composable(Routes.LOANS) {
                                    LoanManagementScreen(state, viewModel) { navController.popBackStack() }
                                }
                                composable(Routes.SAVINGS) {
                                    SavingsScreen(state, viewModel) { navController.popBackStack() }
                                }
                                composable(Routes.BUDGETS) {
                                    BudgetScreen(state, viewModel) { navController.popBackStack() }
                                }
                                composable(Routes.YEARLY_REPORT) {
                                    YearlyReportScreen(state, viewModel) { navController.popBackStack() }
                                }
                                composable(Routes.CURRENCY) {
                                    CurrencyScreen(state, viewModel) { navController.popBackStack() }
                                }
                                composable(Routes.CALENDAR) {
                                    CalendarScreen(state, navigateTo) { navController.popBackStack() }
                                }
                                composable(Routes.NOTEBOOK) {
                                    NotebookScreen(state, viewModel) { navController.popBackStack() }
                                }
                                composable(Routes.GALLERY) {
                                    ImageGalleryScreen(state, viewModel) { navController.popBackStack() }
                                }
                                composable(Routes.SEARCH) {
                                    SearchScreen(state, navigateTo) { navController.popBackStack() }
                                }
                                composable(Routes.REMINDERS) {
                                    RemindersScreen(state, viewModel) { navController.popBackStack() }
                                }
                                composable(Routes.BACKUP) {
                                    BackupRestoreScreen(state, viewModel) { navController.popBackStack() }
                                }
                            }
                        }

                        if (showAddSheet) {
                            AddMenuBottomSheet(
                                onNavigate = navigateTo,
                                onDismiss = { showAddSheet = false }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppBackgrounded()
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppForegrounded()
    }
}

@Composable
private fun NoteBookBottomBar(
    currentRoute: String?,
    onTabSelect: (BottomNavTab) -> Unit
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(14.dp, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = fc.navyDeep
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .height(72.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            BottomNavTab.entries.forEach { tab ->
                if (tab == BottomNavTab.ADD) {
                    // Elevated Gold + Royal Blue Add FAB button
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .shadow(8.dp, CircleShape)
                            .background(
                                Brush.linearGradient(listOf(GoldLight, GoldAccent)),
                                CircleShape
                            )
                            .testTag("bottom_nav_add_fab")
                            .clickable { onTabSelect(tab) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = s.navAdd,
                            tint = DeepNavy,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                } else {
                    val selected = currentRoute == tab.route
                    val label = when (tab) {
                        BottomNavTab.HOME -> s.navHome
                        BottomNavTab.HISAB -> s.navHisab
                        BottomNavTab.REPORTS -> s.navReports
                        BottomNavTab.SETTINGS -> s.navSettings
                        BottomNavTab.ADD -> ""
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("bottom_nav_${tab.name.lowercase()}")
                            .clickable { onTabSelect(tab) }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .background(
                                    if (selected) RoyalBlueBright.copy(alpha = 0.45f) else Color.Transparent,
                                    RoundedCornerShape(50)
                                )
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = label,
                                tint = if (selected) GoldLight else Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) GoldLight else Color.White.copy(alpha = 0.72f),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
