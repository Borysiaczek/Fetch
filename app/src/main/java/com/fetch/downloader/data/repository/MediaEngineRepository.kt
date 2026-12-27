package com.fetch.downloader.data.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import com.fetch.downloader.data.model.DownloadFormat
import com.fetch.downloader.data.model.EngineInfo
import com.fetch.downloader.data.model.EngineInitState
import com.fetch.downloader.data.model.MediaPreview
import com.fetch.downloader.data.model.Platform
import com.fetch.downloader.util.PlatformDetector
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

class MediaEngineRepository(
    private val appContext: Context,
    private val languageRepository: LanguageRepository
) {

    private val tag = "MediaEngineRepository"
    private val instagramPhotoExtractor = InstagramPhotoExtractor()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initMutex = Mutex()
    private var initDeferred: CompletableDeferred<Result<Unit>>? = null

    private val _initState = MutableStateFlow<EngineInitState>(EngineInitState.Initializing)
    val initState: StateFlow<EngineInitState> = _initState.asStateFlow()

    val cookiesFile: File
        get() = File(appContext.filesDir, "cookies.txt")

    val tempDownloadsRoot: File
        get() = File(appContext.cacheDir, "downloads")

    fun startInitialization() {
        scope.launch {
            ensureInitialized()
        }
    }

    suspend fun retryInitialization(): Result<Unit> {
        initMutex.withLock {
            if (_initState.value is EngineInitState.Failed) {
                initDeferred = null
                _initState.value = EngineInitState.Initializing
            }
        }
        return ensureInitialized()
    }

    suspend fun ensureInitialized(): Result<Unit> {
        val deferred = initMutex.withLock {
            initDeferred?.let { return@withLock it }
            val created = CompletableDeferred<Result<Unit>>()
            initDeferred = created
            scope.launch {
                val result = performInit()
                created.complete(result)
            }
            created
        }
        return deferred.await()
    }

    private fun performInit(): Result<Unit> {
        return try {
            YoutubeDL.getInstance().init(appContext)
            FFmpeg.getInstance().init(appContext)
            _initState.value = EngineInitState.Ready
            Result.success(Unit)
        } catch (e: YoutubeDLException) {
            Log.e(tag, "Failed to initialize yt-dlp / FFmpeg", e)
            _initState.value = EngineInitState.Failed(languageRepository.currentStrings.engineInitFailed)
            Result.failure(e)
        } catch (e: Throwable) {
            Log.e(tag, "Unexpected error initializing engine", e)
            _initState.value = EngineInitState.Failed(
                languageRepository.currentStrings.formatEngineInitErrorDetail(e.message ?: "unknown error")
            )
            Result.failure(e)
        }
    }

    suspend fun fetchMediaInfo(
        url: String,
        preferPhotos: Boolean = false
    ): Result<MediaPreview> = withContext(Dispatchers.IO) {
        val platform = PlatformDetector.detectPlatform(url)

        if (platform == Platform.INSTAGRAM && preferPhotos) {
            return@withContext runCatching {
                val post = instagramPhotoExtractor.fetchPost(url, cookiesFile)
                MediaPreview(
                    url = url,
                    platform = Platform.INSTAGRAM,
                    title = post.title,
                    author = post.author,
                    durationSeconds = 0L,
                    thumbnailUrl = post.photoUrls.firstOrNull(),
                    photoUrls = post.photoUrls,
                    isPhotoPost = true
                )
            }
        }

        val initResult = ensureInitialized()
        if (initResult.isFailure) {
            if (platform == Platform.INSTAGRAM) {
                val photoFallback = runCatching {
                    val post = instagramPhotoExtractor.fetchPost(url, cookiesFile)
                    MediaPreview(
                        url = url,
                        platform = Platform.INSTAGRAM,
                        title = post.title,
                        author = post.author,
                        durationSeconds = 0L,
                        thumbnailUrl = post.photoUrls.firstOrNull(),
                        photoUrls = post.photoUrls,
                        isPhotoPost = true
                    )
                }
                if (photoFallback.isSuccess) return@withContext photoFallback
            }
            return@withContext Result.failure(
                initResult.exceptionOrNull() ?: IllegalStateException("Silnik nie został uruchomiony")
            )
        }

        val ytDlpResult = runCatching {
            val request = YoutubeDLRequest(url).apply {
                addOption("--no-playlist")
                addOption("--no-warnings")
                applyCookiesIfPresent(this)
            }

            val info = YoutubeDL.getInstance().getInfo(request)
            val strings = languageRepository.currentStrings
            val title = info.title?.takeIf { it.isNotBlank() } ?: strings.untitled
            val author = info.uploader?.takeIf { it.isNotBlank() } ?: strings.unknownAuthor
            val durationSeconds = info.duration.toLong().coerceAtLeast(0L)
            val thumbnailUrl = info.thumbnail?.takeIf { it.isNotBlank() }

            MediaPreview(
                url = url,
                platform = platform,
                title = title,
                author = author,
                durationSeconds = durationSeconds,
                thumbnailUrl = thumbnailUrl
            )
        }

        if (ytDlpResult.isFailure && platform == Platform.INSTAGRAM) {
            val photoFallback = runCatching {
                val post = instagramPhotoExtractor.fetchPost(url, cookiesFile)
                MediaPreview(
                    url = url,
                    platform = Platform.INSTAGRAM,
                    title = post.title,
                    author = post.author,
                    durationSeconds = 0L,
                    thumbnailUrl = post.photoUrls.firstOrNull(),
                    photoUrls = post.photoUrls,
                    isPhotoPost = true
                )
            }
            if (photoFallback.isSuccess) return@withContext photoFallback
        }

        ytDlpResult
    }

    suspend fun downloadInstagramPhotosToTemp(
        url: String,
        knownPhotoUrls: List<String>,
        onProgress: (progress: Int, statusText: String) -> Unit
    ): Pair<String?, List<File>> = withContext(Dispatchers.IO) {
        if (!tempDownloadsRoot.exists()) {
            tempDownloadsRoot.mkdirs()
        }
        val jobDir = File(tempDownloadsRoot, UUID.randomUUID().toString())
        if (!jobDir.mkdirs()) {
            throw IOException("Nie udało się utworzyć katalogu tymczasowego.")
        }

        try {
            val resolvedTitle: String?
            val urlsToDownload: List<String>

            if (knownPhotoUrls.isNotEmpty()) {
                resolvedTitle = null
                urlsToDownload = knownPhotoUrls
            } else {
                onProgress(-1, languageRepository.currentStrings.statusFindingPhotos)
                val post = instagramPhotoExtractor.fetchPost(url, cookiesFile)
                resolvedTitle = post.title
                urlsToDownload = post.photoUrls
            }

            val files = instagramPhotoExtractor.downloadImagesToDir(
                photoUrls = urlsToDownload,
                targetDir = jobDir,
                cookiesFile = cookiesFile
            ) { completed, count, percent ->
                val statusText = languageRepository.currentStrings.formatDownloadingPhoto(completed, count, percent)
                onProgress(percent, statusText)
            }
            resolvedTitle to files
        } catch (e: Throwable) {
            runCatching { jobDir.deleteRecursively() }
            throw e
        }
    }

    suspend fun downloadToTemp(
        url: String,
        format: DownloadFormat,
        processId: String,
        onProgress: (progress: Int, statusText: String, etaSeconds: Long?) -> Unit
    ): File = withContext(Dispatchers.IO) {
        ensureInitialized().getOrThrow()

        if (!tempDownloadsRoot.exists()) {
            tempDownloadsRoot.mkdirs()
        }
        val jobDir = File(tempDownloadsRoot, UUID.randomUUID().toString())
        if (!jobDir.mkdirs()) {
            throw IOException("Nie udało się utworzyć katalogu tymczasowego.")
        }

        try {
            val request = YoutubeDLRequest(url).apply {
                addOption("--no-playlist")
                addOption("--no-mtime")
                addOption("--no-part")
                addOption("-o", "${jobDir.absolutePath}/%(title).80s.%(ext)s")
                applyCookiesIfPresent(this)

                when (format) {
                    DownloadFormat.VIDEO_MP4 -> {
                        addOption("-f", "bestvideo[ext=mp4]+bestaudio[ext=m4a]/best[ext=mp4]/best")
                        addOption("--merge-output-format", "mp4")
                    }

                    DownloadFormat.AUDIO_MP3 -> {
                        addOption("-f", "bestaudio/best")
                        addOption("-x")
                        addOption("--audio-format", "mp3")
                        addOption("--audio-quality", "192K")
                    }

                    DownloadFormat.IMAGE_JPG -> {
                        throw IllegalArgumentException("Użyj downloadInstagramPhotosToTemp dla trybu zdjęć.")
                    }
                }
            }

            YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, line ->
                val strings = languageRepository.currentStrings
                val lowerLine = line.lowercase()
                when {
                    lowerLine.contains("[extractaudio]") -> {
                        onProgress(-1, strings.statusConvertingMp3, null)
                    }

                    lowerLine.contains("[merger]") ||
                        lowerLine.contains("[fixup") ||
                        lowerLine.contains("merging formats") ||
                        lowerLine.contains("ffmpeg") -> {
                        val label = if (format == DownloadFormat.AUDIO_MP3) {
                            strings.statusConvertingMp3
                        } else {
                            strings.statusMerging
                        }
                        onProgress(-1, label, null)
                    }

                    progress >= 0f -> {
                        val percent = progress.toInt().coerceIn(0, 100)
                        val eta = etaInSeconds.takeIf { it > 0L }
                        onProgress(percent, strings.formatDownloadingPercent(percent), eta)
                    }

                    else -> {
                        onProgress(-1, strings.statusPreparing, null)
                    }
                }
            }

            val allFiles = jobDir.listFiles()?.filter { it.isFile && it.length() > 0L }.orEmpty()
            val exactMatch = allFiles.firstOrNull {
                it.extension.equals(format.extension, ignoreCase = true)
            }
            exactMatch
                ?: allFiles.maxByOrNull { it.length() }
                ?: throw IOException("Nie znaleziono pobranego pliku wyjściowego.")
        } catch (e: Throwable) {
            runCatching { jobDir.deleteRecursively() }
            throw e
        }
    }

    fun cancelProcess(processId: String) {
        runCatching {
            YoutubeDL.getInstance().destroyProcessById(processId)
        }.onFailure {
            Log.w(tag, "Failed to destroy process $processId", it)
        }
    }

    suspend fun updateYtDlp(): Result<String> = withContext(Dispatchers.IO) {
        val initResult = ensureInitialized()
        if (initResult.isFailure) {
            return@withContext Result.failure(
                initResult.exceptionOrNull() ?: IllegalStateException("Silnik nie został uruchomiony")
            )
        }

        runCatching {
            val status = YoutubeDL.getInstance().updateYoutubeDL(
                appContext,
                YoutubeDL.UpdateChannel.STABLE
            )
            val strings = languageRepository.currentStrings
            when (status) {
                YoutubeDL.UpdateStatus.DONE -> {
                    val version = readVersionSafe()
                    if (version != null) {
                        strings.formatEngineUpdatedTo(version)
                    } else {
                        strings.engineUpdatedGeneric
                    }
                }

                YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> {
                    strings.engineAlreadyUpToDate
                }

                null -> {
                    strings.engineUpdateCheckFailed
                }
            }
        }
    }

    suspend fun getEngineInfo(): EngineInfo = withContext(Dispatchers.IO) {
        val version = if (_initState.value is EngineInitState.Ready) {
            readVersionSafe()
        } else {
            null
        }
        val cookies = cookiesFile
        EngineInfo(
            ytDlpVersion = version,
            hasCookiesFile = cookies.exists() && cookies.length() > 0L,
            cookiesSizeBytes = if (cookies.exists()) cookies.length() else 0L,
            cacheSizeBytes = calculateDirectorySize(tempDownloadsRoot)
        )
    }

    suspend fun importCookies(uri: Uri): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val tempFile = File(appContext.filesDir, "cookies.txt.tmp")
            val stream = appContext.contentResolver.openInputStream(uri)
                ?: throw IOException("Nie można otworzyć wybranego pliku.")

            stream.use { input ->
                tempFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }

            if (!tempFile.exists() || tempFile.length() == 0L) {
                tempFile.delete()
                throw IOException("Wybrany plik cookies.txt jest pusty.")
            }

            val target = cookiesFile
            if (target.exists()) target.delete()
            if (!tempFile.renameTo(target)) {
                tempFile.copyTo(target, overwrite = true)
                tempFile.delete()
            }
            target.length()
        }
    }

    suspend fun deleteCookies() = withContext(Dispatchers.IO) {
        runCatching {
            if (cookiesFile.exists()) cookiesFile.delete()
        }
    }

    suspend fun clearTempCache(): Long = withContext(Dispatchers.IO) {
        val root = tempDownloadsRoot
        val sizeBefore = calculateDirectorySize(root)
        if (root.exists()) {
            root.deleteRecursively()
        }
        sizeBefore
    }

    private fun applyCookiesIfPresent(request: YoutubeDLRequest) {
        val file = cookiesFile
        if (file.exists() && file.length() > 0L) {
            request.addOption("--cookies", file.absolutePath)
        }
    }

    private fun readVersionSafe(): String? {
        return runCatching { YoutubeDL.getInstance().version(appContext) }.getOrNull()
    }

    private fun calculateDirectorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }
}
