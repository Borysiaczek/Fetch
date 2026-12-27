package com.fetch.downloader.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.fetch.downloader.AppContainer
import com.fetch.downloader.data.model.DownloadFormat
import com.fetch.downloader.data.model.DownloadState
import com.fetch.downloader.data.model.EngineInfo
import com.fetch.downloader.data.model.EngineInitState
import com.fetch.downloader.data.model.MediaPreview
import com.fetch.downloader.data.model.Platform
import com.fetch.downloader.data.model.UpdateEngineState
import com.fetch.downloader.service.DownloadForegroundService
import com.fetch.downloader.ui.i18n.AppLanguage
import com.fetch.downloader.util.ErrorMapper
import com.fetch.downloader.util.FormatUtils
import com.fetch.downloader.util.PlatformDetector
import com.fetch.downloader.util.UiError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val language: AppLanguage = AppLanguage.PL,
    val urlInput: String = "",
    val detectedPlatform: Platform = Platform.UNKNOWN,
    val isCheckingPreview: Boolean = false,
    val preview: MediaPreview? = null,
    val previewError: UiError? = null,
    val selectedFormat: DownloadFormat = DownloadFormat.VIDEO_MP4,
    val downloadState: DownloadState = DownloadState.Idle,
    val engineInitState: EngineInitState = EngineInitState.Initializing,
    val isSettingsOpen: Boolean = false,
    val engineInfo: EngineInfo = EngineInfo(
        ytDlpVersion = null,
        hasCookiesFile = false,
        cookiesSizeBytes = 0L,
        cacheSizeBytes = 0L
    ),
    val updateEngineState: UpdateEngineState = UpdateEngineState.Idle,
    val settingsFeedback: String? = null
) {
    val isDownloadActive: Boolean
        get() = downloadState is DownloadState.Preparing || downloadState is DownloadState.Downloading
}

