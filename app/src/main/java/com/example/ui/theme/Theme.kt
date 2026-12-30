package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class SemanticFinanceColors(
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val balance: Color,
    val balanceContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val cardBorder: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val heroAccent: Color,
    val cardShadowElevation: Dp,
    val isSoftPremium: Boolean = false
)

private val LightSemanticColors = SemanticFinanceColors(
    income = EmeraldPrimary,
    incomeContainer = EmeraldContainer,
    expense = CoralExpense,
    expenseContainer = CoralContainer,
    balance = SapphireSecondary,
    balanceContainer = SapphireContainer,
    warning = AmberWarning,
    warningContainer = AmberContainer,
    cardBorder = LightOutline,
    heroStart = EmeraldPrimary,
    heroEnd = Color(0xFF1F8762),
    heroAccent = Color(0xFFFDE68A),
    cardShadowElevation = 0.dp,
    isSoftPremium = false
)

private val DarkSemanticColors = SemanticFinanceColors(
    income = DarkEmeraldPrimary,
    incomeContainer = DarkEmeraldContainer,
    expense = DarkCoralExpense,
    expenseContainer = DarkCoralContainer,
    balance = DarkSapphireSecondary,
    balanceContainer = DarkSapphireContainer,
    warning = DarkAmberWarning,
    warningContainer = DarkAmberContainer,
    cardBorder = DarkOutline,
    heroStart = Color(0xFF163D30),
    heroEnd = Color(0xFF215B47),
    heroAccent = Color(0xFFF5D88A),
    cardShadowElevation = 0.dp,
    isSoftPremium = false
)

val LocalFinanceColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColors = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = OnEmeraldContainer,
    secondary = SapphireSecondary,
    onSecondary = Color.White,
    secondaryContainer = SapphireContainer,
    onSecondaryContainer = OnSapphireContainer,
    tertiary = AmberWarning,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = OnAmberContainer,
    error = CoralExpense,
    onError = Color.White,
    errorContainer = CoralContainer,
    onErrorContainer = OnCoralContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutline
)

private val DarkColors = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = Color(0xFF032116),
    primaryContainer = DarkEmeraldContainer,
    onPrimaryContainer = DarkOnEmeraldContainer,
    secondary = DarkSapphireSecondary,
    onSecondary = Color(0xFF062038),
    secondaryContainer = DarkSapphireContainer,
    onSecondaryContainer = DarkOnSapphireContainer,
    tertiary = DarkAmberWarning,
    onTertiary = Color(0xFF331B00),
    tertiaryContainer = DarkAmberContainer,
    onTertiaryContainer = DarkOnAmberContainer,
    error = DarkCoralExpense,
    onError = Color(0xFF380808),
    errorContainer = DarkCoralContainer,
    onErrorContainer = DarkOnCoralContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutline
)

enum class AppThemeMode {
    LIGHT,
    SOFT,
    DARK
}

private val SoftSemanticColors = SemanticFinanceColors(
    income = SoftTealPrimary,
    incomeContainer = SoftTealContainer,
    expense = SoftCoralExpense,
    expenseContainer = SoftCoralContainer,
    balance = SoftSapphireSecondary,
    balanceContainer = SoftSapphireContainer,
    warning = SoftAmberWarning,
    warningContainer = SoftAmberContainer,
    cardBorder = SoftOutline,
    heroStart = SoftHeroStart,
    heroEnd = SoftHeroEnd,
    heroAccent = SoftHeroAccent,
    cardShadowElevation = 2.dp,
    isSoftPremium = true
)

private val SoftColors = lightColorScheme(
    primary = SoftTealPrimary,
    onPrimary = Color(0xFFFFFCF6),
    primaryContainer = SoftTealContainer,
    onPrimaryContainer = OnSoftTealContainer,
    secondary = SoftSapphireSecondary,
    onSecondary = Color(0xFFFFFCF6),
    secondaryContainer = SoftSapphireContainer,
    onSecondaryContainer = OnSoftSapphireContainer,
    tertiary = SoftAmberWarning,
    onTertiary = Color(0xFFFFFCF6),
    tertiaryContainer = SoftAmberContainer,
    onTertiaryContainer = OnSoftAmberContainer,
    error = SoftCoralExpense,
    onError = Color(0xFFFFFCF6),
    errorContainer = SoftCoralContainer,
    onErrorContainer = OnSoftCoralContainer,
    background = SoftBackground,
    onBackground = SoftOnBackground,
    surface = SoftSurface,
    onSurface = SoftOnSurface,
    surfaceVariant = SoftSurfaceVariant,
    onSurfaceVariant = SoftOnSurfaceVariant,
    outline = SoftOutline,
    outlineVariant = SoftOutline
)

val FamilyFinanceShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FamilyFinanceTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        AppThemeMode.DARK -> DarkColors
        AppThemeMode.SOFT -> SoftColors
        AppThemeMode.LIGHT -> LightColors
    }
    val semanticColors = when (themeMode) {
        AppThemeMode.DARK -> DarkSemanticColors
        AppThemeMode.SOFT -> SoftSemanticColors
        AppThemeMode.LIGHT -> LightSemanticColors
    }
    val typography = if (themeMode == AppThemeMode.SOFT) SoftPremiumTypography else FamilyFinanceTypography
    CompositionLocalProvider(LocalFinanceColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = FamilyFinanceShapes,
            content = content
        )
    }
}

val MaterialTheme.financeColors: SemanticFinanceColors
    @Composable get() = LocalFinanceColors.current
