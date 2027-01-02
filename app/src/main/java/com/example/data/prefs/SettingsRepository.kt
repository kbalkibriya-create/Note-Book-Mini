package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "notebook_mini_prefs")

enum class AppThemeMode { LIGHT, DARK, AMOLED }
enum class AppAccent { ROYAL_BLUE, EMERALD_GOLD, SAPPHIRE_AMBER, CRIMSON_GOLD, VIOLET_GLASS }
enum class LockMode { OFF, PIN, BIOMETRIC, FACE, PIN_AND_BIOMETRIC, PIN_AND_FACE }
enum class BgStyle { GRADIENT, TEXTURE, PHOTO }
enum class BgColorPreset { ROYAL_OCEAN, AURORA_GOLD, PEARL_FROST, SUNSET_CORAL, EMERALD_MIST, MIDNIGHT_SAPPHIRE }
enum class BgTexturePreset { SILK_MESH, SOFT_WAVES, DOT_GRID, GLASS_LINES, AURORA_BLOOM, STAR_DUST }
enum class BalanceCardStyle { VISA, MASTERCARD }

fun LockMode.usesBiometric(): Boolean =
    this == LockMode.BIOMETRIC || this == LockMode.FACE || this == LockMode.PIN_AND_BIOMETRIC || this == LockMode.PIN_AND_FACE

fun LockMode.usesFace(): Boolean =
    this == LockMode.FACE || this == LockMode.PIN_AND_FACE

fun LockMode.usesPin(): Boolean =
    this == LockMode.PIN || this == LockMode.PIN_AND_BIOMETRIC || this == LockMode.PIN_AND_FACE

