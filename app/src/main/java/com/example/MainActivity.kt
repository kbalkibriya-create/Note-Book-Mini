package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.data.prefs.AppThemeMode
import com.example.ui.components.*
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalStrings
import com.example.ui.navigation.BottomNavTab
import com.example.ui.navigation.Routes
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.ui.vm.AppViewModel
import com.example.ui.vm.ToastType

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
            val isDark = state.settings.themeMode != AppThemeMode.LIGHT
            val strings = remember(state.settings.language) {
                AppStrings(isBn = state.settings.language == "bn")
            }

            val statusBarColor by animateColorAsState(
                targetValue = when (state.settings.themeMode) {
                    AppThemeMode.LIGHT -> Color(0xFFEEF4FF)
                    AppThemeMode.DARK -> Color(0xFF08142B)
                    AppThemeMode.AMOLED -> Color(0xFF000000)
                },
                animationSpec = tween(260),
                label = "statusBarBg"
            )
            val statusBarDividerColor by animateColorAsState(
                targetValue = if (isDark) Color.White.copy(alpha = 0.08f) else RoyalBlue.copy(alpha = 0.12f),
                animationSpec = tween(260),
                label = "statusBarDivider"
            )

            // Real edge-to-edge system bar icon contrast synced live with theme mode!
            LaunchedEffect(state.settings.themeMode) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
                    navigationBarStyle = if (isDark) SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                )
            }

            NoteBookMiniTheme(
                themeMode = state.settings.themeMode,
                accent = state.settings.accent,
                fontScalePercent = state.settings.fontScalePercent
            ) {
                CompositionLocalProvider(
                    LocalStrings provides strings,
                    LocalGlassSettings provides state.settings
                ) {
                    var showExitDialog by remember { mutableStateOf(false) }
                    var lastBackPressMs by remember { mutableLongStateOf(0L) }

                    Box(modifier = Modifier.fillMaxSize()) {
                        GlassAppBackdrop(settings = state.settings) {
                            if (state.isLocked) {
                                LockScreen(
                                    lockMode = state.settings.lockMode,
                                    hasPinConfigured = !state.settings.pinHash.isNullOrBlank(),
                                    autoFallbackEnabled = state.settings.autoFallbackEnabled,
                                    maxAttempts = state.settings.maxLockAttempts,
                                    onVerifyPin = { viewModel.unlockWithPin(it) },
                                    onBiometricSuccess = { viewModel.unlockWithBiometric() }
                                )
                            } else {
                                val navController = rememberNavController()
                                val navBackStack by navController.currentBackStackEntryAsState()
                                val currentRoute = navBackStack?.destination?.route
                                var showAddSheet by remember { mutableStateOf(false) }
                                var expenseInitialFilter by remember { mutableStateOf("MONTH") }

                                val showBottomBar = currentRoute in setOf(
                                    Routes.HOME, Routes.BAKI, Routes.HISAB, Routes.REPORTS, Routes.SETTINGS
                                )

                                // Double back-press exit confirmation on root Home tab
                                BackHandler(enabled = currentRoute == Routes.HOME) {
                                    val now = System.currentTimeMillis()
                                    if (now - lastBackPressMs < 2400L) {
                                        showExitDialog = true
                                        lastBackPressMs = 0L
                                    } else {
                                        lastBackPressMs = now
                                        viewModel.showToast(
                                            if (strings.isBn) "বের হতে আবার ব্যাক চাপুন" else "Press back again to exit",
                                            ToastType.WARNING
                                        )
                                    }
                                }

                                val navigateTo: (String) -> Unit = { route ->
                                    if (route in setOf(Routes.HOME, Routes.BAKI, Routes.HISAB, Routes.REPORTS, Routes.SETTINGS)) {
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
                                    containerColor = Color.Transparent,
                                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                                    bottomBar = {
                                        if (showBottomBar) {
                                            IOSFloatingGlassDock(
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
                                        startDestination = Routes.SPLASH,
                                        enterTransition = { fadeIn(tween(220)) },
                                        exitTransition = { fadeOut(tween(180)) }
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
                                            HomeDashboardScreen(
                                                state = state,
                                                onNavigate = navigateTo,
                                                onCycleTheme = { viewModel.cycleThemeMode() },
                                                onTogglePrivacy = { viewModel.toggleHideBalances() },
                                                onToggleCardStyle = {
                                                    val next = if (state.settings.balanceCardStyle == com.example.data.prefs.BalanceCardStyle.VISA)
                                                        com.example.data.prefs.BalanceCardStyle.MASTERCARD
                                                    else com.example.data.prefs.BalanceCardStyle.VISA
                                                    viewModel.setBalanceCardStyle(next)
                                                },
                                                onOpenExpenseMonth = { filterKey ->
                                                    expenseInitialFilter = filterKey
                                                    navigateTo(Routes.TX_LIST_EXPENSE)
                                                },
                                                onDeleteTx = { txId -> viewModel.deleteTransaction(txId) },
                                                onCopied = { msg -> viewModel.showToast(msg, ToastType.SAVED) },
                                                computeBudgetSpent = { b ->
                                                    val (cy, cm) = com.example.core.DateUtil.currentYearMonth()
                                                    viewModel.computeBudgetSpentMinor(b, cy, cm, state)
                                                }
                                            )
                                        }
                                        composable(Routes.BAKI) {
                                            BakiKhataScreen(
                                                state = state,
                                                vm = viewModel,
                                                onTogglePrivacy = { viewModel.toggleHideBalances() }
                                            )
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
                                        composable(Routes.LEGAL_INFO) {
                                            LegalInfoScreen(
                                                onCopied = { viewModel.showToast(it, ToastType.SAVED) },
                                                onBack = { navController.popBackStack() }
                                            )
                                        }
                                        composable(Routes.APP_RULES) {
                                            AppRulesScreen(onBack = { navController.popBackStack() })
                                        }
                                        composable(Routes.CATEGORIES) {
                                            CategoryManagerScreen(state = state, vm = viewModel) {
                                                navController.popBackStack()
                                            }
                                        }
                                        composable(
                                            route = Routes.EDIT_TX,
                                            arguments = listOf(
                                                navArgument("type") { type = NavType.StringType; defaultValue = TxType.EXPENSE },
                                                navArgument("txId") { type = NavType.LongType; defaultValue = 0L },
                                                navArgument("dateMs") { type = NavType.LongType; defaultValue = 0L }
                                            )
                                        ) { entry ->
                                            val type = entry.arguments?.getString("type") ?: TxType.EXPENSE
                                            val txId = entry.arguments?.getLong("txId") ?: 0L
                                            val dateMs = entry.arguments?.getLong("dateMs") ?: 0L
                                            TransactionEditorScreen(
                                                initialType = type,
                                                txId = txId,
                                                initialDateMs = dateMs,
                                                state = state,
                                                vm = viewModel,
                                                onSaved = { navController.popBackStack() },
                                                onBack = { navController.popBackStack() }
                                            )
                                        }
                                        composable(Routes.TX_LIST_INCOME) {
                                            TransactionListScreen(
                                                type = TxType.INCOME,
                                                state = state,
                                                onNavigate = navigateTo,
                                                onBack = { navController.popBackStack() },
                                                onDeleteTx = { txId -> viewModel.deleteTransaction(txId) }
                                            )
                                        }
                                        composable(Routes.TX_LIST_EXPENSE) {
                                            TransactionListScreen(
                                                type = TxType.EXPENSE,
                                                state = state,
                                                onNavigate = navigateTo,
                                                onBack = { navController.popBackStack() },
                                                initialDateFilter = expenseInitialFilter,
                                                onDeleteTx = { txId -> viewModel.deleteTransaction(txId) }
                                            )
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
                                        composable(Routes.RECURRING) {
                                            RecurringExpensesScreen(state, viewModel) { navController.popBackStack() }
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

                        // Fixed top status bar synced automatically to Light / Dark / AMOLED theme
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .windowInsetsTopHeight(WindowInsets.statusBars)
                                    .background(statusBarColor)
                            )
                            HorizontalDivider(thickness = 0.8.dp, color = statusBarDividerColor)
                        }

                        // Global iOS Dynamic Island Animated Toast Popup Overlay (top)
                        AnimatedToastOverlay(
                            banner = state.toastBanner,
                            onDismiss = { viewModel.clearToast() }
                        )

                        // Double Back-Press Glass Exit Confirmation Popup
                        if (showExitDialog) {
                            GlassExitConfirmationDialog(
                                onConfirmExit = {
                                    showExitDialog = false
                                    finish()
                                },
                                onDismiss = { showExitDialog = false }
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

/**
 * Live Animated Floating iOS Frosted Glass Pill Dock with breathing 3D Add button
 * and spring-animated tab icons.
 */
@Composable
private fun IOSFloatingGlassDock(
    currentRoute: String?,
    onTabSelect: (BottomNavTab) -> Unit
) {
    val s = LocalStrings.current
    val settings = LocalGlassSettings.current
    val isDark = settings.themeMode != AppThemeMode.LIGHT
    val dockAlpha = ((settings.glassOpacityPercent + 10) / 100f).coerceIn(0.66f, 0.96f)

    val dockColor = if (isDark) {
        if (settings.themeMode == AppThemeMode.AMOLED) Color(0xFF0A0F1A).copy(alpha = dockAlpha)
        else Color(0xFF13223E).copy(alpha = dockAlpha)
    } else {
        Color.White.copy(alpha = dockAlpha)
    }

    val borderBrush = Brush.linearGradient(
        colors = if (isDark) listOf(
            Color.White.copy(alpha = 0.36f),
            Color.White.copy(alpha = 0.10f),
            GoldLight.copy(alpha = 0.24f)
        ) else listOf(
            Color.White,
            Color.White.copy(alpha = 0.56f),
            RoyalBlue.copy(alpha = 0.18f)
        )
    )

    val infinite = rememberInfiniteTransition(label = "dockPulse")
    val fabPulse by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "fabPulse"
    )
    val fabGlowAlpha by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "fabGlow"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp)
                .shadow(
                    elevation = if (isDark) 16.dp else 20.dp,
                    shape = RoundedCornerShape(34.dp),
                    ambientColor = if (isDark) Color.Black.copy(alpha = 0.55f) else RoyalBlue.copy(alpha = 0.24f),
                    spotColor = if (isDark) Color.Black.copy(alpha = 0.55f) else RoyalBlue.copy(alpha = 0.24f)
                ),
            shape = RoundedCornerShape(34.dp),
            color = dockColor,
            border = BorderStroke(1.2.dp, borderBrush)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                BottomNavTab.entries.forEach { tab ->
                    if (tab == BottomNavTab.ADD) {
                        Box(
                            modifier = Modifier.padding(horizontal = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .graphicsLayer {
                                        scaleX = fabPulse + 0.08f
                                        scaleY = fabPulse + 0.08f
                                        alpha = fabGlowAlpha
                                    }
                                    .background(GoldAccent, CircleShape)
                            )
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .graphicsLayer {
                                        scaleX = fabPulse
                                        scaleY = fabPulse
                                    }
                                    .shadow(10.dp, CircleShape, ambientColor = GoldAccent, spotColor = RoyalBlue)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(RoyalBlueBright, RoyalBlue)))
                                    .border(
                                        width = 1.8.dp,
                                        brush = Brush.verticalGradient(listOf(GoldLight, GoldAccent)),
                                        shape = CircleShape
                                    )
                                    .testTag("bottom_nav_add_fab")
                                    .clickable { onTabSelect(tab) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.Add,
                                    contentDescription = s.navAdd,
                                    tint = GoldLight,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    } else {
                        val selected = currentRoute == tab.route
                        val label = when (tab) {
                            BottomNavTab.HOME -> s.navHome
                            BottomNavTab.BAKI -> s.navBaki
                            BottomNavTab.HISAB -> s.navHisab
                            BottomNavTab.REPORTS -> s.navReports
                            BottomNavTab.SETTINGS -> s.navSettings
                            BottomNavTab.ADD -> ""
                        }
                        val activeTint = if (isDark) GoldLight else MaterialTheme.colorScheme.primary
                        val inactiveTint = if (isDark) Color.White.copy(alpha = 0.62f) else Color(0xFF5A6B84)
                        val pillBg = if (selected) {
                            if (isDark) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        } else Color.Transparent

                        val iconScale by animateFloatAsState(
                            targetValue = if (selected) 1.2f else 1f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                            label = "tabScale"
                        )
                        val iconLift by animateFloatAsState(
                            targetValue = if (selected) -3.5f else 0f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                            label = "tabLift"
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(pillBg)
                                .testTag("bottom_nav_${tab.name.lowercase()}")
                                .clickable { onTabSelect(tab) }
                                .padding(vertical = 5.dp, horizontal = 1.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = label,
                                tint = if (selected) activeTint else inactiveTint,
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                        translationY = iconLift
                                    }
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = if (selected) activeTint else inactiveTint,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
