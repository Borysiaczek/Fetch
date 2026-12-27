package com.fetch.downloader.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.fetch.downloader.data.model.DownloadFormat

enum class AppLanguage(val code: String, val nativeLabel: String) {
    PL("pl", "Polski"),
    EN("en", "English");

    companion object {
        fun fromCode(code: String?): AppLanguage {
            return entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: PL
        }
    }
}

data class AppStrings(
    // Header & URL Input
    val settingsContentDesc: String,
    val urlPlaceholder: String,
    val clearUrlContentDesc: String,
    val pasteButton: String,
    val checkButton: String,

    // Engine Init
    val engineInitializing: String,
    val engineInitFailed: String,
    val retryButton: String,

    // Preview & Empty state
    val previewLoading: String,
    val emptyTitle: String,
    val emptySubtitle: String,
    val untitled: String,
    val unknownAuthor: String,
    val photoContentDescPrefix: String,

    // Formats
    val formatVideoLabel: String,
    val formatVideoShort: String,
    val formatAudioLabel: String,
    val formatAudioShort: String,
    val formatPhotoLabel: String,
    val formatPhotoShort: String,
    val folderMovies: String,
    val folderMusic: String,
    val folderPictures: String,

    // Download CTA & Progress
    val downloadFileButton: String,
    val downloadPhotoButton: String,
    val cancelButton: String,
    val defaultMediaTitle: String,
    val statusPreparing: String,
    val statusMerging: String,
    val statusConvertingMp3: String,
    val statusFindingPhotos: String,
    val statusSavingGallery: String,
    val statusSavingDevice: String,

    // Notifications
    val notifDownloadFinished: String,
    val notifDownloadError: String,

    // Settings Bottom Sheet
    val settingsTitle: String,
    val languageSectionTitle: String,
    val cookiesSectionTitle: String,
    val cookiesMissingHint: String,
    val cookiesReplaceButton: String,
    val cookiesPickButton: String,
    val cookiesDeleteContentDesc: String,
    val cookiesDeletedFeedback: String,
    val engineSectionTitle: String,
    val engineVersionLoading: String,
    val engineUpdateButton: String,
    val engineUpdating: String,
    val engineUpdatedGeneric: String,
    val engineAlreadyUpToDate: String,
    val engineUpdateCheckFailed: String,
    val cacheSectionTitle: String,
    val cacheClearButton: String,
    val cacheAlreadyEmpty: String,

    // Validation & Error messages
    val openCookiesSettingsButton: String,
    val errorClipboardEmpty: String,
    val errorEnterUrl: String,
    val errorUnsupportedUrl: String,
    val errorStorageSave: String,
    val errorNoInternet: String,
    val errorNoPhotosFound: String,
    val errorNoVideoInPost: String,
    val errorLoginOrPrivate: String,
    val errorUnavailable: String,
    val errorEngineInitFailed: String,
    val errorUnexpected: String,

    // Footer
    val githubFooterUrl: String = "https://github.com/Borysiaczek",
    val githubFooterLabel: String = "github.com/Borysiaczek",

    // Formatters
    val photoCountFormatter: (Int) -> String,
    val downloadingPercentFormatter: (Int) -> String,
    val downloadingPhotoFormatter: (completed: Int, total: Int, percent: Int) -> String,
    val downloadPhotosButtonFormatter: (Int) -> String,
    val savedBannerFormatter: (DownloadFormat, Int) -> String,
    val savedNotificationFormatter: (DownloadFormat, String, Int) -> String,
    val cookiesLoadedFormatter: (String) -> String,
    val cookiesActiveFormatter: (String) -> String,
    val cookiesImportErrorFormatter: (String) -> String,
    val cacheUsedFormatter: (String) -> String,
    val cacheFreedFormatter: (String) -> String,
    val engineUpdatedToFormatter: (String) -> String,
    val engineInitErrorDetailFormatter: (String) -> String,
    val genericErrorFormatter: (String) -> String
) {
    fun formatLabel(format: DownloadFormat, compact: Boolean): String = when (format) {
        DownloadFormat.VIDEO_MP4 -> if (compact) formatVideoShort else formatVideoLabel
        DownloadFormat.AUDIO_MP3 -> if (compact) formatAudioShort else formatAudioLabel
        DownloadFormat.IMAGE_JPG -> if (compact) formatPhotoShort else formatPhotoLabel
    }

    fun formatFolderDisplayName(format: DownloadFormat): String = when (format) {
        DownloadFormat.VIDEO_MP4 -> folderMovies
        DownloadFormat.AUDIO_MP3 -> folderMusic
        DownloadFormat.IMAGE_JPG -> folderPictures
    }

    fun formatPhotoCount(count: Int): String = photoCountFormatter(count)
    fun formatDownloadingPercent(percent: Int): String = downloadingPercentFormatter(percent)
    fun formatDownloadingPhoto(completed: Int, total: Int, percent: Int): String =
        downloadingPhotoFormatter(completed, total, percent)

    fun formatDownloadPhotosButton(count: Int): String = downloadPhotosButtonFormatter(count)
    fun formatSavedBanner(format: DownloadFormat, savedCount: Int): String =
        savedBannerFormatter(format, savedCount)

    fun formatSavedNotification(format: DownloadFormat, fileName: String, savedCount: Int): String =
        savedNotificationFormatter(format, fileName, savedCount)

    fun formatCookiesLoaded(size: String): String = cookiesLoadedFormatter(size)
    fun formatCookiesActive(size: String): String = cookiesActiveFormatter(size)
    fun formatCookiesImportError(detail: String): String = cookiesImportErrorFormatter(detail)
    fun formatCacheUsed(size: String): String = cacheUsedFormatter(size)
    fun formatCacheFreed(size: String): String = cacheFreedFormatter(size)
    fun formatEngineUpdatedTo(version: String): String = engineUpdatedToFormatter(version)
    fun formatEngineInitErrorDetail(detail: String): String = engineInitErrorDetailFormatter(detail)
    fun formatGenericError(detail: String): String = genericErrorFormatter(detail)
}

