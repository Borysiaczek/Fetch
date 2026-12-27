package com.fetch.downloader.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fetch.downloader.data.model.DownloadFormat
import com.fetch.downloader.ui.i18n.LocalStrings
import com.fetch.downloader.ui.theme.FetchColors

@Composable
fun FormatSelector(
    availableFormats: List<DownloadFormat>,
    selectedFormat: DownloadFormat,
    onFormatSelected: (DownloadFormat) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val useCompactLabels = availableFormats.size > 2
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.55f),
        shape = RoundedCornerShape(14.dp),
        color = FetchColors.SurfaceCard,
        border = BorderStroke(1.dp, FetchColors.BorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            availableFormats.forEach { format ->
                val isSelected = format == selectedFormat
                val containerColor by animateColorAsState(
                    targetValue = if (isSelected) FetchColors.SurfaceElevated else Color.Transparent,
                    label = "formatBg"
                )
                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) FetchColors.AccentPrimary.copy(alpha = 0.45f) else Color.Transparent,
                    label = "formatBorder"
                )
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) FetchColors.TextPrimary else FetchColors.TextSecondary,
                    label = "formatText"
                )

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = enabled) { onFormatSelected(format) },
                    shape = RoundedCornerShape(10.dp),
                    color = containerColor,
                    border = BorderStroke(1.dp, borderColor)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                    ) {
                        Icon(
                            imageVector = when (format) {
                                DownloadFormat.VIDEO_MP4 -> Icons.Outlined.Videocam
                                DownloadFormat.AUDIO_MP3 -> Icons.Outlined.MusicNote
                                DownloadFormat.IMAGE_JPG -> Icons.Outlined.PhotoLibrary
                            },
                            contentDescription = null,
                            tint = if (isSelected) FetchColors.AccentPrimary else contentColor,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = strings.formatLabel(format, compact = useCompactLabels),
                            color = contentColor,
                            fontSize = if (useCompactLabels) 13.sp else 14.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
