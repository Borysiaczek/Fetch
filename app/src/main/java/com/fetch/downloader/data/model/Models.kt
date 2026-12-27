package com.fetch.downloader.data.model

enum class Platform(val displayName: String) {
    YOUTUBE("YouTube"),
    TIKTOK("TikTok"),
    INSTAGRAM("Instagram"),
    UNKNOWN("Nieznana platforma")
}

enum class DownloadFormat(
    val label: String,
    val shortLabel: String,
    val extension: String,
    val mimeType: String,
    val folderDisplayName: String
) {
    VIDEO_MP4(
        label = "Wideo (MP4)",
        shortLabel = "Wideo",
        extension = "mp4",
        mimeType = "video/mp4",
        folderDisplayName = "Filmy/MediaDownloader"
    ),
    AUDIO_MP3(
        label = "Audio (MP3)",
        shortLabel = "Audio",
        extension = "mp3",
        mimeType = "audio/mpeg",
        folderDisplayName = "Muzyka/MediaDownloader"
    ),
    IMAGE_JPG(
        label = "Zdjęcia (JPG)",
        shortLabel = "Zdjęcia",
        extension = "jpg",
        mimeType = "image/jpeg",
        folderDisplayName = "Obrazy/MediaDownloader"
    )
}

data class MediaPreview(
    val url: String,
    val platform: Platform,
    val title: String,
    val author: String,
    val durationSeconds: Long,
    val thumbnailUrl: String?,
    val photoUrls: List<String> = emptyList(),
    val isPhotoPost: Boolean = false
)

sealed interface DownloadState {
    data object Idle : DownloadState

    data class Preparing(
        val title: String
    ) : DownloadState

    data class Downloading(
        val progress: Int, // 0..100, or -1 for indeterminate
        val statusText: String,
        val etaSeconds: Long?,
        val title: String
    ) : DownloadState

    data class Success(
        val fileName: String,
        val folderName: String,
        val format: DownloadFormat,
        val savedCount: Int = 1
    ) : DownloadState

    data class Error(
        val message: String,
        val showCookiesHint: Boolean = false
    ) : DownloadState
}

sealed interface EngineInitState {
    data object Initializing : EngineInitState
    data object Ready : EngineInitState
    data class Failed(val message: String) : EngineInitState
}

data class EngineInfo(
    val ytDlpVersion: String?,
    val hasCookiesFile: Boolean,
    val cookiesSizeBytes: Long,
    val cacheSizeBytes: Long
)

sealed interface UpdateEngineState {
    data object Idle : UpdateEngineState
    data object Updating : UpdateEngineState
    data class Done(val message: String) : UpdateEngineState
    data class Error(val message: String) : UpdateEngineState
}