private fun formatPolishPhotos(count: Int): String {
    if (count == 1) return "1 zdjęcie"
    val mod10 = count % 10
    val mod100 = count % 100
    return if (mod10 in 2..4 && mod100 !in 12..14) {
        "$count zdjęcia"
    } else {
        "$count zdjęć"
    }
}

private fun formatEnglishPhotos(count: Int): String {
    return if (count == 1) "1 photo" else "$count photos"
}

val PolishStrings = AppStrings(
    settingsContentDesc = "Ustawienia",
    urlPlaceholder = "Wklej link z YouTube, TikToka lub Instagrama",
    clearUrlContentDesc = "Wyczyść link",
    pasteButton = "Wklej",
    checkButton = "Sprawdź",

    engineInitializing = "Uruchamianie lokalnego silnika yt-dlp i FFmpeg...",
    engineInitFailed = "Nie udało się uruchomić silnika pobierania. Spróbuj ponownie.",
    retryButton = "Spróbuj ponownie",

    previewLoading = "Pobieranie informacji o materiale...",
    emptyTitle = "Pobieraj lokalnie wideo, audio i zdjęcia",
    emptySubtitle = "Wklej link lub użyj opcji Udostępnij w aplikacji:",
    untitled = "Bez tytułu",
    unknownAuthor = "Nieznany autor",
    photoContentDescPrefix = "Zdjęcie",

    formatVideoLabel = "Wideo (MP4)",
    formatVideoShort = "Wideo",
    formatAudioLabel = "Audio (MP3)",
    formatAudioShort = "Audio",
    formatPhotoLabel = "Zdjęcia (JPG)",
    formatPhotoShort = "Zdjęcia",
    folderMovies = "Filmy/MediaDownloader",
    folderMusic = "Muzyka/MediaDownloader",
    folderPictures = "Obrazy/MediaDownloader",

    downloadFileButton = "Pobierz plik",
    downloadPhotoButton = "Pobierz zdjęcie",
    cancelButton = "Anuluj",
    defaultMediaTitle = "Plik multimedialny",
    statusPreparing = "Przygotowywanie pobierania...",
    statusMerging = "Łączenie audio i wideo...",
    statusConvertingMp3 = "Konwertowanie do MP3...",
    statusFindingPhotos = "Wyszukiwanie zdjęć w poście...",
    statusSavingGallery = "Zapisywanie w Galerii...",
    statusSavingDevice = "Zapisywanie w pamięci urządzenia...",

    notifDownloadFinished = "Pobieranie zakończone",
    notifDownloadError = "Błąd pobierania",

    settingsTitle = "Ustawienia",
    languageSectionTitle = "Język",
    cookiesSectionTitle = "Plik cookies.txt (Instagram)",
    cookiesMissingHint = "Brak pliku. Załaduj cookies.txt w formacie Netscape, aby pobierać materiały wymagające logowania.",
    cookiesReplaceButton = "Podmień cookies.txt",
    cookiesPickButton = "Wybierz plik cookies.txt",
    cookiesDeleteContentDesc = "Usuń plik cookies.txt",
    cookiesDeletedFeedback = "Usunięto zapisany plik cookies.txt.",
    engineSectionTitle = "Silnik pobierania (yt-dlp)",
    engineVersionLoading = "Ładowanie...",
    engineUpdateButton = "Aktualizuj silnik (yt-dlp)",
    engineUpdating = "Aktualizowanie yt-dlp...",
    engineUpdatedGeneric = "Silnik yt-dlp został zaktualizowany.",
    engineAlreadyUpToDate = "Silnik yt-dlp jest już w najnowszej wersji.",
    engineUpdateCheckFailed = "Nie udało się sprawdzić aktualizacji silnika.",
    cacheSectionTitle = "Pamięć tymczasowa (cache)",
    cacheClearButton = "Wyczyść",
    cacheAlreadyEmpty = "Pamięć podręczna jest już pusta.",

    openCookiesSettingsButton = "Otwórz ustawienia (cookies.txt)",
    errorClipboardEmpty = "Schowek jest pusty.",
    errorEnterUrl = "Wklej link z YouTube, TikToka lub Instagrama.",
    errorUnsupportedUrl = "Nieobsługiwany link. Wklej poprawny adres z YouTube, TikToka lub Instagrama.",
    errorStorageSave = "Nie udało się zapisać pliku w pamięci urządzenia. Sprawdź wolne miejsce.",
    errorNoInternet = "Brak połączenia z internetem. Sprawdź sieć i spróbuj ponownie.",
    errorNoPhotosFound = "Nie znaleziono zdjęć w tym poście na Instagramie.",
    errorNoVideoInPost = "Ten post nie zawiera wideo. Przełącz tryb na Zdjęcia lub załaduj plik cookies.txt w Ustawieniach.",
    errorLoginOrPrivate = "Ten materiał wymaga zalogowania lub jest prywatny. Załaduj plik cookies.txt w Ustawieniach (ikona koła zębatego).",
    errorUnavailable = "Materiał jest prywatny, usunięty lub niedostępny w Twoim regionie.",
    errorEngineInitFailed = "Nie udało się uruchomić silnika pobierania. Uruchom ponownie aplikację.",
    errorUnexpected = "Wystąpił nieoczekiwany błąd podczas przetwarzania linku.",

    photoCountFormatter = ::formatPolishPhotos,
    downloadingPercentFormatter = { percent -> "Pobieranie... $percent%" },
    downloadingPhotoFormatter = { completed, total, percent ->
        if (total == 1) "Pobieranie zdjęcia... $percent%" else "Pobieranie zdjęcia $completed/$total..."
    },
    downloadPhotosButtonFormatter = { count -> "Pobierz zdjęcia ($count)" },
    savedBannerFormatter = { format, savedCount ->
        when (format) {
            DownloadFormat.AUDIO_MP3 -> "Zapisano w folderze Muzyka"
            DownloadFormat.IMAGE_JPG -> {
                if (savedCount > 1) {
                    "Zapisano ${formatPolishPhotos(savedCount)} w folderze Obrazy"
                } else {
                    "Zapisano zdjęcie w folderze Obrazy"
                }
            }
            DownloadFormat.VIDEO_MP4 -> "Zapisano w folderze Filmy"
        }
    },
    savedNotificationFormatter = { format, fileName, savedCount ->
        when (format) {
            DownloadFormat.AUDIO_MP3 -> "Zapisano w folderze Muzyka ($fileName)"
            DownloadFormat.IMAGE_JPG -> "Zapisano ${formatPolishPhotos(savedCount)} w folderze Obrazy (Obrazy/MediaDownloader)"
            DownloadFormat.VIDEO_MP4 -> "Zapisano w folderze Filmy ($fileName)"
        }
    },
    cookiesLoadedFormatter = { size -> "Załadowano cookies.txt ($size)." },
    cookiesActiveFormatter = { size ->
        "Aktywny plik ($size). Przekazywany automatycznie przy sprawdzaniu i pobieraniu."
    },
    cookiesImportErrorFormatter = { detail -> "Błąd importu cookies.txt: $detail" },
    cacheUsedFormatter = { size -> "Zajęte miejsce: $size" },
    cacheFreedFormatter = { size -> "Wyczyszczono pamięć podręczną (zwolniono $size)." },
    engineUpdatedToFormatter = { version -> "Zaktualizowano silnik yt-dlp do wersji $version." },
    engineInitErrorDetailFormatter = { detail -> "Błąd inicjalizacji silnika: $detail" },
    genericErrorFormatter = { detail -> "Wystąpił błąd: $detail" }
)

