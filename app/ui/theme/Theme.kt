package com.messenger.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Caducei — дизайн-система 1.0 по HTML-прототипу и ТЗ
 * Палитра из прототипа index (5).html:
 * --brand:#7561A8 --brand-light:#EEEAF5 --accent:#D59662 --ink:#2D2934
 * --bg:#F7F6F8 --surface:#fff --bubble:#F0EDF4 --success:#6D917D --danger:#B96467
 */

// Light
private val Brand = Color(0xFF7561A8)
private val BrandDark = Color(0xFF59477F)
private val BrandLight = Color(0xFFEEEAF5)
private val BrandPale = Color(0xFFF7F4FA)
private val Ink = Color(0xFF2D2934)
private val Muted = Color(0xFF898391)
private val Line = Color(0xFFECE9EF)
private val Bg = Color(0xFFF7F6F8)
private val Surface = Color(0xFFFFFFFF)
private val Bubble = Color(0xFFF0EDF4)
private val Accent = Color(0xFFD59662)
private val Success = Color(0xFF6D917D)
private val Danger = Color(0xFFB96467)

private val CaduceiLightColors = lightColorScheme(
    primary = Brand,
    onPrimary = Color.White,
    primaryContainer = BrandLight,
    onPrimaryContainer = Brand,
    secondary = BrandDark,
    onSecondary = Color.White,
    tertiary = Accent,
    onTertiary = Color.White,
    background = Bg,
    onBackground = Ink,
    surface = Surface,
    onSurface = Ink,
    surfaceVariant = BrandPale,
    onSurfaceVariant = Muted,
    outline = Line,
    outlineVariant = Line,
    error = Danger,
    onError = Color.White,
    errorContainer = Color(0xFFFFE9E9),
    secondaryContainer = Bubble
)

// Dark из прототипа body.dark
private val DarkBg = Color(0xFF211E26)
private val DarkSurface = Color(0xFF2A2630)
private val DarkBubble = Color(0xFF393340)
private val DarkLine = Color(0xFF403A47)
private val DarkMuted = Color(0xFFAAA4B1)
private val DarkBrandLight = Color(0xFF433950)

private val CaduceiDarkColors = darkColorScheme(
    primary = Color(0xFFB8A6D9),
    onPrimary = Color(0xFF2D2140),
    primaryContainer = DarkBrandLight,
    onPrimaryContainer = Color(0xFFF0EDF4),
    secondary = Color(0xFFC4B5E3),
    onSecondary = Color(0xFF211E26),
    tertiary = Accent,
    onTertiary = Color.White,
    background = DarkBg,
    onBackground = Color(0xFFF0EDF4),
    surface = DarkSurface,
    onSurface = Color(0xFFF0EDF4),
    surfaceVariant = DarkBubble,
    onSurfaceVariant = DarkMuted,
    outline = DarkLine,
    outlineVariant = DarkLine,
    error = Color(0xFFE88A8E),
    onError = Color(0xFF4A0E12),
    errorContainer = Color(0xFF5A2528),
    secondaryContainer = Color(0xFF393440)
)

@Composable
fun CaduceiTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) CaduceiDarkColors else CaduceiLightColors, content = content)
}

@Composable
fun MessengerTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CaduceiTheme(dark, content)
}

// Public colors for manual use (совместимость со старым кодом + прототип)
object CaduceiColors {
    val Indigo = Brand
    val Primary = Brand
    val Brand = Brand
    val BrandDark = BrandDark
    val BrandLight = BrandLight
    val Violet = Brand
    val Coral = Accent
    val Mint = Success
    val Accent = Accent
    val Success = Success
    val Danger = Danger
    val Bg = Bg
    val Surface = Surface
    val Line = Line
    val Muted = Muted
    val Ink = Ink
    val Bubble = Bubble
    val GradStart = Brand
    val GradEnd = Color(0xFF8875AD)
    val GradAccent = Accent
    // аватары как в прототипе
    val AvLilac = listOf(Color(0xFFB2A0CE), Color(0xFF7663A6))
    val AvCoral = listOf(Color(0xFFE5A68E), Color(0xFFBD786B))
    val AvOlive = listOf(Color(0xFF9CA988), Color(0xFF718063))
    val AvBlue = listOf(Color(0xFF91A6B6), Color(0xFF5F778B))
    val AvGold = listOf(Color(0xFFD8B880), Color(0xFFAF8550))
    val AvRose = listOf(Color(0xFFD7A5B4), Color(0xFFA76F82))
}
