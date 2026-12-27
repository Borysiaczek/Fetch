package com.fetch.downloader.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.fetch.downloader.FetchApplication
import com.fetch.downloader.MainActivity
import com.fetch.downloader.R
import com.fetch.downloader.data.model.DownloadFormat
import com.fetch.downloader.data.model.DownloadState
import com.fetch.downloader.util.ErrorMapper
import com.fetch.downloader.util.MediaStoreSaver
import com.fetch.downloader.util.PlatformDetector
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

class DownloadForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null

    private val appContainer by lazy { (application as FetchApplication).appContainer }
    private val notificationManager by lazy {
        getSystemService(NotificationManager::class.java)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val url = intent.getStringExtra(EXTRA_URL).orEmpty()
                val formatName = intent.getStringExtra(EXTRA_FORMAT)
                val format = formatName?.let {
                    runCatching { DownloadFormat.valueOf(it) }.getOrNull()
                } ?: DownloadFormat.VIDEO_MP4
                val defaultTitle = appContainer.languageRepository.currentStrings.defaultMediaTitle
                val title = intent.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() } ?: defaultTitle
                val photoUrls = intent.getStringArrayListExtra(EXTRA_PHOTO_URLS).orEmpty()

                if (url.isBlank()) {
                    stopSelf()
                    return START_NOT_STICKY
                }

                startDownload(url, format, title, photoUrls)
            }

            ACTION_CANCEL -> {
                cancelActiveDownload()
            }

            else -> {
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startDownload(
        url: String,
        format: DownloadFormat,
        title: String,
        photoUrls: List<String>
    ) {
        if (downloadJob?.isActive == true) {
            return
        }

        val processId = "fetch_${UUID.randomUUID()}"
        val strings = appContainer.languageRepository.currentStrings
        val language = appContainer.languageRepository.currentLanguage
        appContainer.downloadStateHolder.activeProcessId = processId
        appContainer.downloadStateHolder.update(DownloadState.Preparing(title))

        val initialNotification = buildProgressNotification(
            title = title,
            statusText = strings.statusPreparing,
            progress = -1
        )
        startInForeground(initialNotification)

        var lastNotificationMs = 0L
        var lastNotificationProgress = Int.MIN_VALUE
        var lastNotificationStatus = ""

        fun publishProgress(progress: Int, statusText: String, etaSeconds: Long? = null) {
            appContainer.downloadStateHolder.update(
                DownloadState.Downloading(
                    progress = progress,
                    statusText = statusText,
                    etaSeconds = etaSeconds,
                    title = title
                )
            )
            val now = System.currentTimeMillis()
            val statusChanged = statusText != lastNotificationStatus && progress < 0
            val enoughTimePassed = (now - lastNotificationMs) >= 400L
            val significantChange = progress != lastNotificationProgress
            if (statusChanged || (enoughTimePassed && significantChange) || progress == 100) {
                lastNotificationMs = now
                lastNotificationProgress = progress
                lastNotificationStatus = statusText
                notificationManager?.notify(
                    NOTIFICATION_ID_PROGRESS,
                    buildProgressNotification(title, statusText, progress)
                )
            }
        }

        downloadJob = serviceScope.launch {
            var tempJobDir: File? = null
            try {
                if (format == DownloadFormat.IMAGE_JPG) {
                    val (resolvedTitle, downloadedFiles) = appContainer.mediaEngineRepository
                        .downloadInstagramPhotosToTemp(
                            url = url,
                            knownPhotoUrls = photoUrls
                        ) { progress, statusText ->
                            publishProgress(progress, statusText)
                        }

                    tempJobDir = downloadedFiles.firstOrNull()?.parentFile
                    val savingText = strings.statusSavingGallery
                    publishProgress(100, savingText)

                    val baseTitle = title.takeIf { it.isNotBlank() && it != strings.defaultMediaTitle }
                        ?: resolvedTitle
                        ?: "instagram_${System.currentTimeMillis()}"

                    val savedResults = downloadedFiles.mapIndexed { index, file ->
                        val fileBaseName = if (downloadedFiles.size > 1) {
                            "${baseTitle}_${index + 1}"
                        } else {
                            baseTitle
                        }
                        MediaStoreSaver.saveToPublicStorage(
                            context = applicationContext,
                            sourceFile = file,
                            desiredBaseName = fileBaseName,
                            format = DownloadFormat.IMAGE_JPG
                        )
                    }

                    val summaryFileName = if (savedResults.size == 1) {
                        savedResults.first().fileName
                    } else {
                        "${savedResults.first().fileName} (+${savedResults.size - 1})"
                    }

                    appContainer.downloadStateHolder.update(
                        DownloadState.Success(
                            fileName = summaryFileName,
                            folderName = strings.formatFolderDisplayName(DownloadFormat.IMAGE_JPG),
                            format = DownloadFormat.IMAGE_JPG,
                            savedCount = savedResults.size
                        )
                    )

                    postResultNotification(
                        title = strings.notifDownloadFinished,
                        text = strings.formatSavedNotification(
                            DownloadFormat.IMAGE_JPG,
                            summaryFileName,
                            savedResults.size
                        )
                    )
                } else {
                    val tempFile = appContainer.mediaEngineRepository.downloadToTemp(
                        url = url,
                        format = format,
                        processId = processId
                    ) { progress, statusText, etaSeconds ->
                        publishProgress(progress, statusText, etaSeconds)
                    }
                    tempJobDir = tempFile.parentFile

                    val savingText = strings.statusSavingDevice
                    publishProgress(100, savingText)

                    val desiredBaseName = title.takeIf { it.isNotBlank() && it != strings.defaultMediaTitle }
                        ?: tempFile.nameWithoutExtension

                    val saved = MediaStoreSaver.saveToPublicStorage(
                        context = applicationContext,
                        sourceFile = tempFile,
                        desiredBaseName = desiredBaseName,
                        format = format
                    )

                    appContainer.downloadStateHolder.update(
                        DownloadState.Success(
                            fileName = saved.fileName,
                            folderName = strings.formatFolderDisplayName(format),
                            format = format,
                            savedCount = 1
                        )
                    )

                    postResultNotification(
                        title = strings.notifDownloadFinished,
                        text = strings.formatSavedNotification(format, saved.fileName, 1)
                    )
                }
            } catch (_: CancellationException) {
                appContainer.downloadStateHolder.update(DownloadState.Idle)
                notificationManager?.cancel(NOTIFICATION_ID_PROGRESS)
            } catch (e: Throwable) {
                val uiError = ErrorMapper.mapThrowable(e, PlatformDetector.detectPlatform(url), language)
                appContainer.downloadStateHolder.update(
                    DownloadState.Error(
                        message = uiError.message,
                        showCookiesHint = uiError.showCookiesHint
                    )
                )
                postResultNotification(
                    title = strings.notifDownloadError,
                    text = uiError.message
                )
            } finally {
                tempJobDir?.let { jobDir ->
                    runCatching { jobDir.deleteRecursively() }
                }
                appContainer.downloadStateHolder.activeProcessId = null
                ServiceCompat.stopForeground(this@DownloadForegroundService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun cancelActiveDownload() {
        val processId = appContainer.downloadStateHolder.activeProcessId
        if (!processId.isNullOrBlank()) {
            appContainer.mediaEngineRepository.cancelProcess(processId)
        }
        downloadJob?.cancel()
        appContainer.downloadStateHolder.activeProcessId = null
        appContainer.downloadStateHolder.update(DownloadState.Idle)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startInForeground(notification: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID_PROGRESS, notification, type)
    }

    private fun buildProgressNotification(
        title: String,
        statusText: String,
        progress: Int
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = Intent(this, DownloadForegroundService::class.java).apply {
            action = ACTION_CANCEL
        }
        val cancelPendingIntent = PendingIntent.getService(
            this,
            1,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, FetchApplication.CHANNEL_DOWNLOAD_PROGRESS)
            .setSmallIcon(R.drawable.ic_notification_download)
            .setContentTitle(title)
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPendingIntent)
            .setProgress(100, progress.coerceIn(0, 100), progress < 0)
            .addAction(0, appContainer.languageRepository.currentStrings.cancelButton, cancelPendingIntent)
            .build()
    }

    private fun postResultNotification(title: String, text: String) {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            2,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, FetchApplication.CHANNEL_DOWNLOAD_RESULT)
            .setSmallIcon(R.drawable.ic_notification_download)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(openPendingIntent)
            .build()

        notificationManager?.notify(NOTIFICATION_ID_RESULT, notification)
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    companion object {
        const val ACTION_START = "com.fetch.downloader.action.START_DOWNLOAD"
        const val ACTION_CANCEL = "com.fetch.downloader.action.CANCEL_DOWNLOAD"

        private const val EXTRA_URL = "extra_url"
        private const val EXTRA_FORMAT = "extra_format"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_PHOTO_URLS = "extra_photo_urls"

        private const val NOTIFICATION_ID_PROGRESS = 1001
        private const val NOTIFICATION_ID_RESULT = 1002

        fun start(
            context: Context,
            url: String,
            format: DownloadFormat,
            title: String?,
            photoUrls: List<String> = emptyList()
        ) {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_URL, url)
                putExtra(EXTRA_FORMAT, format.name)
                if (!title.isNullOrBlank()) {
                    putExtra(EXTRA_TITLE, title)
                }
                if (photoUrls.isNotEmpty()) {
                    putStringArrayListExtra(EXTRA_PHOTO_URLS, ArrayList(photoUrls))
                }
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun cancel(context: Context) {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_CANCEL
            }
            context.startService(intent)
        }
    }
}