class MainViewModel(
    private val appContainer: AppContainer
) : ViewModel() {

    private val repository = appContainer.mediaEngineRepository
    private val downloadStateHolder = appContainer.downloadStateHolder
    private val languageRepository = appContainer.languageRepository

    private val _uiState = MutableStateFlow(MainUiState(language = languageRepository.currentLanguage))
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var previewJob: Job? = null

    init {
        viewModelScope.launch {
            languageRepository.language.collect { lang ->
                _uiState.update { it.copy(language = lang) }
            }
        }

        viewModelScope.launch {
            downloadStateHolder.state.collect { dlState ->
                _uiState.update { it.copy(downloadState = dlState) }
            }
        }

        viewModelScope.launch {
            repository.initState.collect { initState ->
                _uiState.update { it.copy(engineInitState = initState) }
                if (initState is EngineInitState.Ready) {
                    refreshEngineInfo()
                }
            }
        }

        refreshEngineInfo()
    }

    fun onUrlChanged(newValue: String) {
        val currentUrl = _uiState.value.urlInput
        if (newValue == currentUrl) return

        val platform = PlatformDetector.detectPlatform(newValue)
        _uiState.update {
            val adjustedFormat = if (platform != Platform.INSTAGRAM && it.selectedFormat == DownloadFormat.IMAGE_JPG) {
                DownloadFormat.VIDEO_MP4
            } else {
                it.selectedFormat
            }
            it.copy(
                urlInput = newValue,
                detectedPlatform = platform,
                selectedFormat = adjustedFormat,
                preview = if (it.preview?.url == newValue.trim()) it.preview else null,
                previewError = null
            )
        }
    }

    fun onPasteText(clipboardText: String) {
        val extracted = PlatformDetector.extractFirstUrl(clipboardText) ?: clipboardText.trim()
        if (extracted.isBlank()) {
            _uiState.update {
                it.copy(previewError = UiError(languageRepository.currentStrings.errorClipboardEmpty))
            }
            return
        }

        val platform = PlatformDetector.detectPlatform(extracted)
        _uiState.update {
            val adjustedFormat = if (platform != Platform.INSTAGRAM && it.selectedFormat == DownloadFormat.IMAGE_JPG) {
                DownloadFormat.VIDEO_MP4
            } else {
                it.selectedFormat
            }
            it.copy(
                urlInput = extracted,
                detectedPlatform = platform,
                selectedFormat = adjustedFormat,
                preview = null,
                previewError = null
            )
        }
        if (platform != Platform.UNKNOWN) {
            checkUrl()
        }
    }

    fun onSharedText(sharedText: String) {
        val extracted = PlatformDetector.extractFirstUrl(sharedText) ?: sharedText.trim()
        if (extracted.isBlank()) return

        val platform = PlatformDetector.detectPlatform(extracted)
        if (!downloadStateHolder.isActive()) {
            downloadStateHolder.update(DownloadState.Idle)
        }
        _uiState.update {
            val adjustedFormat = if (platform != Platform.INSTAGRAM && it.selectedFormat == DownloadFormat.IMAGE_JPG) {
                DownloadFormat.VIDEO_MP4
            } else {
                it.selectedFormat
            }
            it.copy(
                urlInput = extracted,
                detectedPlatform = platform,
                selectedFormat = adjustedFormat,
                preview = null,
                previewError = null
            )
        }
        checkUrl()
    }

    fun onClearUrl() {
        previewJob?.cancel()
        if (!downloadStateHolder.isActive()) {
            downloadStateHolder.update(DownloadState.Idle)
        }
        _uiState.update {
            it.copy(
                urlInput = "",
                detectedPlatform = Platform.UNKNOWN,
                isCheckingPreview = false,
                preview = null,
                previewError = null
            )
        }
    }

    fun checkUrl() {
        val raw = _uiState.value.urlInput
        val cleanUrl = PlatformDetector.extractFirstUrl(raw) ?: raw.trim()
        if (cleanUrl.isBlank()) {
            _uiState.update {
                it.copy(previewError = UiError(languageRepository.currentStrings.errorEnterUrl))
            }
            return
        }

        val platform = PlatformDetector.detectPlatform(cleanUrl)
        if (platform == Platform.UNKNOWN) {
            _uiState.update {
                it.copy(
                    detectedPlatform = Platform.UNKNOWN,
                    preview = null,
                    previewError = UiError(languageRepository.currentStrings.errorUnsupportedUrl)
                )
            }
            return
        }

        previewJob?.cancel()
        _uiState.update {
            it.copy(
                urlInput = cleanUrl,
                detectedPlatform = platform,
                isCheckingPreview = true,
                preview = null,
                previewError = null
            )
        }

        val preferPhotos = platform == Platform.INSTAGRAM &&
            _uiState.value.selectedFormat == DownloadFormat.IMAGE_JPG

        previewJob = viewModelScope.launch {
            val result = repository.fetchMediaInfo(cleanUrl, preferPhotos = preferPhotos)
            result.onSuccess { preview ->
                _uiState.update {
                    it.copy(
                        isCheckingPreview = false,
                        preview = preview,
                        selectedFormat = if (preview.isPhotoPost) DownloadFormat.IMAGE_JPG else it.selectedFormat,
                        previewError = null
                    )
                }
            }.onFailure { error ->
                if (error is CancellationException) return@onFailure
                val mapped = ErrorMapper.mapThrowable(
                    error = error,
                    platform = platform,
                    language = languageRepository.currentLanguage
                )
                _uiState.update {
                    it.copy(
                        isCheckingPreview = false,
                        preview = null,
                        previewError = mapped
                    )
                }
            }
        }
    }

    fun onFormatSelected(format: DownloadFormat) {
        if (_uiState.value.isDownloadActive) return
        _uiState.update { it.copy(selectedFormat = format) }
    }

    fun startDownload(context: Context) {
        if (_uiState.value.isDownloadActive) return

        val raw = _uiState.value.urlInput
        val cleanUrl = PlatformDetector.extractFirstUrl(raw) ?: raw.trim()
        val platform = PlatformDetector.detectPlatform(cleanUrl)

        if (cleanUrl.isBlank() || platform == Platform.UNKNOWN) {
            _uiState.update {
                it.copy(
                    previewError = UiError(languageRepository.currentStrings.errorUnsupportedUrl)
                )
            }
            return
        }

        DownloadForegroundService.start(
            context = context.applicationContext,
            url = cleanUrl,
            format = _uiState.value.selectedFormat,
            title = _uiState.value.preview?.title,
            photoUrls = _uiState.value.preview?.photoUrls.orEmpty()
        )
    }

    fun cancelDownload(context: Context) {
        DownloadForegroundService.cancel(context.applicationContext)
    }

    fun setLanguage(language: AppLanguage) {
        languageRepository.setLanguage(language)
        _uiState.update {
            it.copy(
                previewError = null,
                settingsFeedback = null,
                updateEngineState = if (it.updateEngineState is UpdateEngineState.Updating) {
                    it.updateEngineState
                } else {
                    UpdateEngineState.Idle
                }
            )
        }
    }

    fun retryEngineInit() {
        viewModelScope.launch {
            repository.retryInitialization()
        }
    }

    fun openSettings() {
        _uiState.update {
            it.copy(
                isSettingsOpen = true,
                settingsFeedback = null
            )
        }
        refreshEngineInfo()
    }

    fun closeSettings() {
        _uiState.update {
            it.copy(
                isSettingsOpen = false,
                settingsFeedback = null
            )
        }
    }

    fun importCookies(uri: Uri) {
        viewModelScope.launch {
            val result = repository.importCookies(uri)
            result.onSuccess { sizeBytes ->
                _uiState.update {
                    it.copy(
                        settingsFeedback = languageRepository.currentStrings.formatCookiesLoaded(
                            FormatUtils.formatFileSize(sizeBytes)
                        )
                    )
                }
                refreshEngineInfo()
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        settingsFeedback = languageRepository.currentStrings.formatCookiesImportError(
                            error.message ?: "unknown error"
                        )
                    )
                }
            }
        }
    }

    fun deleteCookies() {
        viewModelScope.launch {
            repository.deleteCookies()
            _uiState.update {
                it.copy(settingsFeedback = languageRepository.currentStrings.cookiesDeletedFeedback)
            }
            refreshEngineInfo()
        }
    }

    fun updateYtDlp() {
        if (_uiState.value.updateEngineState is UpdateEngineState.Updating) return
        _uiState.update {
            it.copy(
                updateEngineState = UpdateEngineState.Updating,
                settingsFeedback = null
            )
        }

        viewModelScope.launch {
            val result = repository.updateYtDlp()
            result.onSuccess { message ->
                _uiState.update {
                    it.copy(updateEngineState = UpdateEngineState.Done(message))
                }
                refreshEngineInfo()
            }.onFailure { error ->
                val mapped = ErrorMapper.mapThrowable(
                    error = error,
                    language = languageRepository.currentLanguage
                )
                _uiState.update {
                    it.copy(updateEngineState = UpdateEngineState.Error(mapped.message))
                }
            }
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            val freed = repository.clearTempCache()
            val strings = languageRepository.currentStrings
            val message = if (freed > 0L) {
                strings.formatCacheFreed(FormatUtils.formatFileSize(freed))
            } else {
                strings.cacheAlreadyEmpty
            }
            _uiState.update { it.copy(settingsFeedback = message) }
            refreshEngineInfo()
        }
    }

    fun refreshEngineInfo() {
        viewModelScope.launch {
            val info = repository.getEngineInfo()
            _uiState.update { it.copy(engineInfo = info) }
        }
    }

    class Factory(private val appContainer: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
                return MainViewModel(appContainer) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
