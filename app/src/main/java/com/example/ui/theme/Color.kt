package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// =============================================================================
// Smart Kitchen / Family Feast — Unified Design System Color Tokens
// Strictly validated for WCAG 2.2 AA contrast in both Light and Dark themes.
// =============================================================================

// Light Theme Tokens
val LightPrimary = Color(0xFF246B49)
val LightPrimaryPressed = Color(0xFF195337)
val LightSecondarySurface = Color(0xFFE8F3EC)
val LightBackground = Color(0xFFF7F8F5)
val LightCardSurface = Color(0xFFFFFFFF)
val LightPrimaryText = Color(0xFF17251E)
val LightSecondaryText = Color(0xFF526159)
val LightBorder = Color(0xFFDCE5DE)
val LightWarmAccent = Color(0xFFF4B860)
val LightSuccess = Color(0xFF18794E)
val LightSuccessContainer = Color(0xFFE8F3EC)
val LightWarning = Color(0xFF925400)
val LightWarningContainer = Color(0xFFFEF3C7)
val LightWarningText = Color(0xFF5A3300)
val LightError = Color(0xFFB91C1C)
val LightErrorContainer = Color(0xFFFEE2E2)
val LightErrorText = Color(0xFF7F1D1D)
val LightInfo = Color(0xFF1D4ED8)
val LightInfoContainer = Color(0xFFDBEAFE)
val LightInfoText = Color(0xFF1E3A8A)

// Dark Theme Tokens
val DarkBackground = Color(0xFF111914)
val DarkCardSurface = Color(0xFF1B2820)
val DarkElevatedSurface = Color(0xFF243329)
val DarkPrimary = Color(0xFF79D5A0)
val DarkPrimaryPressed = Color(0xFF5EC28A)
val DarkOnPrimary = Color(0xFF0C2317)
val DarkPrimaryContainer = Color(0xFF1B3A29)
val DarkOnPrimaryContainer = Color(0xFFD5F5E3)
val DarkPrimaryText = Color(0xFFF2F7F3)
val DarkSecondaryText = Color(0xFFB3C1B7)
val DarkBorder = Color(0xFF35473C)
val DarkBorderSubtle = Color(0xFF28382E)
val DarkAccent = Color(0xFFF4B860)
val DarkOnAccent = Color(0xFF17251E)
val DarkWarningContainer = Color(0xFF3A2A12)
val DarkWarningText = Color(0xFFFDE68A)
val DarkError = Color(0xFFFCA5A5)
val DarkOnError = Color(0xFF450A0A)
val DarkErrorContainer = Color(0xFF4C1616)
val DarkErrorText = Color(0xFFFECACA)
val DarkInfo = Color(0xFF93C5FD)
val DarkInfoContainer = Color(0xFF1E2F4D)
val DarkInfoText = Color(0xFFDBEAFE)

// Legacy compatibility aliases mapped to unified accessible tokens so existing references stay safe.
val InkTextLight = LightPrimaryText
val CreamTextDark = DarkPrimaryText
val DeepInk = DarkBackground
val DeepInkSurface = DarkCardSurface
val DeepInkElevated = DarkElevatedSurface
val DeepInkOutline = DarkBorder
val WarmCream = LightBackground
val WarmCreamSurface = LightCardSurface
val WarmCreamElevated = LightSecondarySurface
val WarmCreamOutline = LightBorder
val SuccessGreen = LightSuccess
val DangerRed = LightError
