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
    val primaryLight = when (accent) {
        AppAccent.ROYAL_BLUE -> RoyalBlue
        AppAccent.EMERALD_GOLD -> EmeraldPrimary
        AppAccent.SAPPHIRE_AMBER -> SapphirePrimary
        AppAccent.CRIMSON_GOLD -> CrimsonPrimary
        AppAccent.VIOLET_GLASS -> Color(0xFF5E35B1)
    }
    val primaryDark = when (accent) {
        AppAccent.ROYAL_BLUE -> Color(0xFF6BA6FF)
        AppAccent.EMERALD_GOLD -> Color(0xFF4ADE80)
        AppAccent.SAPPHIRE_AMBER -> Color(0xFF818CF8)
        AppAccent.CRIMSON_GOLD -> Color(0xFFFB7185)
        AppAccent.VIOLET_GLASS -> Color(0xFFC084FC)
    }
    val containerLight = when (accent) {
        AppAccent.ROYAL_BLUE -> RoyalBlueSoft
        AppAccent.EMERALD_GOLD -> Color(0xFFD1FAE5)
        AppAccent.SAPPHIRE_AMBER -> Color(0xFFE0E7FF)
        AppAccent.CRIMSON_GOLD -> Color(0xFFFFE4E6)
        AppAccent.VIOLET_GLASS -> Color(0xFFEDE9FE)
    }
    val containerDark = when (accent) {
        AppAccent.ROYAL_BLUE -> Color(0xFF1A3A73)
        AppAccent.EMERALD_GOLD -> Color(0xFF0A3D31)
        AppAccent.SAPPHIRE_AMBER -> Color(0xFF1E295E)
        AppAccent.CRIMSON_GOLD -> Color(0xFF4A1324)
        AppAccent.VIOLET_GLASS -> Color(0xFF331B5C)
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
            primary = primaryLight,
            onPrimary = Color.White,
            primaryContainer = containerLight,
            onPrimaryContainer = secondary,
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
            primary = primaryDark,
            onPrimary = DeepNavy,
            primaryContainer = containerDark,
            onPrimaryContainer = Color(0xFFF1F5F9),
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
            primary = primaryDark,
            onPrimary = Color.Black,
            primaryContainer = containerDark,
            onPrimaryContainer = Color(0xFFF8FAFC),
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
            outline = primaryDark.copy(alpha = 0.25f),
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
            navy = secondary,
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
            navy = secondary,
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
