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
enum class AppAccent { ROYAL_BLUE, EMERALD_GOLD, SAPPHIRE_AMBER, CRIMSON_GOLD }

data class UserSettings(
    val language: String = "bn", // "bn" or "en"
    val baseCurrency: String = "BDT",
    val defaultCountry: String = "BD",
    val useBengaliDigits: Boolean = true,
    val dateFormat: String = "dd MMM yyyy",
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val accent: AppAccent = AppAccent.ROYAL_BLUE,
    val fontScalePercent: Int = 100, // 90, 100, 110, 120
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val biometricEnabled: Boolean = false,
    val lockTimeoutSeconds: Int = 60,
    val lastBackgroundAtMs: Long = 0L,
    val remindersEnabled: Boolean = true,
    val showChartsOnDashboard: Boolean = true,
    val showUpcomingBillsOnDashboard: Boolean = true,
    val showLoansOnDashboard: Boolean = true,
    val showBudgetOnDashboard: Boolean = true,
    val showSavingsOnDashboard: Boolean = true,
    val showCurrencyBalancesOnDashboard: Boolean = true,
    val showPendingRentOnDashboard: Boolean = true,
    val onlineRatesEnabled: Boolean = false // Strictly disabled by default per offline rules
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
        val FONT_SCALE = intPreferencesKey("font_scale_percent")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val BIOMETRIC = booleanPreferencesKey("biometric_enabled")
        val LOCK_TIMEOUT = intPreferencesKey("lock_timeout_seconds")
        val LAST_BG = longPreferencesKey("last_bg_ms")
        val REMINDERS = booleanPreferencesKey("reminders_enabled")
        val SHOW_CHARTS = booleanPreferencesKey("show_charts")
        val SHOW_BILLS = booleanPreferencesKey("show_bills")
        val SHOW_LOANS = booleanPreferencesKey("show_loans")
        val SHOW_BUDGET = booleanPreferencesKey("show_budget")
        val SHOW_SAVINGS = booleanPreferencesKey("show_savings")
        val SHOW_CURRENCIES = booleanPreferencesKey("show_currencies")
        val SHOW_RENT = booleanPreferencesKey("show_rent")
    }

    val settingsFlow: Flow<UserSettings> = context.settingsDataStore.data.map { p ->
        UserSettings(
            language = p[Keys.LANGUAGE] ?: "bn",
            baseCurrency = p[Keys.BASE_CURRENCY] ?: "BDT",
            defaultCountry = p[Keys.DEFAULT_COUNTRY] ?: "BD",
            useBengaliDigits = p[Keys.BENGALI_DIGITS] ?: ((p[Keys.LANGUAGE] ?: "bn") == "bn"),
            dateFormat = p[Keys.DATE_FORMAT] ?: "dd MMM yyyy",
            themeMode = runCatching { AppThemeMode.valueOf(p[Keys.THEME_MODE] ?: "LIGHT") }.getOrDefault(AppThemeMode.LIGHT),
            accent = runCatching { AppAccent.valueOf(p[Keys.ACCENT] ?: "ROYAL_BLUE") }.getOrDefault(AppAccent.ROYAL_BLUE),
            fontScalePercent = (p[Keys.FONT_SCALE] ?: 100).coerceIn(85, 130),
            pinHash = p[Keys.PIN_HASH],
            pinSalt = p[Keys.PIN_SALT],
            biometricEnabled = p[Keys.BIOMETRIC] ?: false,
            lockTimeoutSeconds = p[Keys.LOCK_TIMEOUT] ?: 60,
            lastBackgroundAtMs = p[Keys.LAST_BG] ?: 0L,
            remindersEnabled = p[Keys.REMINDERS] ?: true,
            showChartsOnDashboard = p[Keys.SHOW_CHARTS] ?: true,
            showUpcomingBillsOnDashboard = p[Keys.SHOW_BILLS] ?: true,
            showLoansOnDashboard = p[Keys.SHOW_LOANS] ?: true,
            showBudgetOnDashboard = p[Keys.SHOW_BUDGET] ?: true,
            showSavingsOnDashboard = p[Keys.SHOW_SAVINGS] ?: true,
            showCurrencyBalancesOnDashboard = p[Keys.SHOW_CURRENCIES] ?: true,
            showPendingRentOnDashboard = p[Keys.SHOW_RENT] ?: true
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

    suspend fun setFontScalePercent(percent: Int) {
        context.settingsDataStore.edit { it[Keys.FONT_SCALE] = percent.coerceIn(85, 130) }
    }

    suspend fun setPin(hash: String?, salt: String?) {
        context.settingsDataStore.edit {
            if (hash == null || salt == null) {
                it.remove(Keys.PIN_HASH)
                it.remove(Keys.PIN_SALT)
                it[Keys.BIOMETRIC] = false
            } else {
                it[Keys.PIN_HASH] = hash
                it[Keys.PIN_SALT] = salt
            }
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.BIOMETRIC] = enabled }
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
