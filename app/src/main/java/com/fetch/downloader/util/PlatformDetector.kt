package com.fetch.downloader.util

import com.fetch.downloader.data.model.Platform
import java.net.URI

object PlatformDetector {
    private val URL_REGEX = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
    private val TRAILING_PUNCTUATION = charArrayOf('.', ',', ';', ':', ')', ']', '}', '!', '?')
    private val INSTAGRAM_SHORTCODE_REGEX = Regex(
        """https?://(?:www\.|m\.)?instagram\.com(?:/(?!share/)[^/?#]+)?/(?:p|tv|reels?(?!/audio/))/([^/?#&]+)""",
        RegexOption.IGNORE_CASE
    )
    private val INSTAGR_AM_SHORTCODE_REGEX = Regex(
        """https?://(?:www\.)?instagr\.am/p/([^/?#&]+)""",
        RegexOption.IGNORE_CASE
    )
    private val INSTAGRAM_POST_REGEX = Regex(
        """https?://(?:www\.|m\.)?(?:instagram\.com(?:/(?!share/)[^/?#]+)?/p/|instagr\.am/p/)[^/?#&]+""",
        RegexOption.IGNORE_CASE
    )

    fun extractFirstUrl(raw: String): String? {
        val match = URL_REGEX.find(raw) ?: return null
        return match.value.trimEnd(*TRAILING_PUNCTUATION).takeIf { it.isNotBlank() }
    }

    fun detectPlatform(url: String): Platform {
        val candidate = extractFirstUrl(url) ?: url.trim()
        if (candidate.isBlank()) return Platform.UNKNOWN

        val normalized = if (candidate.startsWith("http://", true) || candidate.startsWith("https://", true)) {
            candidate
        } else {
            "https://$candidate"
        }

        val host = runCatching { URI(normalized).host?.lowercase()?.removePrefix("www.") }
            .getOrNull()
            ?: return Platform.UNKNOWN

        return when {
            isHostMatch(host, "youtube.com") ||
                isHostMatch(host, "youtu.be") ||
                isHostMatch(host, "youtube-nocookie.com") -> Platform.YOUTUBE

            isHostMatch(host, "tiktok.com") -> Platform.TIKTOK

            isHostMatch(host, "instagram.com") ||
                isHostMatch(host, "instagr.am") -> Platform.INSTAGRAM

            else -> Platform.UNKNOWN
        }
    }

    fun isSupportedUrl(url: String): Boolean = detectPlatform(url) != Platform.UNKNOWN

    fun extractInstagramShortcode(url: String): String? {
        val candidate = extractFirstUrl(url) ?: url.trim()
        val igMatch = INSTAGRAM_SHORTCODE_REGEX.find(candidate)
        if (igMatch != null) return igMatch.groupValues[1].takeIf { it.isNotBlank() }
        val shortMatch = INSTAGR_AM_SHORTCODE_REGEX.find(candidate)
        return shortMatch?.groupValues?.get(1)?.takeIf { it.isNotBlank() }
    }

    fun isInstagramPostUrl(url: String): Boolean {
        val candidate = extractFirstUrl(url) ?: url.trim()
        return INSTAGRAM_POST_REGEX.containsMatchIn(candidate)
    }

    private fun isHostMatch(host: String, domain: String): Boolean {
        return host == domain || host.endsWith(".$domain")
    }
}
