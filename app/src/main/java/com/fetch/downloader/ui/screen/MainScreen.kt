package com.fetch.downloader.ui.screen

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fetch.downloader.data.model.DownloadFormat
import com.fetch.downloader.data.model.DownloadState
import com.fetch.downloader.data.model.EngineInitState
import com.fetch.downloader.data.model.Platform
import com.fetch.downloader.ui.components.FormatSelector
import com.fetch.downloader.ui.components.MediaPreviewCard
import com.fetch.downloader.ui.components.MediaPreviewLoadingCard
import com.fetch.downloader.ui.components.PlatformBadge
import com.fetch.downloader.ui.components.SettingsBottomSheet
import com.fetch.downloader.ui.i18n.LocalStrings
import com.fetch.downloader.ui.i18n.strings
import com.fetch.downloader.ui.theme.FetchColors
import com.fetch.downloader.ui.viewmodel.MainViewModel

@Composable
fun MainScreen(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = state.language.strings()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val uriHandler = LocalUriHandler.current

    val cookiesPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importCookies(uri)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.startDownload(context)
    }

    fun triggerDownloadWithPermissionCheck() {
        focusManager.clearFocus()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        viewModel.startDownload(context)
    }

    CompositionLocalProvider(LocalStrings provides strings) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(FetchColors.BgPrimary)
                .statusBarsPadding()
        ) {
            // Minimalist Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = FetchColors.AccentPrimary.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, FetchColors.AccentPrimary.copy(alpha = 0.35f))
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = null,
                            tint = FetchColors.AccentPrimary,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(18.dp)
                        )
                    }
                    Text(
                        text = "Fetch",
                        color = FetchColors.TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    )
                }

                IconButton(onClick = { viewModel.openSettings() }) {
                    Box {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = strings.settingsContentDesc,
                            tint = FetchColors.TextSecondary,
                            modifier = Modifier.size(23.dp)
                        )
                        if (state.engineInfo.hasCookiesFile) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .align(Alignment.TopEnd)
                                    .clip(CircleShape)
                                    .background(FetchColors.SuccessGreen)
                            )
                        }
                    }
                }
            }

            // Scrollable Content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Engine init banner (shown only while initializing or failed)
                when (val initState = state.engineInitState) {
                    is EngineInitState.Initializing -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = FetchColors.SurfaceCard,
                            border = BorderStroke(1.dp, FetchColors.BorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = FetchColors.AccentPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = strings.engineInitializing,
                                    color = FetchColors.TextSecondary,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }

                    is EngineInitState.Failed -> {
                        ErrorBannerCard(
                            message = initState.message,
                            actionLabel = strings.retryButton,
                            onAction = { viewModel.retryEngineInit() }
                        )
                    }

                    is EngineInitState.Ready -> Unit
                }

                // URL Input Field
                OutlinedTextField(
                    value = state.urlInput,
                    onValueChange = viewModel::onUrlChanged,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            text = strings.urlPlaceholder,
                            color = FetchColors.TextMuted,
                            fontSize = 14.sp
                        )
                    },
                    trailingIcon = {
                        if (state.urlInput.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onClearUrl() }) {
                                Icon(
                                    imageVector = Icons.Outlined.Clear,
                                    contentDescription = strings.clearUrlContentDesc,
                                    tint = FetchColors.TextSecondary
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = FetchColors.SurfaceCard,
                        unfocusedContainerColor = FetchColors.SurfaceCard,
                        focusedBorderColor = FetchColors.AccentPrimary.copy(alpha = 0.7f),
                        unfocusedBorderColor = FetchColors.BorderSubtle,
                        focusedTextColor = FetchColors.TextPrimary,
                        unfocusedTextColor = FetchColors.TextPrimary,
                        cursorColor = FetchColors.AccentPrimary
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Search
                    ),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            focusManager.clearFocus()
                            viewModel.checkUrl()
                        }
                    )
                )

                // Paste / Check Row + Detected Platform Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            focusManager.clearFocus()
                            val text = clipboardManager.getText()?.text.orEmpty()
                            viewModel.onPasteText(text)
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, FetchColors.BorderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = FetchColors.SurfaceCard,
                            contentColor = FetchColors.TextPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentPaste,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = strings.pasteButton, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }

                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            viewModel.checkUrl()
                        },
                        enabled = state.urlInput.isNotBlank() && !state.isCheckingPreview,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FetchColors.SurfaceElevated,
                            contentColor = FetchColors.TextPrimary,
                            disabledContainerColor = FetchColors.SurfaceCard,
                            disabledContentColor = FetchColors.TextMuted
                        )
                    ) {
                        if (state.isCheckingPreview) {
                            CircularProgressIndicator(
                                color = FetchColors.AccentPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(15.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = strings.checkButton, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    PlatformBadge(platform = state.detectedPlatform)
                }

                // Preview / Error / Empty Area
                when {
                    state.isCheckingPreview -> {
                        MediaPreviewLoadingCard()
                    }

                    state.preview != null -> {
                        MediaPreviewCard(preview = state.preview!!)
                    }

                    state.previewError != null -> {
                        val err = state.previewError!!
                        ErrorBannerCard(
                            message = err.message,
                            actionLabel = if (err.showCookiesHint) strings.openCookiesSettingsButton else null,
                            onAction = if (err.showCookiesHint) {
                                { viewModel.openSettings() }
                            } else {
                                null
                            }
                        )
                    }

                    else -> {
                        EmptySupportedPlatformsCard()
                    }
                }

                // Download Success / Error Status Cards
                when (val dl = state.downloadState) {
                    is DownloadState.Success -> {
                        val folderLabel = strings.formatSavedBanner(dl.format, dl.savedCount)
                        val folderDisplay = strings.formatFolderDisplayName(dl.format)
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = FetchColors.SuccessGreen.copy(alpha = 0.1f),
                            border = BorderStroke(1.dp, FetchColors.SuccessGreen.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = FetchColors.SuccessGreen,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "$folderLabel ($folderDisplay)",
                                        color = FetchColors.TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = dl.fileName,
                                        color = FetchColors.TextSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    is DownloadState.Error -> {
                        ErrorBannerCard(
                            message = dl.message,
                            actionLabel = if (dl.showCookiesHint) strings.openCookiesSettingsButton else null,
                            onAction = if (dl.showCookiesHint) {
                                { viewModel.openSettings() }
                            } else {
                                null
                            }
                        )
                    }

                    else -> Unit
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            // Bottom Thumb-Reachable Action Dock + GitHub Footer
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = FetchColors.BgPrimary
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    HorizontalDivider(color = FetchColors.BorderSubtle)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 14.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val availableFormats = if (
                            state.detectedPlatform == Platform.INSTAGRAM ||
                            state.preview?.isPhotoPost == true
                        ) {
                            listOf(
                                DownloadFormat.VIDEO_MP4,
                                DownloadFormat.AUDIO_MP3,
                                DownloadFormat.IMAGE_JPG
                            )
                        } else {
                            listOf(
                                DownloadFormat.VIDEO_MP4,
                                DownloadFormat.AUDIO_MP3
                            )
                        }

                        val photoCount = state.preview?.photoUrls?.size ?: 0
                        val downloadButtonLabel = if (state.selectedFormat == DownloadFormat.IMAGE_JPG) {
                            if (photoCount > 1) {
                                strings.formatDownloadPhotosButton(photoCount)
                            } else {
                                strings.downloadPhotoButton
                            }
                        } else {
                            strings.downloadFileButton
                        }

                        FormatSelector(
                            availableFormats = availableFormats,
                            selectedFormat = state.selectedFormat,
                            onFormatSelected = viewModel::onFormatSelected,
                            enabled = !state.isDownloadActive
                        )

                        DownloadActionArea(
                            downloadState = state.downloadState,
                            canDownload = state.urlInput.isNotBlank() && state.detectedPlatform != Platform.UNKNOWN,
                            actionLabel = downloadButtonLabel,
                            onStartDownload = { triggerDownloadWithPermissionCheck() },
                            onCancelDownload = { viewModel.cancelDownload(context) }
                        )

                        // Minimalist GitHub Footer
                        Row(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    runCatching { uriHandler.openUri(strings.githubFooterUrl) }
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Code,
                                contentDescription = null,
                                tint = FetchColors.TextMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = strings.githubFooterLabel,
                                color = FetchColors.TextMuted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Icon(
                                imageVector = Icons.Outlined.OpenInNew,
                                contentDescription = null,
                                tint = FetchColors.TextMuted,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }

        if (state.isSettingsOpen) {
            SettingsBottomSheet(
                selectedLanguage = state.language,
                engineInfo = state.engineInfo,
                updateEngineState = state.updateEngineState,
                feedbackMessage = state.settingsFeedback,
                onDismiss = { viewModel.closeSettings() },
                onLanguageSelected = { viewModel.setLanguage(it) },
                onPickCookies = {
                    cookiesPickerLauncher.launch(arrayOf("text/plain", "*/*"))
                },
                onDeleteCookies = { viewModel.deleteCookies() },
                onUpdateEngine = { viewModel.updateYtDlp() },
                onClearCache = { viewModel.clearCache() }
            )
        }
    }
}

@Composable
private fun DownloadActionArea(
    downloadState: DownloadState,
    canDownload: Boolean,
    actionLabel: String,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit
) {
    val strings = LocalStrings.current
    when (downloadState) {
        is DownloadState.Preparing,
        is DownloadState.Downloading -> {
            val progress = (downloadState as? DownloadState.Downloading)?.progress ?: -1
            val statusText = when (downloadState) {
                is DownloadState.Preparing -> strings.statusPreparing
                is DownloadState.Downloading -> downloadState.statusText
                else -> ""
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = FetchColors.SurfaceCard,
                border = BorderStroke(1.dp, FetchColors.AccentPrimary.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = statusText,
                            color = FetchColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onCancelDownload) {
                            Text(
                                text = strings.cancelButton,
                                color = FetchColors.ErrorRed,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    if (progress in 0..100) {
                        LinearProgressIndicator(
                            progress = { progress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = FetchColors.AccentPrimary,
                            trackColor = FetchColors.SurfaceElevated
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = FetchColors.AccentPrimary,
                            trackColor = FetchColors.SurfaceElevated
                        )
                    }
                }
            }
        }

        else -> {
            Button(
                onClick = onStartDownload,
                enabled = canDownload,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = FetchColors.AccentPrimary,
                    contentColor = Color.White,
                    disabledContainerColor = FetchColors.SurfaceElevated,
                    disabledContentColor = FetchColors.TextMuted
                )
            ) {
                Icon(
                    imageVector = Icons.Outlined.Download,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = actionLabel,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun ErrorBannerCard(
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = FetchColors.ErrorRed.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, FetchColors.ErrorRed.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = FetchColors.ErrorRed,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(20.dp)
                )
                Text(
                    text = message,
                    color = FetchColors.TextPrimary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }

            if (actionLabel != null && onAction != null) {
                TextButton(
                    onClick = onAction,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(
                        text = actionLabel,
                        color = FetchColors.AccentPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptySupportedPlatformsCard() {
    val strings = LocalStrings.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = FetchColors.SurfaceCard,
        border = BorderStroke(1.dp, FetchColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = strings.emptyTitle,
                color = FetchColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
            Text(
                text = strings.emptySubtitle,
                color = FetchColors.TextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlatformBadge(platform = Platform.YOUTUBE)
                PlatformBadge(platform = Platform.TIKTOK)
                PlatformBadge(platform = Platform.INSTAGRAM)
            }
        }
    }
}
