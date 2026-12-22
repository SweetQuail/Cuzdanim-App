package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

@Immutable
data class LedgerExtendedColors(
    val income: Color,
    val incomeContainer: Color,
    val onIncomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val onExpenseContainer: Color,
    val transfer: Color,
    val transferContainer: Color,
    val onTransferContainer: Color,
    val accentGold: Color,
    val goldContainer: Color,
    val onGoldContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val onHero: Color,
    val onHeroMuted: Color,
)

private val LightExtendedColors = LedgerExtendedColors(
    income = IncomeGreen,
    incomeContainer = IncomeGreenSoft,
    onIncomeContainer = OnIncomeGreenSoft,
    expense = CoralExpense,
    expenseContainer = CoralExpenseSoft,
    onExpenseContainer = OnCoralExpenseSoft,
    transfer = TransferBlue,
    transferContainer = TransferBlueSoft,
    onTransferContainer = OnTransferBlueSoft,
    accentGold = WarmGold,
    goldContainer = WarmGoldSoft,
    onGoldContainer = OnWarmGoldSoft,
    heroStart = NavyPrimary,
    heroEnd = NavyPrimaryDeep,
    onHero = Color(0xFFFFFFFF),
    onHeroMuted = Color(0xCCFFFFFF),
)

private val DarkExtendedColors = LedgerExtendedColors(
    income = DarkIncomeGreen,
    incomeContainer = DarkIncomeSoft,
    onIncomeContainer = Color(0xFFB7F2DA),
    expense = DarkCoral,
    expenseContainer = DarkCoralSoft,
    onExpenseContainer = Color(0xFFFFCFC9),
    transfer = DarkTransferBlue,
    transferContainer = DarkTransferSoft,
    onTransferContainer = Color(0xFFCDE5FF),
    accentGold = DarkGold,
    goldContainer = DarkGoldSoft,
    onGoldContainer = Color(0xFFC4F0FC),
    heroStart = Color(0xFF1D3363),
    heroEnd = Color(0xFF101D3B),
    onHero = Color(0xFFF3F6FC),
    onHeroMuted = Color(0xB8DCE4F5),
)

val LocalLedgerColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = Color.White,
    primaryContainer = IndigoContainer,
    onPrimaryContainer = OnIndigoContainer,
    secondary = WarmGold,
    onSecondary = Color.White,
    secondaryContainer = WarmGoldSoft,
    onSecondaryContainer = OnWarmGoldSoft,
    tertiary = TransferBlue,
    onTertiary = Color.White,
    background = AlabasterCanvas,
    onBackground = InkSlate,
    surface = CrispWhite,
    onSurface = InkSlate,
    surfaceVariant = SoftStone,
    onSurfaceVariant = MutedWarmGray,
    surfaceContainerLowest = CrispWhite,
    surfaceContainerLow = Color(0xFFF9FAFD),
    surfaceContainer = SoftStone,
    surfaceContainerHigh = StoneSurfaceHigh,
    surfaceContainerHighest = Color(0xFFD9DFEB),
    outline = SubtleOutline,
    outlineVariant = SoftOutlineVariant,
    error = CoralExpense,
    onError = Color.White,
    errorContainer = CoralExpenseSoft,
    onErrorContainer = OnCoralExpenseSoft,
)

private val DarkColorScheme = darkColorScheme(
    primary = IndigoPrimaryDark,
    onPrimary = OnIndigoPrimaryDark,
    primaryContainer = DarkIndigoContainer,
    onPrimaryContainer = OnDarkIndigoContainer,
    secondary = DarkGold,
    onSecondary = Color(0xFF062936),
    secondaryContainer = DarkGoldSoft,
    onSecondaryContainer = Color(0xFFC4F0FC),
    tertiary = DarkTransferBlue,
    onTertiary = Color(0xFF0A2847),
    background = DarkCanvas,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkMuted,
    surfaceContainerLowest = Color(0xFF090D15),
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceElevated,
    surfaceContainerHigh = DarkSurfaceHighest,
    surfaceContainerHighest = Color(0xFF2D384F),
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkCoral,
    onError = Color(0xFF470D08),
    errorContainer = DarkCoralSoft,
    onErrorContainer = Color(0xFFFFCFC9),
)

val LedgerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Composable
fun CuzdanimTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalLedgerColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = LedgerShapes,
            content = content,
        )
    }
}

object LedgerTheme {
    val extended: LedgerExtendedColors
        @Composable get() = LocalLedgerColors.current
}

@Composable
fun ledgerSwitchColors(): SwitchColors {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (isDark) {
        SwitchDefaults.colors(
            checkedThumbColor = Color(0xFF0A1D42),
            checkedTrackColor = MaterialTheme.colorScheme.primary,
            checkedBorderColor = MaterialTheme.colorScheme.primary,
            uncheckedThumbColor = Color(0xFFDCE3F2),
            uncheckedTrackColor = Color(0xFF1A2233),
            uncheckedBorderColor = Color(0xFF6B7999),
            disabledCheckedThumbColor = Color(0xFF162748),
            disabledCheckedTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
            disabledUncheckedThumbColor = Color(0xFF6F7A91),
            disabledUncheckedTrackColor = Color(0xFF141A27),
            disabledUncheckedBorderColor = Color(0xFF39435A),
        )
    } else {
        SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = MaterialTheme.colorScheme.primary,
            checkedBorderColor = MaterialTheme.colorScheme.primary,
            uncheckedThumbColor = Color(0xFF5A6478),
            uncheckedTrackColor = Color(0xFFE7ECF5),
            uncheckedBorderColor = Color(0xFF8C97AD),
        )
    }
}

