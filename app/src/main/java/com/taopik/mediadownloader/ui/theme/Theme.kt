package com.taopik.mediadownloader.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Downly design tokens — solid purple primary, charcoal dark, lavender light. */
object DownlyColors {
    val Purple = Color(0xFF7C3AED)
    val PurpleDeep = Color(0xFF6D28D9)
    val PurpleSoft = Color(0xFFA78BFA)
    val Charcoal = Color(0xFF121016)
    val CharcoalCard = Color(0xFF1E1B26)
    val LavenderBg = Color(0xFFF3F0FA)
    val LavenderCard = Color(0xFFFFFFFF)
    val Ink = Color(0xFF171321)
    val InkSoft = Color(0xFF6B6478)
}

data class DownlyPalette(
    val background: Color,
    val card: Color,
    val cardTranslucent: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val blob: Color,
    val dark: Boolean,
)

val LocalDownlyPalette = staticCompositionLocalOf<DownlyPalette> {
    error("DownlyPalette not provided")
}

private val LightPalette = DownlyPalette(
    background = DownlyColors.LavenderBg,
    card = DownlyColors.LavenderCard,
    cardTranslucent = Color(0xCCFFFFFF),
    border = Color(0x1A7C3AED),
    textPrimary = DownlyColors.Ink,
    textSecondary = DownlyColors.InkSoft,
    blob = Color(0xFFDDD0FA),
    dark = false,
)
private val DarkPalette = DownlyPalette(
    background = DownlyColors.Charcoal,
    card = DownlyColors.CharcoalCard,
    cardTranslucent = Color(0xB31E1B26),
    border = Color(0x26FFFFFF),
    textPrimary = Color(0xFFF5F2FC),
    textSecondary = Color(0xFFA79FB8),
    blob = Color(0xFF2A2145),
    dark = true,
)

private val LightColors = lightColorScheme(
    primary = DownlyColors.Purple,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE7FD),
    onPrimaryContainer = DownlyColors.PurpleDeep,
    secondary = DownlyColors.PurpleSoft,
    background = DownlyColors.LavenderBg,
    onBackground = DownlyColors.Ink,
    surface = Color.White,
    onSurface = DownlyColors.Ink,
    surfaceVariant = Color(0xFFE9E3F7),
    onSurfaceVariant = DownlyColors.InkSoft,
    outline = Color(0xFFCFC4E8),
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF8B5CF6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3B2A63),
    onPrimaryContainer = Color(0xFFEDE7FD),
    secondary = DownlyColors.PurpleSoft,
    background = DownlyColors.Charcoal,
    onBackground = Color(0xFFF5F2FC),
    surface = DownlyColors.CharcoalCard,
    onSurface = Color(0xFFF5F2FC),
    surfaceVariant = Color(0xFF2A2538),
    onSurfaceVariant = Color(0xFFA79FB8),
    outline = Color(0xFF453D5C),
)

/** SF-inspired: system sans, tight tracking on display sizes. */
private val DownlyTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold,
        fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-0.8).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold,
        fontSize = 27.sp, lineHeight = 32.sp, letterSpacing = (-0.5).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold,
        fontSize = 21.sp, lineHeight = 26.sp, letterSpacing = (-0.3).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp, lineHeight = 21.sp, letterSpacing = (-0.2).sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif, fontSize = 12.5.sp, lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp, lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium,
        fontSize = 12.sp, lineHeight = 16.sp,
    ),
)

@Composable
fun DownlyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalDownlyPalette provides if (darkTheme) DarkPalette else LightPalette,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = DownlyTypography,
            content = content,
        )
    }
}
