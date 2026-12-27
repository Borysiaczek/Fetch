package com.fetch.downloader.util

import java.util.Locale

object FormatUtils {
    private val ILLEGAL_CHARS_REGEX = Regex("""[\\/:*?"<>|\u0000-\u001F]""")
    private val WHITESPACE_REGEX = Regex("""\s+""")

    fun formatDuration(seconds: Long): String {
        if (seconds <= 0L) return "--:--"
        val hours = seconds / 3600
        val minutes = (seconds % 3600) / 60
        val secs = seconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, secs)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, secs)
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB")
        var value = bytes.toDouble()
        var unitIndex = 0
        while (value >= 1024.0 && unitIndex < units.lastIndex) {
            value /= 1024.0
            unitIndex++
        }
        val polishLocale = Locale.forLanguageTag("pl-PL")
        return if (unitIndex == 0) {
            "${bytes} B"
        } else {
            String.format(polishLocale, "%.1f %s", value, units[unitIndex])
        }
    }

    fun formatPolishPhotoCount(count: Int): String {
        if (count == 1) return "1 zdjęcie"
        val mod10 = count % 10
        val mod100 = count % 100
        return if (mod10 in 2..4 && mod100 !in 12..14) {
            "$count zdjęcia"
        } else {
            "$count zdjęć"
        }
    }

    fun sanitizeFileName(name: String, maxLength: Int = 80): String {
        val cleaned = name
            .replace(ILLEGAL_CHARS_REGEX, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
            .trimEnd('.', ' ')
        if (cleaned.isBlank()) {
            return "media_${System.currentTimeMillis()}"
        }
        return if (cleaned.length > maxLength) {
            cleaned.substring(0, maxLength).trimEnd('.', ' ')
        } else {
            cleaned
        }
    }
}
