package com.fetch.downloader.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fetch.downloader.data.model.Platform
import com.fetch.downloader.ui.theme.FetchColors

fun platformAccentColor(platform: Platform): Color = when (platform) {
    Platform.YOUTUBE -> FetchColors.YouTube
    Platform.TIKTOK -> FetchColors.TikTok
    Platform.INSTAGRAM -> FetchColors.Instagram
    Platform.UNKNOWN -> FetchColors.TextMuted
}

@Composable
fun PlatformBadge(
    platform: Platform,
    modifier: Modifier = Modifier,
    solidDarkBackground: Boolean = false
) {
    if (platform == Platform.UNKNOWN) return

    val accent = platformAccentColor(platform)
    val bgColor = if (solidDarkBackground) {
        Color(0xD90A0A0C)
    } else {
        accent.copy(alpha = 0.14f)
    }
    val borderColor = if (solidDarkBackground) {
        Color.White.copy(alpha = 0.16f)
    } else {
        accent.copy(alpha = 0.38f)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Text(
                text = platform.displayName,
                color = FetchColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