val EnglishStrings = AppStrings(
    settingsContentDesc = "Settings",
    urlPlaceholder = "Paste a YouTube, TikTok, or Instagram link",
    clearUrlContentDesc = "Clear link",
    pasteButton = "Paste",
    checkButton = "Check",

    engineInitializing = "Starting local yt-dlp and FFmpeg engine...",
    engineInitFailed = "Failed to start the download engine. Please try again.",
    retryButton = "Retry",

    previewLoading = "Fetching media details...",
    emptyTitle = "Download video, audio, and photos locally",
    emptySubtitle = "Paste a link or use Share from:",
    untitled = "Untitled",
    unknownAuthor = "Unknown author",
    photoContentDescPrefix = "Photo",

    formatVideoLabel = "Video (MP4)",
    formatVideoShort = "Video",
    formatAudioLabel = "Audio (MP3)",
    formatAudioShort = "Audio",
    formatPhotoLabel = "Photos (JPG)",
    formatPhotoShort = "Photos",
    folderMovies = "Movies/MediaDownloader",
    folderMusic = "Music/MediaDownloader",
    folderPictures = "Pictures/MediaDownloader",

    downloadFileButton = "Download file",
    downloadPhotoButton = "Download photo",
    cancelButton = "Cancel",
    defaultMediaTitle = "Media file",
    statusPreparing = "Preparing download...",
    statusMerging = "Merging audio and video...",
    statusConvertingMp3 = "Converting to MP3...",
    statusFindingPhotos = "Finding photos in post...",
    statusSavingGallery = "Saving to Gallery...",
    statusSavingDevice = "Saving to device storage...",

    notifDownloadFinished = "Download complete",
    notifDownloadError = "Download failed",

    settingsTitle = "Settings",
    languageSectionTitle = "Language",
    cookiesSectionTitle = "cookies.txt file (Instagram)",
    cookiesMissingHint = "No file loaded. Import a Netscape cookies.txt file to download login-gated posts.",
    cookiesReplaceButton = "Replace cookies.txt",
    cookiesPickButton = "Choose cookies.txt",
    cookiesDeleteContentDesc = "Delete cookies.txt",
    cookiesDeletedFeedback = "Removed saved cookies.txt file.",
    engineSectionTitle = "Download engine (yt-dlp)",
    engineVersionLoading = "Loading...",
    engineUpdateButton = "Update engine (yt-dlp)",
    engineUpdating = "Updating yt-dlp...",
    engineUpdatedGeneric = "yt-dlp engine updated.",
    engineAlreadyUpToDate = "yt-dlp is already up to date.",
    engineUpdateCheckFailed = "Could not check for engine updates.",
    cacheSectionTitle = "Temporary cache",
    cacheClearButton = "Clear",
    cacheAlreadyEmpty = "Cache is already empty.",

    openCookiesSettingsButton = "Open settings (cookies.txt)",
    errorClipboardEmpty = "Clipboard is empty.",
    errorEnterUrl = "Paste a link from YouTube, TikTok, or Instagram.",
    errorUnsupportedUrl = "Unsupported link. Please paste a valid YouTube, TikTok, or Instagram URL.",
    errorStorageSave = "Failed to save file to device storage. Check available space.",
    errorNoInternet = "No internet connection. Check your network and try again.",
    errorNoPhotosFound = "No photos were found in this Instagram post.",
    errorNoVideoInPost = "This post has no video. Switch to Photos mode or load cookies.txt in Settings.",
    errorLoginOrPrivate = "This content requires login or is private. Load cookies.txt in Settings (gear icon).",
    errorUnavailable = "This media is private, deleted, or unavailable in your region.",
    errorEngineInitFailed = "Failed to start the download engine. Please restart the app.",
    errorUnexpected = "An unexpected error occurred while processing the link.",

    photoCountFormatter = ::formatEnglishPhotos,
    downloadingPercentFormatter = { percent -> "Downloading... $percent%" },
    downloadingPhotoFormatter = { completed, total, percent ->
        if (total == 1) "Downloading photo... $percent%" else "Downloading photo $completed/$total..."
    },
    downloadPhotosButtonFormatter = { count -> "Download photos ($count)" },
    savedBannerFormatter = { format, savedCount ->
        when (format) {
            DownloadFormat.AUDIO_MP3 -> "Saved to Music"
            DownloadFormat.IMAGE_JPG -> {
                if (savedCount > 1) {
                    "Saved ${formatEnglishPhotos(savedCount)} to Pictures"
                } else {
                    "Saved photo to Pictures"
                }
            }
            DownloadFormat.VIDEO_MP4 -> "Saved to Movies"
        }
    },
    savedNotificationFormatter = { format, fileName, savedCount ->
        when (format) {
            DownloadFormat.AUDIO_MP3 -> "Saved to Music ($fileName)"
            DownloadFormat.IMAGE_JPG -> "Saved ${formatEnglishPhotos(savedCount)} to Pictures (Pictures/MediaDownloader)"
            DownloadFormat.VIDEO_MP4 -> "Saved to Movies ($fileName)"
        }
    },
    cookiesLoadedFormatter = { size -> "Loaded cookies.txt ($size)." },
    cookiesActiveFormatter = { size ->
        "Active file ($size). Automatically passed when checking and downloading."
    },
    cookiesImportErrorFormatter = { detail -> "Failed to import cookies.txt: $detail" },
    cacheUsedFormatter = { size -> "Used space: $size" },
    cacheFreedFormatter = { size -> "Cache cleared (freed $size)." },
    engineUpdatedToFormatter = { version -> "Updated yt-dlp to version $version." },
    engineInitErrorDetailFormatter = { detail -> "Engine initialization error: $detail" },
    genericErrorFormatter = { detail -> "Error: $detail" }
)

fun AppLanguage.strings(): AppStrings = when (this) {
    AppLanguage.PL -> PolishStrings
    AppLanguage.EN -> EnglishStrings
}

val LocalStrings = staticCompositionLocalOf { PolishStrings }
