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
import androidx.compose.ui.unit.dp

@Immutable
data class FamilyFeastExtendedColors(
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
    aiAccent = NeonViolet,
    onAiAccent = Color.White,
    limeAccent = ElectricLime,
    onLimeAccent = InkTextLight,
    lavenderCard = SoftLavenderCard,
    limeCard = SoftLimeCard,
    honeyCard = WarmHoneyCard,
    coralCard = HotCoralSoft,
    onPastelCard = InkTextLight,
    headerGlowTop = VioletGlowTop,
    headerGlowMid = VioletGlowMid,
    navPillContainer = Color(0xFF1D182D),
    navPillActiveBg = Color.White,
    navPillActiveContent = DeepInk,
)

private val LightExtendedColors = FamilyFeastExtendedColors(
    aiAccent = NeonVioletDeep,
    onAiAccent = Color.White,
    limeAccent = ElectricLime,
    onLimeAccent = InkTextLight,
    lavenderCard = SoftLavenderCard,
    limeCard = SoftLimeCard,
    honeyCard = WarmHoneyCard,
    coralCard = HotCoralSoft,
    onPastelCard = InkTextLight,
    headerGlowTop = Color(0xFFEDE4FF),
    headerGlowMid = WarmCream,
    navPillContainer = Color(0xFF1A1528),
    navPillActiveBg = Color.White,
    navPillActiveContent = DeepInk,
)

val LocalFamilyFeastColors = staticCompositionLocalOf { DarkExtendedColors }

private val FamilyFeastDarkColorScheme = darkColorScheme(
    primary = HotCoral,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF4F1326),
    onPrimaryContainer = HotCoralSoft,
    secondary = NeonViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2D1E59),
    onSecondaryContainer = SoftLavenderCard,
    tertiary = Tangerine,
    onTertiary = InkTextLight,
    tertiaryContainer = Color(0xFF472A12),
    onTertiaryContainer = WarmHoneyCard,
    background = DeepInk,
    onBackground = CreamTextDark,
    surface = DeepInkSurface,
    onSurface = CreamTextDark,
    surfaceVariant = DeepInkElevated,
    onSurfaceVariant = MutedLavenderDark,
    outline = DeepInkOutline,
    outlineVariant = Color(0xFF26203B),
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerContainerDark,
    onErrorContainer = Color(0xFFFCA5A5),
)

private val FamilyFeastLightColorScheme = lightColorScheme(
    primary = HotCoral,
    onPrimary = Color.White,
    primaryContainer = HotCoralSoft,
    onPrimaryContainer = Color(0xFF6B0F26),
    secondary = NeonVioletDeep,
    onSecondary = Color.White,
    secondaryContainer = SoftLavenderCard,
    onSecondaryContainer = Color(0xFF2B1063),
    tertiary = Tangerine,
    onTertiary = InkTextLight,
    tertiaryContainer = WarmHoneyCard,
    onTertiaryContainer = Color(0xFF4D2600),
    background = WarmCream,
    onBackground = InkTextLight,
    surface = WarmCreamSurface,
    onSurface = InkTextLight,
    surfaceVariant = WarmCreamElevated,
    onSurfaceVariant = MutedPlumLight,
    outline = WarmCreamOutline,
    outlineVariant = Color(0xFFF0E5D6),
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerContainerLight,
    onErrorContainer = Color(0xFF991B1B),
)

val FamilyFeastShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

object FamilyFeastThemeTokens {
    val extended: FamilyFeastExtendedColors
        @Composable get() = LocalFamilyFeastColors.current
}

@Composable
fun FamilyFeastTheme(
    themeMode: String = "dark",
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDark) FamilyFeastDarkColorScheme else FamilyFeastLightColorScheme
    val extended = if (useDark) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalFamilyFeastColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FamilyFeastTypography,
            shapes = FamilyFeastShapes,
            content = content,
        )
    }
}
