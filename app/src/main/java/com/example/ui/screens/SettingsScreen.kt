package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.core.BiometricAvailability
import com.example.core.DateUtil
import com.example.core.Money
import com.example.core.SecurityManager
import com.example.data.prefs.*
import com.example.export.ReportExportRequest
import com.example.ui.components.DeveloperInfoCard
import com.example.ui.components.GlassCard
import com.example.ui.components.Icon3DAnimation
import com.example.ui.components.Icon3DBadge
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.navigation.Routes
import com.example.ui.theme.*
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
import com.example.ui.vm.ToastType
import kotlinx.coroutines.launch
import java.io.File

private enum class SettingsSheet {
    LANGUAGE,
    THEME,
    SECURITY,
    NOTIFICATION_SOUND,
    DASHBOARD_CARDS,
    BACKUP_EXPORT
}

private data class SettingsGridTileData(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val topColor: Color,
    val bottomColor: Color,
    val tag: String,
    val badgeText: String? = null,
    val badgeColor: Color? = null,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: AppUiState,
    vm: AppViewModel,
    onNavigate: (String) -> Unit
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val isBn = s.isBn
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val set = state.settings
    val lifecycleOwner = LocalLifecycleOwner.current

    var bioStatus by remember(context) { mutableStateOf(SecurityManager.biometricAvailability(context)) }
    val hasFaceHw = remember(context) { SecurityManager.hasFaceHardware(context) }
    val bioAvail = bioStatus == BiometricAvailability.READY

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                bioStatus = SecurityManager.biometricAvailability(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var activeSheet by remember { mutableStateOf<SettingsSheet?>(null) }
    var showPinDialog by remember { mutableStateOf(false) }
    var pendingLockModeAfterPin by remember { mutableStateOf<LockMode?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            vm.sendTestOfflineNotification()
        } else {
            vm.showToast(
                if (isBn) "নোটিফিকেশন অনুমতি দেওয়া হয়নি" else "Notification permission denied",
                ToastType.WARNING
            )
        }
    }

    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val pickedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (pickedUri != null) {
                val title = runCatching {
                    RingtoneManager.getRingtone(context, pickedUri)?.getTitle(context)
                }.getOrNull().orEmpty().ifBlank { if (isBn) "কাস্টম টোন" else "Custom Tone" }
                vm.setNotificationSound(pickedUri.toString(), title)
            } else {
                vm.setNotificationSoundEnabled(false)
                vm.showToast(if (isBn) "নোটিফিকেশন সাউন্ড বন্ধ (Silent)" else "Notification sound muted", ToastType.INFO)
            }
        }
    }

    val bgPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = vm.storage.importAndCompressUri(uri)
                if (saved != null) {
                    vm.setCustomBgPhoto(saved.filePath)
                    vm.showToast(if (isBn) "ব্যাকগ্রাউন্ড ছবি সেট হয়েছে" else "Background photo applied", ToastType.SAVED)
                } else {
                    vm.showToast(if (isBn) "ছবি লোড করা যায়নি" else "Could not import photo", ToastType.WARNING)
                }
            }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            vm.exportJsonBackup(uri) { res ->
                vm.showToast(
                    if (res.success) {
                        if (isBn) "JSON এক্সপোর্ট সফল (${res.transactionsCount} লেনদেন)" else "JSON exported (${res.transactionsCount} tx)"
                    } else res.error ?: "JSON export failed",
                    if (res.success) ToastType.SAVED else ToastType.WARNING
                )
            }
        }
    }
    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            vm.importJsonBackup(uri) { res ->
                vm.showToast(
                    if (res.success) {
                        if (isBn) "JSON ইমপোর্ট সফল (${res.transactionsCount} লেনদেন)" else "JSON imported (${res.transactionsCount} tx)"
                    } else res.error ?: "JSON import failed",
                    if (res.success) ToastType.SAVED else ToastType.WARNING
                )
            }
        }
    }
    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            vm.exportCsvBackup(uri) { res ->
                vm.showToast(
                    if (res.success) {
                        if (isBn) "CSV এক্সপোর্ট সফল (${res.transactionsCount} লেনদেন)" else "CSV exported (${res.transactionsCount} tx)"
                    } else res.error ?: "CSV export failed",
                    if (res.success) ToastType.SAVED else ToastType.WARNING
                )
            }
        }
    }
    val importCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            vm.importCsvBackup(uri) { res ->
                vm.showToast(
                    if (res.success) {
                        if (isBn) "CSV ইমপোর্ট সফল (${res.transactionsCount} লেনদেন)" else "CSV imported (${res.transactionsCount} tx)"
                    } else res.error ?: "CSV import failed",
                    if (res.success) ToastType.SAVED else ToastType.WARNING
                )
            }
        }
    }

    val (curY, curM) = remember { DateUtil.currentYearMonth() }
    val monthKey = remember { DateUtil.yearMonthKey(curY, curM) }
    val monthSummary = remember(state.transactions, state.settings.baseCurrency) { vm.monthlySummary(curY, curM) }
    val monthBudget = remember(state.budgets, monthKey) {
        state.budgets.firstOrNull { it.yearMonth == monthKey && it.scopeKey == "OVERALL" }
            ?: state.budgets.firstOrNull { it.yearMonth == monthKey }
    }
    val budgetPct = if (monthBudget != null && monthBudget.limitMinor > 0L) {
        ((monthSummary.expenseMinor * 100L) / monthBudget.limitMinor).toInt().coerceAtLeast(0)
    } else 0

    val themeLabel = when (set.themeMode) {
        AppThemeMode.LIGHT -> if (isBn) "লাইট গ্লাস" else "Light Glass"
        AppThemeMode.DARK -> if (isBn) "ডার্ক গ্লাস" else "Dark Glass"
        AppThemeMode.AMOLED -> "AMOLED"
    }
    val cardLabel = if (set.balanceCardStyle == BalanceCardStyle.MASTERCARD) "Mastercard" else "VISA"
    val lockSubtitle = when (set.lockMode) {
        LockMode.OFF -> if (isBn) "বন্ধ (OFF)" else "OFF"
        LockMode.PIN -> "PIN"
        LockMode.BIOMETRIC -> if (isBn) "ফিঙ্গারপ্রিন্ট" else "Fingerprint"
        LockMode.FACE -> if (isBn) "ফেস লক" else "Face Lock"
        LockMode.PIN_AND_BIOMETRIC -> "PIN + Bio"
        LockMode.PIN_AND_FACE -> "PIN + Face"
    }

    val gridTiles = listOf(
        SettingsGridTileData(
            title = if (isBn) "থিম ও কার্ড স্টাইল" else "Theme & Card",
            subtitle = "$themeLabel • $cardLabel",
            icon = Icons.Filled.Palette,
            topColor = RoyalBlueBright,
            bottomColor = RoyalBlue,
            tag = "settings_grid_theme",
            badgeText = cardLabel,
            badgeColor = if (set.balanceCardStyle == BalanceCardStyle.MASTERCARD) Color(0xFFEB001B) else GoldDeep,
            onClick = { activeSheet = SettingsSheet.THEME }
        ),
        SettingsGridTileData(
            title = if (isBn) "নিরাপত্তা ও লক" else "Security & Lock",
            subtitle = lockSubtitle,
            icon = Icons.Filled.Fingerprint,
            topColor = Color(0xFF818CF8),
            bottomColor = Color(0xFF3730A3),
            tag = "settings_grid_security",
            badgeText = if (set.lockMode == LockMode.OFF) null else "ON",
            badgeColor = fc.income,
            onClick = { activeSheet = SettingsSheet.SECURITY }
        ),
        SettingsGridTileData(
            title = if (isBn) "সাউন্ড ও পুশ অ্যালার্ট" else "Sound & Alerts",
            subtitle = if (set.notificationSoundEnabled) set.notificationSoundName else (if (isBn) "নীরব (Muted)" else "Muted"),
            icon = Icons.Filled.NotificationsActive,
            topColor = GoldLight,
            bottomColor = GoldDeep,
            tag = "settings_grid_sound",
            badgeText = if (set.notificationSoundEnabled) "ON" else "OFF",
            badgeColor = if (set.notificationSoundEnabled) fc.income else fc.warning,
            onClick = { activeSheet = SettingsSheet.NOTIFICATION_SOUND }
        ),
        SettingsGridTileData(
            title = if (isBn) "ভাষা ও মুদ্রা" else "Language & FX",
            subtitle = "${if (isBn) "বাংলা" else "English"} • ${state.baseCurrencyEntity.symbol} ${state.baseCurrencyEntity.code}",
            icon = Icons.Filled.CurrencyExchange,
            topColor = Color(0xFF38BDF8),
            bottomColor = Color(0xFF0369A1),
            tag = "settings_grid_language",
            onClick = { activeSheet = SettingsSheet.LANGUAGE }
        ),
        SettingsGridTileData(
            title = if (isBn) "মাসিক বাজেট সীমা" else "Monthly Budget",
            subtitle = if (monthBudget != null) "$budgetPct% • Alert ${monthBudget.warningPercent}%" else (if (isBn) "সীমা সেট করুন" else "Set spending limit"),
            icon = Icons.Filled.TrackChanges,
            topColor = if (budgetPct >= 100) Color(0xFFFB7185) else Color(0xFF34D399),
            bottomColor = if (budgetPct >= 100) Color(0xFFBE123C) else Color(0xFF047857),
            tag = "settings_grid_budget",
            badgeText = if (monthBudget != null) "$budgetPct%" else null,
            badgeColor = when {
                budgetPct >= 100 -> fc.expense
                monthBudget != null && budgetPct >= monthBudget.warningPercent -> fc.warning
                else -> fc.income
            },
            onClick = { onNavigate(Routes.BUDGETS) }
        ),
        SettingsGridTileData(
            title = if (isBn) "পুনরাবৃত্ত খরচ" else "Auto Recurring",
            subtitle = if (isBn) "ভাড়া, বিল ও মাসিক এন্ট্রি" else "Rent, bills & monthly",
            icon = Icons.Filled.EventRepeat,
            topColor = Color(0xFF2DD4BF),
            bottomColor = Color(0xFF0F766E),
            tag = "settings_grid_recurring",
            onClick = { onNavigate(Routes.RECURRING) }
        ),
        SettingsGridTileData(
            title = if (isBn) "খরচের খাত ও আইকন" else "Categories",
            subtitle = "${state.expenseCategories.size} ${if (isBn) "টি খাত • ৪২+ আইকন" else "items • 42+ icons"}",
            icon = Icons.Filled.Category,
            topColor = Color(0xFFFB923C),
            bottomColor = Color(0xFFC2410C),
            tag = "settings_grid_categories",
            onClick = { onNavigate(Routes.CATEGORIES) }
        ),
        SettingsGridTileData(
            title = if (isBn) "ব্যাকআপ ও এক্সপোর্ট" else "Backup & Export",
            subtitle = "ZIP • JSON • CSV",
            icon = Icons.Filled.Backup,
            topColor = Color(0xFF34D399),
            bottomColor = Color(0xFF065F46),
            tag = "settings_grid_backup",
            onClick = { activeSheet = SettingsSheet.BACKUP_EXPORT }
        ),
        SettingsGridTileData(
            title = s.remindersTitle,
            subtitle = if (set.remindersEnabled) (if (isBn) "অ্যাপ বন্ধ থাকলেও চলবে" else "Active in background") else "OFF",
            icon = Icons.Filled.Alarm,
            topColor = Color(0xFFC084FC),
            bottomColor = Color(0xFF6B21A8),
            tag = "settings_grid_reminders",
            onClick = { onNavigate(Routes.REMINDERS) }
        ),
        SettingsGridTileData(
            title = if (isBn) "ড্যাশবোর্ড কার্ড" else "Dashboard Cards",
            subtitle = if (isBn) "কোন কার্ড দেখাবে ঠিক করুন" else "Show / hide widgets",
            icon = Icons.Filled.DashboardCustomize,
            topColor = Color(0xFF60A5FA),
            bottomColor = Color(0xFF1D4ED8),
            tag = "settings_grid_dashboard_cards",
            onClick = { activeSheet = SettingsSheet.DASHBOARD_CARDS }
        ),
        SettingsGridTileData(
            title = if (isBn) "অ্যাপ রুলস (Guide)" else "App Rules",
            subtitle = if (isBn) "Flow Art ব্যবহার নির্দেশিকা" else "Visual flow guide",
            icon = Icons.Filled.AutoStories,
            topColor = Color(0xFFF472B6),
            bottomColor = Color(0xFF9D174D),
            tag = "settings_grid_rules",
            onClick = { onNavigate(Routes.APP_RULES) }
        ),
        SettingsGridTileData(
            title = if (isBn) "সম্পর্কে ও নীতিমালা" else "About & Legal",
            subtitle = "v2.0.1 • Privacy • FAQ",
            icon = Icons.Filled.PrivacyTip,
            topColor = Color(0xFF22D3EE),
            bottomColor = Color(0xFF0E7490),
            tag = "settings_grid_legal",
            onClick = { onNavigate(Routes.LEGAL_INFO) }
        )
    )

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { NoteBookTopBar(title = s.settingsTitle) }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .background(Color.Transparent),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Compact Theme & Balance Card Quick Status Banner
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    onClick = { activeSheet = SettingsSheet.THEME }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon3DBadge(
                            icon = Icons.Filled.CreditCard,
                            topColor = if (set.balanceCardStyle == BalanceCardStyle.MASTERCARD) Color(0xFFEF5350) else RoyalBlueBright,
                            bottomColor = if (set.balanceCardStyle == BalanceCardStyle.MASTERCARD) Color(0xFF7F1D1D) else DeepNavy,
                            size = 46.dp,
                            iconSize = 22.dp,
                            cornerRadius = 14.dp,
                            iconTint = GoldLight,
                            liveAnimation = Icon3DAnimation.FLOAT
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                "NoteBook Mini • $cardLabel",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                "$themeLabel • ${if (isBn) "ব্লার" else "Blur"} ${set.blurIntensity}dp • ${set.glassOpacityPercent}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilterChip(
                            selected = true,
                            onClick = {
                                vm.setBalanceCardStyle(
                                    if (set.balanceCardStyle == BalanceCardStyle.VISA) BalanceCardStyle.MASTERCARD
                                    else BalanceCardStyle.VISA
                                )
                            },
                            label = { Text(if (set.balanceCardStyle == BalanceCardStyle.VISA) "VISA" else "MC", fontWeight = FontWeight.Bold) },
                            modifier = Modifier.testTag("settings_quick_card_toggle")
                        )
                    }
                }
            }

            // 2-Column iOS Frosted Glass GridView
            gridTiles.chunked(2).forEach { pair ->
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEachIndexed { idx, tile ->
                            SettingsGlassGridCard(
                                data = tile,
                                phaseMs = idx * 280,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            // Developer Identity Card (HK IT LAB • Md.Kibriya • +8801616776254 clickable + copy)
            item {
                Spacer(Modifier.height(4.dp))
                DeveloperInfoCard(onCopied = { vm.showToast(it, ToastType.SAVED) })
            }
        }
    }

    // --- Modal Bottom Sheets for GridView Settings Panels ---
    activeSheet?.let { sheet ->
        ModalBottomSheet(
            onDismissRequest = { activeSheet = null },
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (sheet) {
                    SettingsSheet.LANGUAGE -> {
                        SheetTitle(if (isBn) "ভাষা ও মুদ্রা" else "Language & Currency")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = set.language == "bn", onClick = { vm.setLanguage("bn") }, label = { Text("বাংলা (Default)") }, modifier = Modifier.weight(1f).testTag("lang_bn"))
                            FilterChip(selected = set.language == "en", onClick = { vm.setLanguage("en") }, label = { Text("English") }, modifier = Modifier.weight(1f).testTag("lang_en"))
                        }
                        SettingsSheetToggle(if (isBn) "বাংলা সংখ্যা ব্যবহার করুন" else "Use Bengali digits", set.useBengaliDigits) { vm.setUseBengaliDigits(it) }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("dd MMM yyyy", "dd/MM/yyyy", "yyyy-MM-dd")) { fmt ->
                                FilterChip(selected = set.dateFormat == fmt, onClick = { vm.setDateFormat(fmt) }, label = { Text(fmt) })
                            }
                        }
                        Button(
                            onClick = { activeSheet = null; onNavigate(Routes.CURRENCY) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.CurrencyExchange, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("${state.baseCurrencyEntity.flagEmoji} ${state.baseCurrencyEntity.code} (${state.baseCurrencyEntity.symbol}) — ${s.currencyTitle}")
                        }
                    }

                    SettingsSheet.THEME -> {
                        SheetTitle(if (isBn) "থিম, ব্যালেন্স কার্ড ও গ্লাস ব্লার" else "Theme, Bank Card & Blur")
                        Text(if (isBn) "ব্যালেন্স কার্ড স্টাইল (নাম: NoteBook Mini)" else "Balance Card Style (NoteBook Mini)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = set.balanceCardStyle == BalanceCardStyle.VISA,
                                onClick = { vm.setBalanceCardStyle(BalanceCardStyle.VISA) },
                                label = { Text("VISA Signature") },
                                modifier = Modifier.weight(1f).testTag("card_style_visa")
                            )
                            FilterChip(
                                selected = set.balanceCardStyle == BalanceCardStyle.MASTERCARD,
                                onClick = { vm.setBalanceCardStyle(BalanceCardStyle.MASTERCARD) },
                                label = { Text("Mastercard") },
                                modifier = Modifier.weight(1f).testTag("card_style_mastercard")
                            )
                        }
                        HorizontalDivider()
                        Text(if (isBn) "অ্যাপ থিম" else "App Theme", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = set.themeMode == AppThemeMode.LIGHT, onClick = { vm.setThemeMode(AppThemeMode.LIGHT) }, label = { Text("Light") }, modifier = Modifier.weight(1f))
                            FilterChip(selected = set.themeMode == AppThemeMode.DARK, onClick = { vm.setThemeMode(AppThemeMode.DARK) }, label = { Text("Dark") }, modifier = Modifier.weight(1f))
                            FilterChip(selected = set.themeMode == AppThemeMode.AMOLED, onClick = { vm.setThemeMode(AppThemeMode.AMOLED) }, label = { Text("AMOLED") }, modifier = Modifier.weight(1f))
                        }
                        Text(if (isBn) "ব্যাকগ্রাউন্ডের ধরন" else "Background Style", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = set.bgStyle == BgStyle.GRADIENT, onClick = { vm.setBgStyle(BgStyle.GRADIENT) }, label = { Text(if (isBn) "রঙ" else "Color") }, modifier = Modifier.weight(1f))
                            FilterChip(selected = set.bgStyle == BgStyle.TEXTURE, onClick = { vm.setBgStyle(BgStyle.TEXTURE) }, label = { Text(if (isBn) "টেক্সচার" else "Texture") }, modifier = Modifier.weight(1f))
                            FilterChip(
                                selected = set.bgStyle == BgStyle.PHOTO,
                                onClick = {
                                    if (set.customBgPhotoPath != null) vm.setBgStyle(BgStyle.PHOTO)
                                    else bgPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                label = { Text(if (isBn) "ফটো" else "Photo") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (set.bgStyle != BgStyle.PHOTO) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(BgColorPreset.entries) { preset ->
                                    val selected = set.bgColorPreset == preset
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { vm.setBgColorPreset(preset) }.padding(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(Brush.linearGradient(swatchFor(preset)))
                                                .border(if (selected) 3.dp else 1.dp, if (selected) GoldAccent else Color.White.copy(alpha = 0.7f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                        }
                                        Text(presetLabel(preset, isBn), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                        if (set.bgStyle == BgStyle.TEXTURE) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(BgTexturePreset.entries) { tex ->
                                    FilterChip(selected = set.bgTexturePreset == tex, onClick = { vm.setBgTexturePreset(tex) }, label = { Text(textureLabel(tex, isBn), style = MaterialTheme.typography.labelSmall) })
                                }
                            }
                        }
                        if (set.bgStyle == BgStyle.PHOTO) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                val photoFile = set.customBgPhotoPath?.let { File(it) }
                                if (photoFile != null && photoFile.exists()) {
                                    AsyncImage(
                                        model = photoFile,
                                        contentDescription = "Wallpaper",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).border(1.5.dp, GoldAccent, RoundedCornerShape(12.dp))
                                    )
                                }
                                Button(
                                    onClick = { bgPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) { Text(if (isBn) "গ্যালারি থেকে ছবি বাছুন" else "Choose Wallpaper") }
                                if (set.customBgPhotoPath != null) {
                                    IconButton(onClick = { vm.setCustomBgPhoto(null) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove wallpaper", tint = fc.expense)
                                    }
                                }
                            }
                        }
                        Text("${if (isBn) "ব্লার ইন্টেনসিটি" else "Blur Intensity"}: ${set.blurIntensity} dp", style = MaterialTheme.typography.labelLarge)
                        Slider(value = set.blurIntensity.toFloat(), onValueChange = { vm.setBlurIntensity(it.toInt()) }, valueRange = 0f..40f)
                        Text("${if (isBn) "গ্লাস স্বচ্ছতা" else "Glass Opacity"}: ${set.glassOpacityPercent}%", style = MaterialTheme.typography.labelLarge)
                        Slider(value = set.glassOpacityPercent.toFloat(), onValueChange = { vm.setGlassOpacity(it.toInt()) }, valueRange = 45f..95f)
                        Text(if (isBn) "অ্যাকসেন্ট রঙ" else "Accent Color", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AppAccent.entries) { acc ->
                                FilterChip(selected = set.accent == acc, onClick = { vm.setAccent(acc) }, label = { Text(acc.name.substringBefore("_").lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall) })
                            }
                        }
                        Text("${if (isBn) "ফন্টের আকার" else "Font Size"}: ${set.fontScalePercent}%", style = MaterialTheme.typography.labelLarge)
                        Slider(value = set.fontScalePercent.toFloat(), onValueChange = { vm.setFontScale(it.toInt()) }, valueRange = 85f..120f, steps = 6)
                    }

                    SettingsSheet.SECURITY -> {
                        val hasPin = !set.pinHash.isNullOrBlank()
                        SheetTitle(if (isBn) "নিরাপত্তা (Fingerprint / Face / PIN)" else "Security (Biometric / Face / PIN)")
                        val statusColor = when (bioStatus) {
                            BiometricAvailability.READY -> fc.income
                            BiometricAvailability.NONE_ENROLLED -> fc.warning
                            else -> fc.expense
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth().testTag("bio_hardware_status_banner"),
                            shape = RoundedCornerShape(14.dp),
                            color = statusColor.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(if (bioAvail) Icons.Filled.VerifiedUser else Icons.Filled.Warning, null, tint = statusColor)
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        when (bioStatus) {
                                            BiometricAvailability.READY -> if (isBn) "রিয়েল বায়োমেট্রিক প্রস্তুত" else "Real Biometric Ready"
                                            BiometricAvailability.NONE_ENROLLED -> if (isBn) "ফিঙ্গারপ্রিন্ট/ফেস এনরোল করা হয়নি" else "No Biometric Enrolled"
                                            BiometricAvailability.NO_HARDWARE -> if (isBn) "বায়োমেট্রিক সেন্সর নেই" else "No Biometric Hardware"
                                            BiometricAvailability.UNAVAILABLE -> if (isBn) "বায়োমেট্রিক উপলব্ধ নয়" else "Biometric Unavailable"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = statusColor
                                    )
                                    Text(
                                        if (hasFaceHw) (if (isBn) "ফেস ও ফিঙ্গারপ্রিন্ট সমর্থিত" else "Face & Fingerprint detected")
                                        else (if (isBn) "সিস্টেম বায়োমেট্রিক প্রম্পট" else "System BiometricPrompt"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (bioStatus == BiometricAvailability.NONE_ENROLLED) {
                                    TextButton(onClick = { SecurityManager.openEnrollmentSettings(context) }) {
                                        Text(if (isBn) "সেটিংস" else "Enroll", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        val modes = listOf(
                            Triple(LockMode.OFF, if (isBn) "বন্ধ" else "OFF", Icons.Filled.LockOpen),
                            Triple(LockMode.PIN, "PIN", Icons.Filled.Pin),
                            Triple(LockMode.BIOMETRIC, if (isBn) "ফিঙ্গারপ্রিন্ট" else "Fingerprint", Icons.Filled.Fingerprint),
                            Triple(LockMode.FACE, if (isBn) "ফেস লক" else "Face Lock", Icons.Filled.Face),
                            Triple(LockMode.PIN_AND_BIOMETRIC, "PIN + Bio", Icons.Filled.Security),
                            Triple(LockMode.PIN_AND_FACE, "PIN + Face", Icons.Filled.AdminPanelSettings)
                        )
                        modes.chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { (mode, label, icon) ->
                                    val selected = set.lockMode == mode
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                val currentBio = SecurityManager.biometricAvailability(context)
                                                bioStatus = currentBio
                                                when (mode) {
                                                    LockMode.OFF -> vm.setLockMode(LockMode.OFF)
                                                    LockMode.PIN -> {
                                                        if (!hasPin) { pendingLockModeAfterPin = LockMode.PIN; showPinDialog = true }
                                                        else vm.setLockMode(LockMode.PIN)
                                                    }
                                                    LockMode.BIOMETRIC, LockMode.FACE -> {
                                                        if (currentBio == BiometricAvailability.READY) vm.setLockMode(mode)
                                                        else vm.showToast(if (isBn) "প্রথমে ডিভাইস সেটিংসে বায়োমেট্রিক/ফেস যোগ করুন" else "Enroll biometric/face in device Settings first", ToastType.WARNING)
                                                    }
                                                    LockMode.PIN_AND_BIOMETRIC, LockMode.PIN_AND_FACE -> {
                                                        if (currentBio != BiometricAvailability.READY) {
                                                            vm.showToast(if (isBn) "প্রথমে ডিভাইস সেটিংসে বায়োমেট্রিক/ফেস যোগ করুন" else "Enroll biometric/face in device Settings first", ToastType.WARNING)
                                                        } else if (!hasPin) { pendingLockModeAfterPin = mode; showPinDialog = true }
                                                        else vm.setLockMode(mode)
                                                    }
                                                }
                                            },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        border = BorderStroke(1.dp, if (selected) GoldAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                                    ) {
                                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(icon, label, tint = if (selected) GoldLight else MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                        SettingsSheetToggle(if (isBn) "ভুল হলে অটো সুইচ (PIN ↔ Bio)" else "Auto-switch PIN ↔ Biometric", set.autoFallbackEnabled) { vm.setAutoFallbackEnabled(it) }
                        SettingsSheetToggle(if (isBn) "ব্যালেন্স লুকিয়ে রাখুন" else "Hide balances by default", set.hideBalances) { vm.toggleHideBalances() }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { pendingLockModeAfterPin = null; showPinDialog = true },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text(if (hasPin) (if (isBn) "PIN পরিবর্তন" else "Change PIN") else (if (isBn) "PIN যোগ করুন" else "Add PIN")) }
                            if (hasPin) {
                                OutlinedButton(onClick = { vm.removePin() }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                    Text(if (isBn) "PIN মুছুন" else "Remove PIN", color = fc.expense)
                                }
                            }
                        }
                    }

                    SettingsSheet.NOTIFICATION_SOUND -> {
                        SheetTitle(if (isBn) "পুশ নোটিফিকেশন ও রিয়েল সাউন্ড" else "Push Notifications & Sound")
                        Text(
                            if (isBn) "অ্যাপ সম্পূর্ণ বন্ধ থাকলেও রিমাইন্ডার এবং দৈনিক পুনরাবৃত্ত চেক ব্যাকগ্রাউন্ডে কাজ করবে।"
                            else "Scheduled reminders and daily recurring checks run in the background even when the app is closed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SettingsSheetToggle(if (isBn) "পুশ নোটিফিকেশন চালু" else "Enable Push Notifications", set.remindersEnabled) { vm.setRemindersEnabled(it) }
                        SettingsSheetToggle(if (isBn) "নোটিফিকেশন সাউন্ড" else "Notification Sound", set.notificationSoundEnabled) { vm.setNotificationSoundEnabled(it) }
                        SettingsSheetToggle(if (isBn) "ভাইব্রেশন" else "Vibrate on Alert", set.notificationVibrate) { vm.setNotificationVibrate(it) }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(Modifier.weight(1f)) {
                                    Text(if (isBn) "নির্বাচিত টোন" else "Selected Tone", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(set.notificationSoundName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(
                                    onClick = { vm.previewNotificationSound() },
                                    modifier = Modifier.testTag("btn_preview_sound")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = "Preview sound", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                                        putExtra(
                                            RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                                            set.notificationSoundUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
                                                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                                        )
                                    }
                                    ringtonePickerLauncher.launch(intent)
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_pick_notif_sound"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.LibraryMusic, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isBn) "সাউন্ড বাছুন" else "Pick Sound", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        vm.sendTestOfflineNotification()
                                    }
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_test_push_sound"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.NotificationsActive, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isBn) "টেস্ট পুশ" else "Test Push", maxLines = 1)
                            }
                        }
                    }

                    SettingsSheet.DASHBOARD_CARDS -> {
                        SheetTitle(if (isBn) "ড্যাশবোর্ড কার্ড কাস্টমাইজ" else "Dashboard Cards")
                        SettingsSheetToggle(s.monthlyTrend, set.showChartsOnDashboard) { vm.toggleDashboardCard("charts", it) }
                        SettingsSheetToggle(s.savingsProgress, set.showSavingsOnDashboard) { vm.toggleDashboardCard("savings", it) }
                        SettingsSheetToggle(s.budgetProgress, set.showBudgetOnDashboard) { vm.toggleDashboardCard("budget", it) }
                        SettingsSheetToggle(s.pendingRent, set.showPendingRentOnDashboard) { vm.toggleDashboardCard("rent", it) }
                        SettingsSheetToggle(s.upcomingBills, set.showUpcomingBillsOnDashboard) { vm.toggleDashboardCard("bills", it) }
                        SettingsSheetToggle(s.outstandingLoans, set.showLoansOnDashboard) { vm.toggleDashboardCard("loans", it) }
                        SettingsSheetToggle(s.currencyBalances, set.showCurrencyBalancesOnDashboard) { vm.toggleDashboardCard("currencies", it) }
                    }

                    SettingsSheet.BACKUP_EXPORT -> {
                        SheetTitle(if (isBn) "ব্যাকআপ, এক্সপোর্ট ও রিসেট" else "Backup, Export & Reset")
                        Button(
                            onClick = { activeSheet = null; onNavigate(Routes.BACKUP) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.FolderZip, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBn) "পূর্ণ ZIP ব্যাকআপ ও রিস্টোর" else "Full ZIP Backup & Restore")
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { exportJsonLauncher.launch("NoteBookMini_Backup_${DateUtil.dateKey(System.currentTimeMillis())}.json") },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text("Export JSON", maxLines = 1) }
                            OutlinedButton(
                                onClick = { importJsonLauncher.launch(arrayOf("application/json", "*/*")) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text("Import JSON", maxLines = 1) }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { exportCsvLauncher.launch("NoteBookMini_Backup_${DateUtil.dateKey(System.currentTimeMillis())}.csv") },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E))
                            ) { Text("Export CSV", maxLines = 1) }
                            OutlinedButton(
                                onClick = { importCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "*/*")) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text("Import CSV", maxLines = 1) }
                        }
                        HorizontalDivider()
                        OutlinedButton(
                            onClick = { activeSheet = null; showResetDialog = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = fc.expense)
                        ) {
                            Icon(Icons.Filled.DeleteForever, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBn) "সব ডেটা রিসেট করুন" else "Reset All Data")
                        }
                    }
                }
            }
        }
    }

    if (showPinDialog) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false; pendingLockModeAfterPin = null },
            title = { Text(if (isBn) "৪-সংখ্যার পিন সেট করুন" else "Set 4-Digit App PIN") },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPin = it },
                    label = { Text("PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newPin.length == 4) {
                        val nextMode = pendingLockModeAfterPin ?: when (set.lockMode) {
                            LockMode.BIOMETRIC -> LockMode.PIN_AND_BIOMETRIC
                            LockMode.FACE -> LockMode.PIN_AND_FACE
                            LockMode.OFF -> LockMode.PIN
                            else -> set.lockMode
                        }
                        vm.setPin(newPin, keepBiometric = nextMode.usesBiometric(), preferFace = nextMode.usesFace())
                        vm.setLockMode(nextMode)
                        vm.showToast(if (isBn) "পিন সক্রিয় হয়েছে" else "PIN enabled", ToastType.SAVED)
                        pendingLockModeAfterPin = null
                        showPinDialog = false
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false; pendingLockModeAfterPin = null }) { Text(s.cancel) } }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(if (isBn) "সব ডেটা মুছে ফেলবেন?" else "Reset All Data?") },
            text = { Text(if (isBn) "এতে আপনার সমস্ত লেনদেন, নোট, ভাড়া, বিল, ধার ও ছবি স্থায়ীভাবে মুছে যাবে।" else "This permanently deletes all local transactions, notes, rent, bills, loans, and images.") },
            confirmButton = {
                Button(
                    onClick = {
                        vm.resetAll { vm.showToast(if (isBn) "অ্যাপ রিসেট হয়েছে" else "App reset completed", ToastType.DELETED) }
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = fc.expense)
                ) { Text(if (isBn) "রিসেট" else "Reset", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { showResetDialog = false }) { Text(s.cancel) } }
        )
    }
}

