package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.DateUtil
import com.example.core.SecurityManager
import com.example.data.prefs.*
import com.example.export.ReportExportRequest
import com.example.ui.components.DeveloperInfoCard
import com.example.ui.components.GlassCard
import com.example.ui.components.Icon3DBadge
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.navigation.Routes
import com.example.ui.theme.*
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
import kotlinx.coroutines.launch
import java.io.File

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
    val bioAvail = remember { SecurityManager.isBiometricAvailable(context) }

    var showPinDialog by remember { mutableStateOf(false) }
    var pendingLockModeAfterPin by remember { mutableStateOf<LockMode?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }

    val bgPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = vm.storage.importAndCompressUri(uri)
                if (saved != null) {
                    vm.setCustomBgPhoto(saved.filePath)
                    vm.showToast(if (isBn) "ব্যাকগ্রাউন্ড ছবি সেট হয়েছে" else "Background photo applied")
                } else {
                    vm.showToast(if (isBn) "ছবি লোড করা যায়নি" else "Could not import photo")
                }
            }
        }
    }

    val attachKb = remember(state.txAttachments, state.noteAttachments) { vm.storage.totalAttachmentBytes() / 1024L }
    val exportKb = remember { vm.storage.totalExportBytes() / 1024L }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { NoteBookTopBar(title = s.settingsTitle) }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .background(Color.Transparent),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Language & Currency (Defaults: বাংলা + ৳ BDT)
            item {
                SettingsGlassGroup(if (isBn) "ভাষা ও মুদ্রা" else "Language & Currency") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = set.language == "bn",
                            onClick = { vm.setLanguage("bn") },
                            label = { Text("বাংলা (Default)", maxLines = 1) },
                            modifier = Modifier.weight(1f).testTag("lang_bn")
                        )
                        FilterChip(
                            selected = set.language == "en",
                            onClick = { vm.setLanguage("en") },
                            label = { Text("English", maxLines = 1) },
                            modifier = Modifier.weight(1f).testTag("lang_en")
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    SettingsClickRow3D(
                        icon = Icons.Filled.CurrencyExchange,
                        topColor = Color(0xFF38BDF8),
                        bottomColor = Color(0xFF0369A1),
                        title = s.currencyTitle,
                        subtitle = "${state.baseCurrencyEntity.flagEmoji} ${state.baseCurrencyEntity.code} (${state.baseCurrencyEntity.symbol})"
                    ) { onNavigate(Routes.CURRENCY) }
                    SettingsToggleRow(if (isBn) "বাংলা সংখ্যা ব্যবহার করুন" else "Use Bengali digits", set.useBengaliDigits) {
                        vm.setUseBengaliDigits(it)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("dd MMM yyyy", "dd/MM/yyyy", "yyyy-MM-dd")) { fmt ->
                            FilterChip(
                                selected = set.dateFormat == fmt,
                                onClick = { vm.setDateFormat(fmt) },
                                label = { Text(fmt, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }

            // 2. Theme, Glassmorphism, Blur, Textures & Custom Background Photo
            item {
                SettingsGlassGroup(if (isBn) "থিম, গ্লাস ব্লার ও ব্যাকগ্রাউন্ড" else "Theme, Glass Blur & Wallpaper") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = set.themeMode == AppThemeMode.LIGHT, onClick = { vm.setThemeMode(AppThemeMode.LIGHT) }, label = { Text("Light") }, modifier = Modifier.weight(1f))
                        FilterChip(selected = set.themeMode == AppThemeMode.DARK, onClick = { vm.setThemeMode(AppThemeMode.DARK) }, label = { Text("Dark") }, modifier = Modifier.weight(1f))
                        FilterChip(selected = set.themeMode == AppThemeMode.AMOLED, onClick = { vm.setThemeMode(AppThemeMode.AMOLED) }, label = { Text("AMOLED") }, modifier = Modifier.weight(1f))
                    }

                    Text(if (isBn) "ব্যাকগ্রাউন্ডের ধরন" else "Background Style", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = set.bgStyle == BgStyle.GRADIENT,
                            onClick = { vm.setBgStyle(BgStyle.GRADIENT) },
                            label = { Text(if (isBn) "রঙ" else "Color") },
                            modifier = Modifier.weight(1f).testTag("bg_style_color")
                        )
                        FilterChip(
                            selected = set.bgStyle == BgStyle.TEXTURE,
                            onClick = { vm.setBgStyle(BgStyle.TEXTURE) },
                            label = { Text(if (isBn) "টেক্সচার" else "Texture") },
                            modifier = Modifier.weight(1f).testTag("bg_style_texture")
                        )
                        FilterChip(
                            selected = set.bgStyle == BgStyle.PHOTO,
                            onClick = {
                                if (set.customBgPhotoPath != null) vm.setBgStyle(BgStyle.PHOTO)
                                else bgPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            label = { Text(if (isBn) "ফটো" else "Photo") },
                            modifier = Modifier.weight(1f).testTag("bg_style_photo")
                        )
                    }

                    // Color Palette Swatches (shown for Gradient & Texture base)
                    if (set.bgStyle != BgStyle.PHOTO) {
                        Text(if (isBn) "রঙের প্যালেট" else "Color Palette", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(BgColorPreset.entries) { preset ->
                                val swatchColors = swatchFor(preset)
                                val selected = set.bgColorPreset == preset
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { vm.setBgColorPreset(preset) }
                                        .padding(4.dp)
                                        .testTag("bg_preset_${preset.name}")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(swatchColors))
                                            .border(
                                                width = if (selected) 3.dp else 1.dp,
                                                color = if (selected) GoldAccent else Color.White.copy(alpha = 0.7f),
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        presetLabel(preset, isBn),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }

                    // Texture Selector
                    if (set.bgStyle == BgStyle.TEXTURE) {
                        Text(if (isBn) "ডিফল্ট টেক্সচার" else "Default Textures", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(BgTexturePreset.entries) { tex ->
                                FilterChip(
                                    selected = set.bgTexturePreset == tex,
                                    onClick = { vm.setBgTexturePreset(tex) },
                                    label = { Text(textureLabel(tex, isBn), style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    // Custom Gallery Photo Picker
                    if (set.bgStyle == BgStyle.PHOTO) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val photoFile = set.customBgPhotoPath?.let { File(it) }
                            if (photoFile != null && photoFile.exists()) {
                                AsyncImage(
                                    model = photoFile,
                                    contentDescription = "Selected wallpaper preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .border(1.5.dp, GoldAccent, RoundedCornerShape(14.dp))
                                )
                            }
                            Button(
                                onClick = {
                                    bgPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("pick_bg_photo_btn"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isBn) "গ্যালারি থেকে ছবি বাছুন" else "Choose Wallpaper")
                            }
                            if (set.customBgPhotoPath != null) {
                                IconButton(
                                    onClick = { vm.setCustomBgPhoto(null) },
                                    modifier = Modifier.testTag("clear_bg_photo_btn")
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove wallpaper", tint = fc.expense)
                                }
                            }
                        }
                    }

                    // Blur Intensity Slider & Glass Opacity Slider
                    Text(
                        "${if (isBn) "ব্লার ইন্টেনসিটি" else "Blur Intensity"}: ${set.blurIntensity} dp",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = set.blurIntensity.toFloat(),
                        onValueChange = { vm.setBlurIntensity(it.toInt()) },
                        valueRange = 0f..40f,
                        modifier = Modifier.testTag("slider_blur_intensity")
                    )

                    Text(
                        "${if (isBn) "গ্লাস স্বচ্ছতা (Opacity)" else "Glass Card Opacity"}: ${set.glassOpacityPercent}%",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = set.glassOpacityPercent.toFloat(),
                        onValueChange = { vm.setGlassOpacity(it.toInt()) },
                        valueRange = 45f..95f,
                        modifier = Modifier.testTag("slider_glass_opacity")
                    )

                    Text(if (isBn) "অ্যাকসেন্ট রঙ" else "Accent Color", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AppAccent.entries) { acc ->
                            FilterChip(
                                selected = set.accent == acc,
                                onClick = { vm.setAccent(acc) },
                                label = { Text(acc.name.substringBefore("_").lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Text("${if (isBn) "ফন্টের আকার" else "Font Size"}: ${set.fontScalePercent}%", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = set.fontScalePercent.toFloat(),
                        onValueChange = { vm.setFontScale(it.toInt()) },
                        valueRange = 85f..120f,
                        steps = 6
                    )
                }
            }

            // 3. Complete Security Lock Modes (OFF, PIN, Biometric, Face, PIN+Bio, PIN+Face)
            item {
                val hasPin = !set.pinHash.isNullOrBlank()
                SettingsGlassGroup(if (isBn) "নিরাপত্তা ও লক সিস্টেম (Face + Bio + PIN)" else "Security & Lock System") {
                    val modes = listOf(
                        Triple(LockMode.OFF, if (isBn) "বন্ধ" else "OFF", Icons.Filled.LockOpen),
                        Triple(LockMode.PIN, "PIN", Icons.Filled.Pin),
                        Triple(LockMode.BIOMETRIC, if (isBn) "ফিঙ্গারপ্রিন্ট" else "Fingerprint", Icons.Filled.Fingerprint),
                        Triple(LockMode.FACE, if (isBn) "ফেস লক" else "Face Lock", Icons.Filled.Face),
                        Triple(LockMode.PIN_AND_BIOMETRIC, if (isBn) "PIN + বায়ো" else "PIN + Bio", Icons.Filled.Security),
                        Triple(LockMode.PIN_AND_FACE, if (isBn) "PIN + ফেস" else "PIN + Face", Icons.Filled.AdminPanelSettings)
                    )
                    modes.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { (mode, label, icon) ->
                                val selected = set.lockMode == mode
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 50.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            when (mode) {
                                                LockMode.OFF -> vm.setLockMode(LockMode.OFF)
                                                LockMode.PIN -> {
                                                    if (!hasPin) {
                                                        pendingLockModeAfterPin = LockMode.PIN
                                                        showPinDialog = true
                                                    } else vm.setLockMode(LockMode.PIN)
                                                }
                                                LockMode.BIOMETRIC, LockMode.FACE -> {
                                                    if (!bioAvail) {
                                                        vm.showToast(if (isBn) "এই ডিভাইসে বায়োমেট্রিক/ফেস সক্রিয় নেই" else "Biometric/Face not enrolled on this device")
                                                    } else vm.setLockMode(mode)
                                                }
                                                LockMode.PIN_AND_BIOMETRIC, LockMode.PIN_AND_FACE -> {
                                                    if (!bioAvail) {
                                                        vm.showToast(if (isBn) "এই ডিভাইসে বায়োমেট্রিক/ফেস সক্রিয় নেই" else "Biometric/Face not enrolled on this device")
                                                    } else if (!hasPin) {
                                                        pendingLockModeAfterPin = mode
                                                        showPinDialog = true
                                                    } else vm.setLockMode(mode)
                                                }
                                            }
                                        }
                                        .testTag("lock_mode_${mode.name}"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) GoldAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(icon, contentDescription = label, tint = if (selected) GoldLight else MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                        Text(
                                            label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    SettingsToggleRow(
                        if (isBn) "ভুল হলে অটো সুইচ (PIN ↔ বায়ো/ফেস)" else "Auto-switch PIN ↔ Biometric/Face",
                        set.autoFallbackEnabled
                    ) { vm.setAutoFallbackEnabled(it) }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (isBn) "সর্বোচ্চ চেষ্টা (Auto Switch)" else "Max tries before auto-switch",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(4, 5).forEach { tries ->
                                FilterChip(
                                    selected = set.maxLockAttempts == tries,
                                    onClick = { vm.setMaxLockAttempts(tries) },
                                    label = { Text(if (isBn) "${com.example.core.Money.toBengaliDigits(tries.toString())} বার" else "$tries tries") },
                                    modifier = Modifier.testTag("lock_max_tries_$tries")
                                )
                            }
                        }
                    }

                    SettingsToggleRow(
                        if (isBn) "ড্যাশবোর্ডে ব্যালেন্স লুকান (Privacy)" else "Hide balances by default (Privacy)",
                        set.hideBalances
                    ) { vm.toggleHideBalances() }

                    SettingsClickRow3D(
                        icon = Icons.Filled.Password,
                        topColor = RoyalBlueBright,
                        bottomColor = RoyalBlue,
                        title = if (isBn) "৪-সংখ্যার PIN পরিবর্তন / সেট করুন" else "Set / Change 4-Digit PIN",
                        subtitle = if (hasPin) (if (isBn) "PIN সেট করা আছে" else "PIN is configured") else (if (isBn) "কোনো PIN সেট করা নেই" else "No PIN set yet")
                    ) {
                        pendingLockModeAfterPin = null
                        showPinDialog = true
                    }
                    SettingsClickRow3D(
                        icon = Icons.Filled.NotificationsActive,
                        topColor = GoldLight,
                        bottomColor = GoldDeep,
                        title = s.remindersTitle,
                        subtitle = if (set.remindersEnabled) "ON" else "OFF"
                    ) { onNavigate(Routes.REMINDERS) }
                }
            }

            // 4. Dashboard Customization
            item {
                SettingsGlassGroup(if (isBn) "ড্যাশবোর্ড কাস্টমাইজেশন" else "Dashboard Cards") {
                    SettingsToggleRow(s.monthlyTrend, set.showChartsOnDashboard) { vm.toggleDashboardCard("charts", it) }
                    SettingsToggleRow(s.savingsProgress, set.showSavingsOnDashboard) { vm.toggleDashboardCard("savings", it) }
                    SettingsToggleRow(s.budgetProgress, set.showBudgetOnDashboard) { vm.toggleDashboardCard("budget", it) }
                    SettingsToggleRow(s.pendingRent, set.showPendingRentOnDashboard) { vm.toggleDashboardCard("rent", it) }
                    SettingsToggleRow(s.upcomingBills, set.showUpcomingBillsOnDashboard) { vm.toggleDashboardCard("bills", it) }
                    SettingsToggleRow(s.outstandingLoans, set.showLoansOnDashboard) { vm.toggleDashboardCard("loans", it) }
                    SettingsToggleRow(s.currencyBalances, set.showCurrencyBalancesOnDashboard) { vm.toggleDashboardCard("currencies", it) }
                }
            }

            // 5. Data, Backup & Storage
            item {
                SettingsGlassGroup(if (isBn) "ডেটা, ব্যাকআপ ও স্টোরেজ" else "Data, Backup & Storage") {
                    SettingsClickRow3D(
                        icon = Icons.Filled.Backup,
                        topColor = Color(0xFF34D399),
                        bottomColor = Color(0xFF047857),
                        title = s.backupTitle,
                        subtitle = if (isBn) "ZIP ব্যাকআপ ও রিস্টোর" else "SAF ZIP backup & restore"
                    ) { onNavigate(Routes.BACKUP) }
                    SettingsClickRow3D(
                        icon = Icons.Filled.FileDownload,
                        topColor = Color(0xFF818CF8),
                        bottomColor = Color(0xFF3730A3),
                        title = if (isBn) "সব ডেটা এক্সপোর্ট (CSV)" else "Export All Data (CSV)",
                        subtitle = "${state.transactions.size} transactions"
                    ) {
                        val m = state.dashboard
                        vm.exportReport(
                            "CSV",
                            ReportExportRequest(
                                reportTitle = "All Transactions Export",
                                dateRangeLabel = "All Time (${DateUtil.dateKey(System.currentTimeMillis())})",
                                baseCurrency = state.baseCurrencyEntity,
                                totalIncomeMinor = m?.totalIncomeMinor ?: 0L,
                                totalExpenseMinor = m?.totalExpenseMinor ?: 0L,
                                balanceMinor = m?.availableBalanceMinor ?: 0L,
                                transactions = state.transactions,
                                currenciesByCode = state.currenciesByCode,
                                isBengali = isBn,
                                useBengaliDigits = set.useBengaliDigits
                            )
                        )
                    }
                    SettingsClickRow3D(
                        icon = Icons.Filled.Storage,
                        topColor = Color(0xFFFB923C),
                        bottomColor = Color(0xFFC2410C),
                        title = if (isBn) "স্টোরেজ ম্যানেজার" else "Storage Manager",
                        subtitle = "Receipts: ${attachKb} KB • Exports: ${exportKb} KB"
                    ) {
                        val cleared = vm.storage.clearExportsAndCache() / 1024L
                        vm.showToast(if (isBn) "$cleared KB ক্যাশ পরিষ্কার হয়েছে" else "Cleared $cleared KB temp exports")
                    }
                    SettingsClickRow3D(
                        icon = Icons.Filled.DeleteForever,
                        topColor = Color(0xFFFB7185),
                        bottomColor = Color(0xFFBE123C),
                        title = if (isBn) "অ্যাপ রিসেট করুন" else "Reset Application",
                        subtitle = if (isBn) "সব লোকাল ডেটা মুছে ফেলুন" else "Erase all local records",
                        titleColor = fc.expense
                    ) { showResetDialog = true }
                }
            }

            // 6. Developer Identity Card (HK IT LAB • Md.Kibriya • +8801616776254 clickable + copy)
            item {
                DeveloperInfoCard(onCopied = { vm.showToast(it) })
            }

            // 7. About, Privacy Policy, Terms & FAQ Hub
            item {
                SettingsGlassGroup(if (isBn) "অ্যাপ তথ্য, নীতিমালা ও FAQ" else "About, Legal & FAQ") {
                    SettingsClickRow3D(
                        icon = Icons.Filled.Info,
                        topColor = RoyalBlueBright,
                        bottomColor = RoyalBlue,
                        title = if (isBn) "অ্যাপ সম্পর্কে (About)" else "About NoteBook Mini",
                        subtitle = "Version 2.0.1 • Glass Edition"
                    ) { onNavigate(Routes.LEGAL_INFO) }
                    SettingsClickRow3D(
                        icon = Icons.Filled.PrivacyTip,
                        topColor = Color(0xFF2DD4BF),
                        bottomColor = Color(0xFF0F766E),
                        title = if (isBn) "গোপনীয়তা নীতি, শর্তাবলী ও FAQ" else "Privacy Policy, Terms & FAQ",
                        subtitle = s.offlineBadge
                    ) { onNavigate(Routes.LEGAL_INFO) }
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
                        val keepBio = nextMode.usesBiometric()
                        val preferFace = nextMode.usesFace()
                        vm.setPin(newPin, keepBiometric = keepBio, preferFace = preferFace)
                        vm.setLockMode(nextMode)
                        vm.showToast(if (isBn) "পিন সক্রিয় হয়েছে" else "PIN enabled")
                        pendingLockModeAfterPin = null
                        showPinDialog = false
                    }
                }) { Text(s.save) }
            },
            dismissButton = {
                Row {
                    if (!set.pinHash.isNullOrBlank()) {
                        TextButton(onClick = {
                            val keepBio = set.lockMode.usesBiometric()
                            val preferFace = set.lockMode.usesFace()
                            vm.setPin(null, keepBiometric = keepBio, preferFace = preferFace)
                            vm.setLockMode(when {
                                keepBio && preferFace -> LockMode.FACE
                                keepBio -> LockMode.BIOMETRIC
                                else -> LockMode.OFF
                            })
                            vm.showToast(if (isBn) "পিন বন্ধ হয়েছে" else "PIN disabled")
                            pendingLockModeAfterPin = null
                            showPinDialog = false
                        }) { Text(if (isBn) "বন্ধ করুন" else "Disable", color = fc.expense) }
                    }
                    TextButton(onClick = { showPinDialog = false; pendingLockModeAfterPin = null }) { Text(s.cancel) }
                }
            }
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
                        vm.resetAll { vm.showToast(if (isBn) "অ্যাপ রিসেট হয়েছে" else "App reset completed") }
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = fc.expense)
                ) { Text(if (isBn) "রিসেট" else "Reset", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { showResetDialog = false }) { Text(s.cancel) } }
        )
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

@Composable
private fun SettingsGlassGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun SettingsClickRow3D(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    topColor: Color,
    bottomColor: Color,
    title: String,
    subtitle: String,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon3DBadge(
            icon = icon,
            topColor = topColor,
            bottomColor = bottomColor,
            contentDescription = title,
            size = 38.dp,
            iconSize = 19.dp,
            cornerRadius = 12.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = titleColor)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsToggleRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
