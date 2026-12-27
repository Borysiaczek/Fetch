package com.fetch.downloader

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.fetch.downloader.data.repository.DownloadStateHolder
import com.fetch.downloader.data.repository.LanguageRepository
import com.fetch.downloader.data.repository.MediaEngineRepository

class AppContainer(application: Application) {
    val languageRepository = LanguageRepository(application.applicationContext)
    val downloadStateHolder = DownloadStateHolder()
    val mediaEngineRepository = MediaEngineRepository(application.applicationContext, languageRepository)
}

class FetchApplication : Application() {

    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        appContainer = AppContainer(this)
        appContainer.mediaEngineRepository.startInitialization()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return

            val progressChannel = NotificationChannel(
                CHANNEL_DOWNLOAD_PROGRESS,
                getString(R.string.channel_download_progress_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.channel_download_progress_desc)
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }

            val resultChannel = NotificationChannel(
                CHANNEL_DOWNLOAD_RESULT,
                getString(R.string.channel_download_result_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.channel_download_result_desc)
            }

            manager.createNotificationChannel(progressChannel)
            manager.createNotificationChannel(resultChannel)
        }
    }

    companion object {
        const val CHANNEL_DOWNLOAD_PROGRESS = "fetch_download_progress"
        const val CHANNEL_DOWNLOAD_RESULT = "fetch_download_result"
    }
}
