package com.fetch.downloader.util

import java.io.File

object NetscapeCookieParser {

    fun parseForDomain(file: File?, targetDomain: String): Map<String, String> {
        if (file == null || !file.exists() || file.length() == 0L) return emptyMap()
        return runCatching {
            file.useLines(Charsets.UTF_8) { lines ->
                parseLines(lines, targetDomain)
            }
        }.getOrDefault(emptyMap())
    }

    fun parseLines(
        lines: Sequence<String>,
        targetDomain: String,
        nowEpochSeconds: Long = System.currentTimeMillis() / 1000L
    ): Map<String, String> {
        val normalizedTarget = targetDomain.trim().lowercase().removePrefix(".")
        if (normalizedTarget.isBlank()) return emptyMap()

        val result = linkedMapOf<String, String>()
        lines.forEach { rawLine ->
            var line = rawLine.trim()
            if (line.isEmpty()) return@forEach

            if (line.startsWith("#HttpOnly_", ignoreCase = true)) {
                line = line.substring("#HttpOnly_".length)
            } else if (line.startsWith("#")) {
                return@forEach
            }

            val parts = line.split('\t')
            if (parts.size < 7) return@forEach

            val rawDomain = parts[0].trim().lowercase().removePrefix(".")
            if (rawDomain.isEmpty()) return@forEach

            val domainMatches = normalizedTarget == rawDomain || normalizedTarget.endsWith(".$rawDomain")
            if (!domainMatches) return@forEach

            val expires = parts[4].trim().toLongOrNull() ?: 0L
            if (expires != 0L && expires < nowEpochSeconds) return@forEach

            val name = parts[5].trim()
            val value = parts[6].trim()
            if (name.isNotEmpty()) {
                result[name] = value
            }
        }
        return result
    }

    fun toCookieHeader(cookies: Map<String, String>): String {
        return cookies.entries.joinToString(separator = "; ") { (key, value) -> "$key=$value" }
    }
}
