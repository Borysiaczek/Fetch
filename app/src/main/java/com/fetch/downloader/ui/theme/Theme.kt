package com.fetch.downloader.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object FetchColors {
    val BgPrimary = Color(0xFF0A0A0C)
    val SurfaceCard = Color(0xFF141418)
    val SurfaceElevated = Color(0xFF1C1C22)
    val BorderSubtle = Color(0xFF27272A)
    val TextPrimary = Color(0xFFF4F4F5)
    val TextSecondary = Color(0xFFA1A1AA)
    val TextMuted = Color(0xFF71717A)
    val AccentPrimary = Color(0xFF8B5CF6)
    val AccentPrimaryDim = Color(0xFF6D28D9)
    val SuccessGreen = Color(0xFF22C55E)
    val ErrorRed = Color(0xFFEF4444)

    val YouTube = Color(0xFFEF4444)
    val TikTok = Color(0xFF2DD4BF)
    val Instagram = Color(0xFFEC4899)
}

private val FetchDarkColorScheme = darkColorScheme(
    primary = FetchColors.AccentPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2E1065),
    onPrimaryContainer = Color(0xFFEDE9FE),
    secondary = FetchColors.SurfaceElevated,
    onSecondary = FetchColors.TextPrimary,
    background = FetchColors.BgPrimary,
    onBackground = FetchColors.TextPrimary,
    surface = FetchColors.SurfaceCard,
    onSurface = FetchColors.TextPrimary,
    surfaceVariant = FetchColors.SurfaceElevated,
    onSurfaceVariant = FetchColors.TextSecondary,
    outline = FetchColors.BorderSubtle,
    error = FetchColors.ErrorRed,
    onError = Color.White
)

@Composable
fun FetchTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FetchDarkColorScheme,
        content = content
    )
}
