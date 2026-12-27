package com.fetch.downloader.util

import com.fetch.downloader.data.model.Platform
import com.fetch.downloader.ui.i18n.AppLanguage
import com.fetch.downloader.ui.i18n.strings
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

data class UiError(
    val message: String,
    val showCookiesHint: Boolean = false
)

object ErrorMapper {
    fun mapThrowable(
        error: Throwable,
        platform: Platform = Platform.UNKNOWN,
        language: AppLanguage = AppLanguage.PL
    ): UiError {
        val strings = language.strings()
        val rawMessage = error.message.orEmpty()
        val lower = rawMessage.lowercase()

        if (error is MediaStoreException ||
            lower.contains("enospc") ||
            lower.contains("no space left")
        ) {
            return UiError(message = strings.errorStorageSave)
        }

        if (isNetworkError(error, lower)) {
            return UiError(message = strings.errorNoInternet)
        }

        if (lower.contains("nie znaleziono zdjęć") || lower.contains("no photos found")) {
            return UiError(message = strings.errorNoPhotosFound)
        }

        if (platform == Platform.INSTAGRAM && lower.contains("there is no video")) {
            return UiError(
                message = strings.errorNoVideoInPost,
                showCookiesHint = true
            )
        }

        if (isAuthOrCookiesError(lower, platform)) {
            return UiError(
                message = strings.errorLoginOrPrivate,
                showCookiesHint = true
            )
        }

        if (lower.contains("unsupported url")) {
            return UiError(message = strings.errorUnsupportedUrl)
        }

        if (lower.contains("private video") ||
            lower.contains("video unavailable") ||
            lower.contains("has been removed") ||
            lower.contains("copyright") ||
            lower.contains("not available in your country")
        ) {
            return UiError(message = strings.errorUnavailable)
        }

        if (lower.contains("failed to initialize") || lower.contains("silnik")) {
            return UiError(message = strings.errorEngineInitFailed)
        }

        val firstUsefulLine = rawMessage
            .lineSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith("ERROR:", ignoreCase = true) }
            ?.removePrefix("ERROR:")
            ?.trim()
            ?: rawMessage.lineSequence().map { it.trim() }.firstOrNull { it.isNotBlank() }

        return if (!firstUsefulLine.isNullOrBlank()) {
            UiError(message = strings.formatGenericError(firstUsefulLine))
        } else {
            UiError(message = strings.errorUnexpected)
        }
    }

    private fun isNetworkError(error: Throwable, lower: String): Boolean {
        return error is UnknownHostException ||
            error is SocketTimeoutException ||
            error is ConnectException ||
            lower.contains("unable to resolve host") ||
            lower.contains("no address associated") ||
            lower.contains("failed to connect") ||
            lower.contains("connection reset") ||
            lower.contains("network is unreachable") ||
            lower.contains("timed out") ||
            lower.contains("temporary failure in name resolution")
    }

    private fun isAuthOrCookiesError(lower: String, platform: Platform): Boolean {
        val explicitAuth = lower.contains("login required") ||
            lower.contains("sign in to confirm") ||
            lower.contains("cookies") ||
            lower.contains("checkpoint") ||
            lower.contains("rate-limit reached") ||
            lower.contains("http error 401") ||
            lower.contains("http error 403") ||
            lower.contains("empty media response") ||
            lower.contains("requested content is not available") ||
            lower.contains("you need to log in") ||
            lower.contains("private account")

        if (explicitAuth) return true

        return platform == Platform.INSTAGRAM && (
            lower.contains("there is no video") ||
                lower.contains("not available") ||
                lower.contains("429")
            )
    }
}