@Composable
private fun SettingsGlassGridCard(
    data: SettingsGridTileData,
    phaseMs: Int,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier
            .heightIn(min = 128.dp)
            .testTag(data.tag),
        cornerRadius = 22.dp,
        onClick = data.onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Icon3DBadge(
                    icon = data.icon,
                    topColor = data.topColor,
                    bottomColor = data.bottomColor,
                    contentDescription = data.title,
                    size = 44.dp,
                    iconSize = 21.dp,
                    cornerRadius = 14.dp,
                    liveAnimation = Icon3DAnimation.BREATHE,
                    animPhaseOffsetMs = phaseMs
                )
                if (data.badgeText != null && data.badgeColor != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = data.badgeColor.copy(alpha = 0.16f),
                        border = BorderStroke(0.8.dp, data.badgeColor.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = data.badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = data.badgeColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            maxLines = 1
                        )
                    }
                }
            }
            Text(
                text = data.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = data.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SheetTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun SettingsSheetToggle(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private fun swatchFor(preset: BgColorPreset): List<Color> = when (preset) {
    BgColorPreset.ROYAL_OCEAN -> listOf(Color(0xFF1E6CE0), Color(0xFFFFD54F))
    BgColorPreset.AURORA_GOLD -> listOf(Color(0xFF26A69A), Color(0xFFFFC107))
    BgColorPreset.PEARL_FROST -> listOf(Color(0xFFCFD9EE), Color(0xFFE9D8FD))
    BgColorPreset.SUNSET_CORAL -> listOf(Color(0xFFFF7E5F), Color(0xFFFEB47B))
    BgColorPreset.EMERALD_MIST -> listOf(Color(0xFF00B894), Color(0xFF74B9FF))
    BgColorPreset.MIDNIGHT_SAPPHIRE -> listOf(Color(0xFF0D2D6B), Color(0xFF7E57C2))
}

private fun presetLabel(preset: BgColorPreset, isBn: Boolean): String = when (preset) {
    BgColorPreset.ROYAL_OCEAN -> if (isBn) "রয়্যাল" else "Ocean"
    BgColorPreset.AURORA_GOLD -> if (isBn) "অরোরা" else "Aurora"
    BgColorPreset.PEARL_FROST -> if (isBn) "পার্ল" else "Pearl"
    BgColorPreset.SUNSET_CORAL -> if (isBn) "সানসেট" else "Sunset"
    BgColorPreset.EMERALD_MIST -> if (isBn) "পান্না" else "Emerald"
    BgColorPreset.MIDNIGHT_SAPPHIRE -> if (isBn) "স্যাফায়ার" else "Sapphire"
}

private fun textureLabel(tex: BgTexturePreset, isBn: Boolean): String = when (tex) {
    BgTexturePreset.SILK_MESH -> if (isBn) "সিল্ক মেশ" else "Silk Mesh"
    BgTexturePreset.SOFT_WAVES -> if (isBn) "সফট ওয়েভ" else "Soft Waves"
    BgTexturePreset.DOT_GRID -> if (isBn) "ডট গ্রিড" else "Dot Grid"
    BgTexturePreset.GLASS_LINES -> if (isBn) "গ্লাস লাইন" else "Glass Lines"
    BgTexturePreset.AURORA_BLOOM -> if (isBn) "অরোরা ব্লুম" else "Aurora Bloom"
    BgTexturePreset.STAR_DUST -> if (isBn) "স্টার ডাস্ট" else "Star Dust"
}
