package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.prefs.AppAccent
import com.example.data.prefs.AppThemeMode

@Immutable
data class FinanceColors(
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val gold: Color,
    val goldContainer: Color,
    val navy: Color,
    val navyDeep: Color,
    val warning: Color,
    val warningContainer: Color,
    val isDark: Boolean
)

val LocalFinanceColors = staticCompositionLocalOf {
    FinanceColors(
        income = IncomeGreen,
        incomeContainer = IncomeGreenSoft,
        expense = ExpenseRed,
        expenseContainer = ExpenseRedSoft,
        gold = GoldAccent,
        goldContainer = GoldSoft,
        navy = DeepNavyMid,
        navyDeep = DeepNavy,
        warning = WarningAmber,
        warningContainer = WarningAmberSoft,
        isDark = false
    )
}

val NoteBookShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NoteBookMiniTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    accent: AppAccent = AppAccent.ROYAL_BLUE,
    fontScalePercent: Int = 100,
    content: @Composable () -> Unit
) {
    val primary = when (accent) {
        AppAccent.ROYAL_BLUE -> RoyalBlue
        AppAccent.EMERALD_GOLD -> EmeraldPrimary
        AppAccent.SAPPHIRE_AMBER -> SapphirePrimary
        AppAccent.CRIMSON_GOLD -> CrimsonPrimary
        AppAccent.VIOLET_GLASS -> Color(0xFF5E35B1)
    }
    val secondary = when (accent) {
        AppAccent.ROYAL_BLUE -> DeepNavyMid
        AppAccent.EMERALD_GOLD -> EmeraldSecondary
        AppAccent.SAPPHIRE_AMBER -> DeepNavy
        AppAccent.CRIMSON_GOLD -> CrimsonSecondary
        AppAccent.VIOLET_GLASS -> Color(0xFF311B92)
    }

    val isDark = themeMode != AppThemeMode.LIGHT
    val colorScheme: ColorScheme = when (themeMode) {
        AppThemeMode.LIGHT -> lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = RoyalBlueSoft,
            onPrimaryContainer = DeepNavy,
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = GoldSoft,
            onSecondaryContainer = DeepNavy,
            tertiary = GoldAccent,
            onTertiary = DeepNavy,
            tertiaryContainer = GoldSoft,
            onTertiaryContainer = GoldDeep,
            background = Color.Transparent,
            onBackground = LightOnSurface,
            surface = LightSurface,
            onSurface = LightOnSurface,
            surfaceVariant = LightSurfaceVariant,
            onSurfaceVariant = LightOnSurfaceMuted,
            outline = LightOutline,
            error = ExpenseRed,
            errorContainer = ExpenseRedSoft,
            onErrorContainer = ExpenseRed
        )
        AppThemeMode.DARK -> darkColorScheme(
            primary = if (accent == AppAccent.ROYAL_BLUE) Color(0xFF6BA6FF) else primary,
            onPrimary = DeepNavy,
            primaryContainer = Color(0xFF1A3A73),
            onPrimaryContainer = Color(0xFFD6E4FF),
            secondary = GoldLight,
            onSecondary = DeepNavy,
            secondaryContainer = Color(0xFF3F3108),
            onSecondaryContainer = GoldLight,
            tertiary = GoldAccent,
            onTertiary = DeepNavy,
            background = Color.Transparent,
            onBackground = DarkOnSurface,
            surface = DarkSurface,
            onSurface = DarkOnSurface,
            surfaceVariant = DarkSurfaceVariant,
            onSurfaceVariant = DarkOnSurfaceMuted,
            outline = DarkOutline,
            error = ExpenseRedDark,
            errorContainer = Color(0xFF3D1318),
            onErrorContainer = ExpenseRedDark
        )
        AppThemeMode.AMOLED -> darkColorScheme(
            primary = Color(0xFF73ADFF),
            onPrimary = Color.Black,
            primaryContainer = Color(0xFF132C59),
            onPrimaryContainer = Color(0xFFD8E7FF),
            secondary = GoldLight,
            onSecondary = Color.Black,
            secondaryContainer = Color(0xFF332704),
            onSecondaryContainer = GoldLight,
            tertiary = GoldAccent,
            onTertiary = Color.Black,
            background = Color.Transparent,
            onBackground = DarkOnSurface,
            surface = AmoledSurface,
            onSurface = DarkOnSurface,
            surfaceVariant = AmoledSurfaceVariant,
            onSurfaceVariant = DarkOnSurfaceMuted,
            outline = Color(0xFF243047),
            error = ExpenseRedDark,
            errorContainer = Color(0xFF330F14),
            onErrorContainer = ExpenseRedDark
        )
    }

    val financeColors = if (isDark) {
        FinanceColors(
            income = IncomeGreenDark,
            incomeContainer = Color(0xFF10331D),
            expense = ExpenseRedDark,
            expenseContainer = Color(0xFF3A1418),
            gold = GoldLight,
            goldContainer = Color(0xFF3B2E08),
            navy = Color(0xFF142B59),
            navyDeep = if (themeMode == AppThemeMode.AMOLED) Color.Black else Color(0xFF060E1F),
            warning = Color(0xFFFFB74D),
            warningContainer = Color(0xFF3B2505),
            isDark = true
        )
    } else {
        FinanceColors(
            income = IncomeGreen,
            incomeContainer = IncomeGreenSoft,
            expense = ExpenseRed,
            expenseContainer = ExpenseRedSoft,
            gold = GoldAccent,
            goldContainer = GoldSoft,
            navy = DeepNavyMid,
            navyDeep = DeepNavy,
            warning = WarningAmber,
            warningContainer = WarningAmberSoft,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalFinanceColors provides financeColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildNoteBookTypography(fontScalePercent / 100f),
            shapes = NoteBookShapes,
            content = content
        )
    }
}

@Composable
fun MyApplicationTheme(content: @Composable () -> Unit) {
    NoteBookMiniTheme(content = content)
}
