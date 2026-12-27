package com.fetch.downloader.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fetch.downloader.data.model.EngineInfo
import com.fetch.downloader.data.model.UpdateEngineState
import com.fetch.downloader.ui.i18n.AppLanguage
import com.fetch.downloader.ui.i18n.LocalStrings
import com.fetch.downloader.ui.theme.FetchColors
import com.fetch.downloader.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    selectedLanguage: AppLanguage,
    engineInfo: EngineInfo,
    updateEngineState: UpdateEngineState,
    feedbackMessage: String?,
    onDismiss: () -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onPickCookies: () -> Unit,
    onDeleteCookies: () -> Unit,
    onUpdateEngine: () -> Unit,
    onClearCache: () -> Unit
) {
    val strings = LocalStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = FetchColors.SurfaceCard,
        contentColor = FetchColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = strings.settingsTitle,
                color = FetchColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            )

            // Section 0: Language
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Language,
                        contentDescription = null,
                        tint = FetchColors.AccentPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = strings.languageSectionTitle,
                        color = FetchColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = FetchColors.BgPrimary,
                    border = BorderStroke(1.dp, FetchColors.BorderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            val isSelected = lang == selectedLanguage
                            val containerColor by animateColorAsState(
                                targetValue = if (isSelected) FetchColors.SurfaceElevated else Color.Transparent,
                                label = "langBg"
                            )
                            val borderColor by animateColorAsState(
                                targetValue = if (isSelected) FetchColors.AccentPrimary.copy(alpha = 0.45f) else Color.Transparent,
                                label = "langBorder"
                            )
                            val textColor by animateColorAsState(
                                targetValue = if (isSelected) FetchColors.TextPrimary else FetchColors.TextSecondary,
                                label = "langText"
                            )
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onLanguageSelected(lang) },
                                shape = RoundedCornerShape(8.dp),
                                color = containerColor,
                                border = BorderStroke(1.dp, borderColor)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = lang.nativeLabel,
                                        color = textColor,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = FetchColors.BorderSubtle)

            // Section 1: cookies.txt
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Cookie,
                        contentDescription = null,
                        tint = FetchColors.AccentPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = strings.cookiesSectionTitle,
                        color = FetchColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Text(
                    text = if (engineInfo.hasCookiesFile) {
                        strings.formatCookiesActive(FormatUtils.formatFileSize(engineInfo.cookiesSizeBytes))
                    } else {
                        strings.cookiesMissingHint
                    },
                    color = if (engineInfo.hasCookiesFile) FetchColors.SuccessGreen else FetchColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onPickCookies,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FetchColors.SurfaceElevated,
                            contentColor = FetchColors.TextPrimary
                        )
                    ) {
                        Text(
                            text = if (engineInfo.hasCookiesFile) {
                                strings.cookiesReplaceButton
                            } else {
                                strings.cookiesPickButton
                            },
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (engineInfo.hasCookiesFile) {
                        IconButton(onClick = onDeleteCookies) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = strings.cookiesDeleteContentDesc,
                                tint = FetchColors.ErrorRed
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = FetchColors.BorderSubtle)

            // Section 2: yt-dlp update
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            tint = FetchColors.AccentPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = strings.engineSectionTitle,
                            color = FetchColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = FetchColors.SurfaceElevated,
                        border = BorderStroke(1.dp, FetchColors.BorderSubtle)
                    ) {
                        Text(
                            text = engineInfo.ytDlpVersion ?: strings.engineVersionLoading,
                            color = FetchColors.TextSecondary,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                val isUpdating = updateEngineState is UpdateEngineState.Updating
                OutlinedButton(
                    onClick = onUpdateEngine,
                    enabled = !isUpdating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, FetchColors.BorderSubtle)
                ) {
                    if (isUpdating) {
                        CircularProgressIndicator(
                            color = FetchColors.AccentPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = strings.engineUpdating, color = FetchColors.TextPrimary)
                    } else {
                        Text(text = strings.engineUpdateButton, color = FetchColors.TextPrimary)
                    }
                }

                when (updateEngineState) {
                    is UpdateEngineState.Done -> {
                        Text(
                            text = updateEngineState.message,
                            color = FetchColors.SuccessGreen,
                            fontSize = 13.sp
                        )
                    }

                    is UpdateEngineState.Error -> {
                        Text(
                            text = updateEngineState.message,
                            color = FetchColors.ErrorRed,
                            fontSize = 13.sp
                        )
                    }

                    else -> Unit
                }
            }

            HorizontalDivider(color = FetchColors.BorderSubtle)

            // Section 3: Cache cleanup
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CleaningServices,
                            contentDescription = null,
                            tint = FetchColors.TextSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = strings.cacheSectionTitle,
                            color = FetchColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Text(
                        text = strings.formatCacheUsed(FormatUtils.formatFileSize(engineInfo.cacheSizeBytes)),
                        color = FetchColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }

                OutlinedButton(
                    onClick = onClearCache,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, FetchColors.BorderSubtle)
                ) {
                    Text(
                        text = strings.cacheClearButton,
                        color = FetchColors.TextPrimary,
                        fontSize = 13.sp
                    )
                }
            }

            if (!feedbackMessage.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = FetchColors.SurfaceElevated,
                    border = BorderStroke(1.dp, FetchColors.BorderSubtle)
                ) {
                    Text(
                        text = feedbackMessage,
                        color = FetchColors.TextPrimary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}