data class UserSettings(
    val language: String = "bn", // Default: বাংলা
    val baseCurrency: String = "BDT", // Default: ৳ BDT
    val defaultCountry: String = "BD",
    val useBengaliDigits: Boolean = true,
    val dateFormat: String = "dd MMM yyyy",
    val themeMode: AppThemeMode = AppThemeMode.LIGHT, // Default: Light
    val accent: AppAccent = AppAccent.ROYAL_BLUE,
    val bgStyle: BgStyle = BgStyle.GRADIENT,
    val bgColorPreset: BgColorPreset = BgColorPreset.ROYAL_OCEAN,
    val bgTexturePreset: BgTexturePreset = BgTexturePreset.SILK_MESH,
    val customBgPhotoPath: String? = null,
    val blurIntensity: Int = 22, // 0..40 dp
    val glassOpacityPercent: Int = 72, // 45..95
    val fontScalePercent: Int = 100, // 85..120
    val lockMode: LockMode = LockMode.OFF,
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val biometricEnabled: Boolean = false,
    val autoFallbackEnabled: Boolean = true,
    val maxLockAttempts: Int = 4, // 4..5 max tries before auto-switching PIN <-> Biometric/Face
    val lockTimeoutSeconds: Int = 60,
    val lastBackgroundAtMs: Long = 0L,
    val hideBalances: Boolean = false,
    val remindersEnabled: Boolean = true,
    val showChartsOnDashboard: Boolean = true,
    val showUpcomingBillsOnDashboard: Boolean = true,
    val showLoansOnDashboard: Boolean = true,
    val showBudgetOnDashboard: Boolean = true,
    val showSavingsOnDashboard: Boolean = true,
    val showCurrencyBalancesOnDashboard: Boolean = true,
    val showPendingRentOnDashboard: Boolean = true,
    val onlineRatesEnabled: Boolean = true,
    val lastRateSyncMs: Long = 0L,
    val balanceCardStyle: BalanceCardStyle = BalanceCardStyle.VISA,
    val notificationSoundEnabled: Boolean = true,
    val notificationSoundUri: String? = null, // null = system default notification sound
    val notificationSoundName: String = "System Default",
    val notificationVibrate: Boolean = true,
    val virtualCardDigits: String = "", // 16 digits persisted locally for NoteBook Mini virtual card
    val virtualCardCvv: String = "", // 3 digits persisted locally
    val virtualCardExpiry: String = "12/30"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val BASE_CURRENCY = stringPreferencesKey("base_currency")
        val DEFAULT_COUNTRY = stringPreferencesKey("default_country")
        val BENGALI_DIGITS = booleanPreferencesKey("bengali_digits")
        val DATE_FORMAT = stringPreferencesKey("date_format")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent")
        val BG_STYLE = stringPreferencesKey("bg_style")
        val BG_COLOR = stringPreferencesKey("bg_color_preset")
        val BG_TEXTURE = stringPreferencesKey("bg_texture_preset")
        val BG_PHOTO = stringPreferencesKey("custom_bg_photo_path")
        val BLUR_INTENSITY = intPreferencesKey("blur_intensity")
        val GLASS_OPACITY = intPreferencesKey("glass_opacity_percent")
        val FONT_SCALE = intPreferencesKey("font_scale_percent")
        val LOCK_MODE = stringPreferencesKey("lock_mode")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val BIOMETRIC = booleanPreferencesKey("biometric_enabled")
        val AUTO_FALLBACK = booleanPreferencesKey("auto_fallback_enabled")
        val MAX_LOCK_ATTEMPTS = intPreferencesKey("max_lock_attempts")
        val LOCK_TIMEOUT = intPreferencesKey("lock_timeout_seconds")
        val LAST_BG = longPreferencesKey("last_bg_ms")
        val HIDE_BALANCES = booleanPreferencesKey("hide_balances")
        val REMINDERS = booleanPreferencesKey("reminders_enabled")
        val SHOW_CHARTS = booleanPreferencesKey("show_charts")
        val SHOW_BILLS = booleanPreferencesKey("show_bills")
        val SHOW_LOANS = booleanPreferencesKey("show_loans")
        val SHOW_BUDGET = booleanPreferencesKey("show_budget")
        val SHOW_SAVINGS = booleanPreferencesKey("show_savings")
        val SHOW_CURRENCIES = booleanPreferencesKey("show_currencies")
        val SHOW_RENT = booleanPreferencesKey("show_rent")
        val ONLINE_RATES = booleanPreferencesKey("online_rates_enabled")
        val LAST_RATE_SYNC = longPreferencesKey("last_rate_sync_ms")
        val BALANCE_CARD_STYLE = stringPreferencesKey("balance_card_style")
        val NOTIF_SOUND_ENABLED = booleanPreferencesKey("notif_sound_enabled")
        val NOTIF_SOUND_URI = stringPreferencesKey("notif_sound_uri")
        val NOTIF_SOUND_NAME = stringPreferencesKey("notif_sound_name")
        val NOTIF_VIBRATE = booleanPreferencesKey("notif_vibrate")
        val VIRTUAL_CARD_DIGITS = stringPreferencesKey("virtual_card_digits")
        val VIRTUAL_CARD_CVV = stringPreferencesKey("virtual_card_cvv")
        val VIRTUAL_CARD_EXPIRY = stringPreferencesKey("virtual_card_expiry")
    }

    val settingsFlow: Flow<UserSettings> = context.settingsDataStore.data.map { p ->
        val pinHash = p[Keys.PIN_HASH]
        val bio = p[Keys.BIOMETRIC] ?: false
        val rawLock = p[Keys.LOCK_MODE]
        val lockMode = when {
            rawLock != null -> runCatching { LockMode.valueOf(rawLock) }.getOrDefault(LockMode.OFF)
            !pinHash.isNullOrBlank() && bio -> LockMode.PIN_AND_BIOMETRIC
            !pinHash.isNullOrBlank() -> LockMode.PIN
            bio -> LockMode.BIOMETRIC
            else -> LockMode.OFF
        }

        UserSettings(
            language = p[Keys.LANGUAGE] ?: "bn",
            baseCurrency = p[Keys.BASE_CURRENCY] ?: "BDT",
            defaultCountry = p[Keys.DEFAULT_COUNTRY] ?: "BD",
            useBengaliDigits = p[Keys.BENGALI_DIGITS] ?: ((p[Keys.LANGUAGE] ?: "bn") == "bn"),
            dateFormat = p[Keys.DATE_FORMAT] ?: "dd MMM yyyy",
            themeMode = runCatching { AppThemeMode.valueOf(p[Keys.THEME_MODE] ?: "LIGHT") }.getOrDefault(AppThemeMode.LIGHT),
            accent = runCatching { AppAccent.valueOf(p[Keys.ACCENT] ?: "ROYAL_BLUE") }.getOrDefault(AppAccent.ROYAL_BLUE),
            bgStyle = runCatching { BgStyle.valueOf(p[Keys.BG_STYLE] ?: "GRADIENT") }.getOrDefault(BgStyle.GRADIENT),
            bgColorPreset = runCatching { BgColorPreset.valueOf(p[Keys.BG_COLOR] ?: "ROYAL_OCEAN") }.getOrDefault(BgColorPreset.ROYAL_OCEAN),
            bgTexturePreset = runCatching { BgTexturePreset.valueOf(p[Keys.BG_TEXTURE] ?: "SILK_MESH") }.getOrDefault(BgTexturePreset.SILK_MESH),
            customBgPhotoPath = p[Keys.BG_PHOTO],
            blurIntensity = (p[Keys.BLUR_INTENSITY] ?: 22).coerceIn(0, 40),
            glassOpacityPercent = (p[Keys.GLASS_OPACITY] ?: 72).coerceIn(45, 95),
            fontScalePercent = (p[Keys.FONT_SCALE] ?: 100).coerceIn(85, 125),
            lockMode = lockMode,
            pinHash = pinHash,
            pinSalt = p[Keys.PIN_SALT],
            biometricEnabled = bio || lockMode.usesBiometric(),
            autoFallbackEnabled = p[Keys.AUTO_FALLBACK] ?: true,
            maxLockAttempts = (p[Keys.MAX_LOCK_ATTEMPTS] ?: 4).coerceIn(4, 5),
            lockTimeoutSeconds = p[Keys.LOCK_TIMEOUT] ?: 60,
            lastBackgroundAtMs = p[Keys.LAST_BG] ?: 0L,
            hideBalances = p[Keys.HIDE_BALANCES] ?: false,
            remindersEnabled = p[Keys.REMINDERS] ?: true,
            showChartsOnDashboard = p[Keys.SHOW_CHARTS] ?: true,
            showUpcomingBillsOnDashboard = p[Keys.SHOW_BILLS] ?: true,
            showLoansOnDashboard = p[Keys.SHOW_LOANS] ?: true,
            showBudgetOnDashboard = p[Keys.SHOW_BUDGET] ?: true,
            showSavingsOnDashboard = p[Keys.SHOW_SAVINGS] ?: true,
            showCurrencyBalancesOnDashboard = p[Keys.SHOW_CURRENCIES] ?: true,
            showPendingRentOnDashboard = p[Keys.SHOW_RENT] ?: true,
            onlineRatesEnabled = p[Keys.ONLINE_RATES] ?: true,
            lastRateSyncMs = p[Keys.LAST_RATE_SYNC] ?: 0L,
            balanceCardStyle = runCatching {
                BalanceCardStyle.valueOf(p[Keys.BALANCE_CARD_STYLE] ?: BalanceCardStyle.VISA.name)
            }.getOrDefault(BalanceCardStyle.VISA),
            notificationSoundEnabled = p[Keys.NOTIF_SOUND_ENABLED] ?: true,
            notificationSoundUri = p[Keys.NOTIF_SOUND_URI],
            notificationSoundName = p[Keys.NOTIF_SOUND_NAME] ?: "System Default",
            notificationVibrate = p[Keys.NOTIF_VIBRATE] ?: true,
            virtualCardDigits = p[Keys.VIRTUAL_CARD_DIGITS] ?: "",
            virtualCardCvv = p[Keys.VIRTUAL_CARD_CVV] ?: "",
            virtualCardExpiry = p[Keys.VIRTUAL_CARD_EXPIRY] ?: "12/30"
        )
    }

    suspend fun setLanguage(lang: String) {
        context.settingsDataStore.edit {
            it[Keys.LANGUAGE] = lang
            it[Keys.BENGALI_DIGITS] = (lang == "bn")
        }
    }

    suspend fun setBaseCurrency(code: String) {
        context.settingsDataStore.edit { it[Keys.BASE_CURRENCY] = code }
    }

    suspend fun setDefaultCountry(countryCode: String, currencyCode: String? = null) {
        context.settingsDataStore.edit {
            it[Keys.DEFAULT_COUNTRY] = countryCode
            if (currencyCode != null) it[Keys.BASE_CURRENCY] = currencyCode
        }
    }

    suspend fun setUseBengaliDigits(use: Boolean) {
        context.settingsDataStore.edit { it[Keys.BENGALI_DIGITS] = use }
    }

    suspend fun setDateFormat(format: String) {
        context.settingsDataStore.edit { it[Keys.DATE_FORMAT] = format }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccent(accent: AppAccent) {
        context.settingsDataStore.edit { it[Keys.ACCENT] = accent.name }
    }

    suspend fun setBgStyle(style: BgStyle) {
        context.settingsDataStore.edit { it[Keys.BG_STYLE] = style.name }
    }

    suspend fun setBgColorPreset(preset: BgColorPreset) {
        context.settingsDataStore.edit {
            it[Keys.BG_COLOR] = preset.name
            it[Keys.BG_STYLE] = BgStyle.GRADIENT.name
        }
    }

    suspend fun setBgTexturePreset(preset: BgTexturePreset) {
        context.settingsDataStore.edit {
            it[Keys.BG_TEXTURE] = preset.name
            it[Keys.BG_STYLE] = BgStyle.TEXTURE.name
        }
    }

    suspend fun setCustomBgPhoto(path: String?) {
        context.settingsDataStore.edit {
            if (path.isNullOrBlank()) {
                it.remove(Keys.BG_PHOTO)
                it[Keys.BG_STYLE] = BgStyle.GRADIENT.name
            } else {
                it[Keys.BG_PHOTO] = path
                it[Keys.BG_STYLE] = BgStyle.PHOTO.name
            }
        }
    }

    suspend fun setBlurIntensity(blur: Int) {
        context.settingsDataStore.edit { it[Keys.BLUR_INTENSITY] = blur.coerceIn(0, 40) }
    }

    suspend fun setGlassOpacity(percent: Int) {
        context.settingsDataStore.edit { it[Keys.GLASS_OPACITY] = percent.coerceIn(45, 95) }
    }

    suspend fun setFontScalePercent(percent: Int) {
        context.settingsDataStore.edit { it[Keys.FONT_SCALE] = percent.coerceIn(85, 125) }
    }

    suspend fun setLockMode(mode: LockMode) {
        context.settingsDataStore.edit {
            it[Keys.LOCK_MODE] = mode.name
            it[Keys.BIOMETRIC] = mode.usesBiometric()
            if (mode == LockMode.OFF) {
                it.remove(Keys.PIN_HASH)
                it.remove(Keys.PIN_SALT)
            }
        }
    }

    suspend fun setPin(hash: String?, salt: String?, keepBiometric: Boolean = false, preferFace: Boolean = false) {
        context.settingsDataStore.edit {
            if (hash == null || salt == null) {
                it.remove(Keys.PIN_HASH)
                it.remove(Keys.PIN_SALT)
                it[Keys.LOCK_MODE] = when {
                    keepBiometric && preferFace -> LockMode.FACE.name
                    keepBiometric -> LockMode.BIOMETRIC.name
                    else -> LockMode.OFF.name
                }
                it[Keys.BIOMETRIC] = keepBiometric
            } else {
                it[Keys.PIN_HASH] = hash
                it[Keys.PIN_SALT] = salt
                it[Keys.LOCK_MODE] = when {
                    keepBiometric && preferFace -> LockMode.PIN_AND_FACE.name
                    keepBiometric -> LockMode.PIN_AND_BIOMETRIC.name
                    else -> LockMode.PIN.name
                }
                it[Keys.BIOMETRIC] = keepBiometric
            }
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.settingsDataStore.edit {
            it[Keys.BIOMETRIC] = enabled
            val hasPin = !it[Keys.PIN_HASH].isNullOrBlank()
            it[Keys.LOCK_MODE] = when {
                enabled && hasPin -> LockMode.PIN_AND_BIOMETRIC.name
                enabled && !hasPin -> LockMode.BIOMETRIC.name
                !enabled && hasPin -> LockMode.PIN.name
                else -> LockMode.OFF.name
            }
        }
    }

    suspend fun setAutoFallbackEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_FALLBACK] = enabled }
    }

    suspend fun setMaxLockAttempts(attempts: Int) {
        context.settingsDataStore.edit { it[Keys.MAX_LOCK_ATTEMPTS] = attempts.coerceIn(4, 5) }
    }

    suspend fun setHideBalances(hide: Boolean) {
        context.settingsDataStore.edit { it[Keys.HIDE_BALANCES] = hide }
    }

    suspend fun setLockTimeoutSeconds(seconds: Int) {
        context.settingsDataStore.edit { it[Keys.LOCK_TIMEOUT] = seconds }
    }

    suspend fun setLastBackgroundAtMs(ms: Long) {
        context.settingsDataStore.edit { it[Keys.LAST_BG] = ms }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.REMINDERS] = enabled }
    }

    suspend fun setOnlineRatesEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.ONLINE_RATES] = enabled }
    }

    suspend fun setLastRateSyncMs(ms: Long) {
        context.settingsDataStore.edit { it[Keys.LAST_RATE_SYNC] = ms }
    }

    suspend fun setBalanceCardStyle(style: BalanceCardStyle) {
        context.settingsDataStore.edit { it[Keys.BALANCE_CARD_STYLE] = style.name }
    }

    suspend fun setNotificationSoundEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.NOTIF_SOUND_ENABLED] = enabled }
    }

    suspend fun setNotificationSound(uri: String?, name: String) {
        context.settingsDataStore.edit {
            if (uri.isNullOrBlank()) it.remove(Keys.NOTIF_SOUND_URI)
            else it[Keys.NOTIF_SOUND_URI] = uri
            it[Keys.NOTIF_SOUND_NAME] = name.ifBlank { "System Default" }
            it[Keys.NOTIF_SOUND_ENABLED] = true
        }
    }

    suspend fun setNotificationVibrate(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.NOTIF_VIBRATE] = enabled }
    }

    suspend fun ensureVirtualCardDetails(): Triple<String, String, String> {
        var result = Triple("", "", "12/30")
        context.settingsDataStore.edit { p ->
            var digits = p[Keys.VIRTUAL_CARD_DIGITS].orEmpty()
            var cvv = p[Keys.VIRTUAL_CARD_CVV].orEmpty()
            var expiry = p[Keys.VIRTUAL_CARD_EXPIRY].orEmpty()
            if (digits.length != 16 || cvv.length != 3 || expiry.isBlank()) {
                val rnd = java.security.SecureRandom()
                if (digits.length != 16) {
                    val rest = (1..11).joinToString("") { rnd.nextInt(10).toString() }
                    digits = "4532" + rest + "7"
                }
                if (cvv.length != 3) {
                    cvv = String.format("%03d", 100 + rnd.nextInt(900))
                }
                if (expiry.isBlank()) {
                    val cal = java.util.Calendar.getInstance()
                    val mm = String.format("%02d", (cal.get(java.util.Calendar.MONTH) + 1).coerceIn(1, 12))
                    val yy = ((cal.get(java.util.Calendar.YEAR) + 4) % 100)
                    expiry = "$mm/${String.format("%02d", yy)}"
                }
                p[Keys.VIRTUAL_CARD_DIGITS] = digits
                p[Keys.VIRTUAL_CARD_CVV] = cvv
                p[Keys.VIRTUAL_CARD_EXPIRY] = expiry
            }
            result = Triple(digits, cvv, expiry)
        }
        return result
    }

    suspend fun updateDashboardToggle(key: String, value: Boolean) {
        context.settingsDataStore.edit {
            when (key) {
                "charts" -> it[Keys.SHOW_CHARTS] = value
                "bills" -> it[Keys.SHOW_BILLS] = value
                "loans" -> it[Keys.SHOW_LOANS] = value
                "budget" -> it[Keys.SHOW_BUDGET] = value
                "savings" -> it[Keys.SHOW_SAVINGS] = value
                "currencies" -> it[Keys.SHOW_CURRENCIES] = value
                "rent" -> it[Keys.SHOW_RENT] = value
            }
        }
    }

    suspend fun clearAll() {
        context.settingsDataStore.edit { it.clear() }
    }
}
