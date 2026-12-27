package com.fetch.downloader.util

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.fetch.downloader.data.model.DownloadFormat
import java.io.File
import java.io.IOException

class MediaStoreException(message: String, cause: Throwable? = null) : IOException(message, cause)

data class SavedMediaResult(
    val fileName: String,
    val folderDisplayName: String,
    val relativePath: String
)

object MediaStoreSaver {
    private const val SUBFOLDER = "MediaDownloader"

    fun saveToPublicStorage(
        context: Context,
        sourceFile: File,
        desiredBaseName: String,
        format: DownloadFormat
    ): SavedMediaResult {
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            throw MediaStoreException("Plik tymczasowy jest pusty lub nie istnieje.")
        }

        val (resolvedExtension, resolvedMimeType) = resolveExtensionAndMimeType(sourceFile, format)
        val safeBase = FormatUtils.sanitizeFileName(desiredBaseName)
        val fileName = "$safeBase.$resolvedExtension"

        val baseDirName = when (format) {
            DownloadFormat.VIDEO_MP4 -> Environment.DIRECTORY_MOVIES
            DownloadFormat.AUDIO_MP3 -> Environment.DIRECTORY_MUSIC
            DownloadFormat.IMAGE_JPG -> Environment.DIRECTORY_PICTURES
        }
        val relativePath = "$baseDirName/$SUBFOLDER"

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveWithMediaStoreApi29(context, sourceFile, fileName, resolvedMimeType, format, relativePath)
        } else {
            saveLegacyApi26To28(context, sourceFile, safeBase, resolvedExtension, resolvedMimeType, format, baseDirName, relativePath)
        }
    }

    private fun resolveExtensionAndMimeType(sourceFile: File, format: DownloadFormat): Pair<String, String> {
        if (format != DownloadFormat.IMAGE_JPG) {
            return format.extension to format.mimeType
        }
        return when (sourceFile.extension.lowercase()) {
            "png" -> "png" to "image/png"
            "webp" -> "webp" to "image/webp"
            "jpeg" -> "jpg" to "image/jpeg"
            "jpg" -> "jpg" to "image/jpeg"
            else -> format.extension to format.mimeType
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveWithMediaStoreApi29(
        context: Context,
        sourceFile: File,
        fileName: String,
        mimeType: String,
        format: DownloadFormat,
        relativePath: String
    ): SavedMediaResult {
        val resolver = context.contentResolver
        val collection: Uri = when (format) {
            DownloadFormat.VIDEO_MP4 -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            DownloadFormat.AUDIO_MP3 -> MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            DownloadFormat.IMAGE_JPG -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val itemUri = resolver.insert(collection, values)
            ?: throw MediaStoreException("Nie udało się utworzyć wpisu w MediaStore.")

        try {
            resolver.openOutputStream(itemUri)?.use { output ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: throw MediaStoreException("Nie udało się otworzyć strumienia zapisu.")

            val publishValues = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            resolver.update(itemUri, publishValues, null, null)

            return SavedMediaResult(
                fileName = fileName,
                folderDisplayName = format.folderDisplayName,
                relativePath = relativePath
            )
        } catch (e: Exception) {
            runCatching { resolver.delete(itemUri, null, null) }
            if (e is MediaStoreException) throw e
            throw MediaStoreException("Błąd podczas kopiowania pliku do pamięci urządzenia.", e)
        }
    }

    @Suppress("DEPRECATION")
    private fun saveLegacyApi26To28(
        context: Context,
        sourceFile: File,
        safeBase: String,
        extension: String,
        mimeType: String,
        format: DownloadFormat,
        baseDirName: String,
        relativePath: String
    ): SavedMediaResult {
        val publicDir = File(Environment.getExternalStoragePublicDirectory(baseDirName), SUBFOLDER)
        if (!publicDir.exists() && !publicDir.mkdirs()) {
            throw MediaStoreException("Nie udało się utworzyć folderu docelowego: $relativePath")
        }

        var destination = File(publicDir, "$safeBase.$extension")
        var counter = 1
        while (destination.exists()) {
            destination = File(publicDir, "$safeBase ($counter).$extension")
            counter++
        }

        try {
            sourceFile.inputStream().use { input ->
                destination.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            }
        } catch (e: Exception) {
            runCatching { destination.delete() }
            throw MediaStoreException("Błąd podczas zapisywania pliku.", e)
        }

        MediaScannerConnection.scanFile(
            context,
            arrayOf(destination.absolutePath),
            arrayOf(mimeType),
            null
        )

        return SavedMediaResult(
            fileName = destination.name,
            folderDisplayName = format.folderDisplayName,
            relativePath = relativePath
        )
    }
}
