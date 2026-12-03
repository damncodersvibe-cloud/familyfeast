package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

@Immutable
data class FamilyFeastExtendedColors(
    val isDark: Boolean,
    val primaryPressed: Color,
    val secondarySurface: Color,
    val onSecondarySurface: Color,
    val elevatedSurface: Color,
    val warmAccent: Color,
    val onWarmAccent: Color,
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    // Semantic aliases preserved for existing components (mapped cleanly to the botanical palette)
    val aiAccent: Color,
    val onAiAccent: Color,
    val limeAccent: Color,
    val onLimeAccent: Color,
    val lavenderCard: Color,
    val limeCard: Color,
    val honeyCard: Color,
    val coralCard: Color,
    val onPastelCard: Color,
    val headerGlowTop: Color,
    val headerGlowMid: Color,
    val navPillContainer: Color,
    val navPillActiveBg: Color,
    val navPillActiveContent: Color,
)

private val DarkExtendedColors = FamilyFeastExtendedColors(
    isDark = true,
    primaryPressed = DarkPrimaryPressed,
    secondarySurface = DarkElevatedSurface,
    onSecondarySurface = DarkPrimaryText,
    elevatedSurface = DarkElevatedSurface,
    warmAccent = DarkAccent,
    onWarmAccent = DarkOnAccent,
    success = DarkPrimary,
    onSuccess = DarkOnPrimary,
    successContainer = DarkPrimaryContainer,
    onSuccessContainer = DarkOnPrimaryContainer,
    warning = DarkAccent,
    warningContainer = DarkWarningContainer,
    onWarningContainer = DarkWarningText,
    info = DarkInfo,
    infoContainer = DarkInfoContainer,
    onInfoContainer = DarkInfoText,
    aiAccent = DarkPrimary,
    onAiAccent = DarkOnPrimary,
    limeAccent = DarkPrimary,
    onLimeAccent = DarkOnPrimary,
    lavenderCard = DarkElevatedSurface,
    limeCard = DarkPrimaryContainer,
    honeyCard = DarkWarningContainer,
    coralCard = DarkCardSurface,
    onPastelCard = DarkPrimaryText,
    headerGlowTop = DarkCardSurface,
    headerGlowMid = DarkBackground,
    navPillContainer = DarkCardSurface,
    navPillActiveBg = DarkPrimaryContainer,
    navPillActiveContent = DarkPrimary,
)

private val LightExtendedColors = FamilyFeastExtendedColors(
    isDark = false,
    primaryPressed = LightPrimaryPressed,
    secondarySurface = LightSecondarySurface,
    onSecondarySurface = LightPrimaryText,
    elevatedSurface = LightSecondarySurface,
    warmAccent = LightWarmAccent,
    onWarmAccent = LightPrimaryText,
    success = LightSuccess,
    onSuccess = Color.White,
    successContainer = LightSuccessContainer,
    onSuccessContainer = LightPrimaryText,
    warning = LightWarning,
    warningContainer = LightWarningContainer,
    onWarningContainer = LightWarningText,
    info = LightInfo,
    infoContainer = LightInfoContainer,
    onInfoContainer = LightInfoText,
    aiAccent = LightPrimary,
    onAiAccent = Color.White,
    limeAccent = LightSuccess,
    onLimeAccent = Color.White,
    lavenderCard = LightSecondarySurface,
    limeCard = LightSuccessContainer,
    honeyCard = LightWarningContainer,
    coralCard = LightCardSurface,
    onPastelCard = LightPrimaryText,
    headerGlowTop = LightSecondarySurface,
    headerGlowMid = LightBackground,
    navPillContainer = LightCardSurface,
    navPillActiveBg = LightSecondarySurface,
    navPillActiveContent = LightPrimary,
)

val LocalFamilyFeastColors = staticCompositionLocalOf { LightExtendedColors }
val LocalReducedMotion = staticCompositionLocalOf { false }

private val FamilyFeastDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkAccent,
    onSecondary = DarkOnAccent,
    secondaryContainer = DarkElevatedSurface,
    onSecondaryContainer = DarkPrimaryText,
    tertiary = DarkInfo,
    onTertiary = DarkInfoContainer,
    tertiaryContainer = DarkInfoContainer,
    onTertiaryContainer = DarkInfoText,
    background = DarkBackground,
    onBackground = DarkPrimaryText,
    surface = DarkCardSurface,
    onSurface = DarkPrimaryText,
    surfaceVariant = DarkElevatedSurface,
    onSurfaceVariant = DarkSecondaryText,
    outline = DarkBorder,
    outlineVariant = DarkBorderSubtle,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkErrorText,
)

private val FamilyFeastLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = LightSecondarySurface,
    onPrimaryContainer = LightPrimaryText,
    secondary = LightWarmAccent,
    onSecondary = LightPrimaryText,
    secondaryContainer = LightSecondarySurface,
    onSecondaryContainer = LightPrimaryText,
    tertiary = LightInfo,
    onTertiary = Color.White,
    tertiaryContainer = LightInfoContainer,
    onTertiaryContainer = LightInfoText,
    background = LightBackground,
    onBackground = LightPrimaryText,
    surface = LightCardSurface,
    onSurface = LightPrimaryText,
    surfaceVariant = LightSecondarySurface,
    onSurfaceVariant = LightSecondaryText,
    outline = LightBorder,
    outlineVariant = LightBorder,
    error = LightError,
    onError = Color.White,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightErrorText,
)

val FamilyFeastShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

object FamilyFeastThemeTokens {
    val extended: FamilyFeastExtendedColors
        @Composable get() = LocalFamilyFeastColors.current
    val reducedMotion: Boolean
        @Composable get() = LocalReducedMotion.current
}

@Composable
fun FamilyFeastTheme(
    themeMode: String = "system",
    textScaleMultiplier: Float = 1.0f,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode.lowercase()) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDark) FamilyFeastDarkColorScheme else FamilyFeastLightColorScheme
    val extended = if (useDark) DarkExtendedColors else LightExtendedColors
    val currentDensity = LocalDensity.current
    val clampedScale = textScaleMultiplier.coerceIn(0.85f, 1.35f)
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = currentDensity.fontScale * clampedScale,
    )

    CompositionLocalProvider(
        LocalFamilyFeastColors provides extended,
        LocalReducedMotion provides reducedMotion,
        LocalDensity provides scaledDensity,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FamilyFeastTypography,
            shapes = FamilyFeastShapes,
            content = content,
        )
    }
}
