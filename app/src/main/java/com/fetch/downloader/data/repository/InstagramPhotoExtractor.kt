package com.fetch.downloader.data.repository

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fetch.downloader.util.NetscapeCookieParser
import com.fetch.downloader.util.PlatformDetector
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.math.BigInteger
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class InstagramPhotoPost(
    val canonicalUrl: String,
    val shortcode: String,
    val title: String,
    val author: String,
    val photoUrls: List<String>
)

class InstagramPhotoExtractor(
    private val client: OkHttpClient = defaultClient(),
    private val objectMapper: ObjectMapper = ObjectMapper()
) {

    fun fetchPost(rawUrl: String, cookiesFile: File?): InstagramPhotoPost {
        val cookies = NetscapeCookieParser.parseForDomain(cookiesFile, "instagram.com")
        val cookieHeader = if (cookies.isNotEmpty()) NetscapeCookieParser.toCookieHeader(cookies) else null
        val csrfToken = cookies["csrftoken"]

        val (canonicalUrl, shortcode) = resolveCanonicalUrlAndShortcode(rawUrl, cookieHeader)
        if (shortcode.isNullOrBlank()) {
            throw IOException("Nie udało się odczytać identyfikatora posta z linku Instagrama.")
        }

        var sawAuthError = false

        // Tier 1: Authenticated API v1 (when cookies.txt is loaded)
        if (!cookieHeader.isNullOrBlank()) {
            val mediaId = shortcodeToMediaId(shortcode)
            val apiUrl = "https://i.instagram.com/api/v1/media/$mediaId/info/"
            val apiRequest = Request.Builder()
                .url(apiUrl)
                .header("User-Agent", DESKTOP_USER_AGENT)
                .header("X-IG-App-ID", IG_WEB_APP_ID)
                .header("Accept", "application/json")
                .header("Cookie", cookieHeader)
                .apply {
                    if (!csrfToken.isNullOrBlank()) header("X-CSRFToken", csrfToken)
                }
                .build()

            val result = executeTextRequest(apiRequest)
            if (result.isAuthWall) sawAuthError = true
            result.body?.let { body ->
                parseApiV1Json(body, canonicalUrl, shortcode)?.let { return it }
            }
        }

        // Tier 2: Web GraphQL endpoint (public or authenticated)
        val variables = URLEncoder.encode("""{"shortcode":"$shortcode"}""", Charsets.UTF_8.name())
        val gqlUrl = "https://www.instagram.com/graphql/query/?doc_id=$GRAPHQL_DOC_ID&variables=$variables"
        val gqlRequest = Request.Builder()
            .url(gqlUrl)
            .header("User-Agent", DESKTOP_USER_AGENT)
            .header("X-IG-App-ID", IG_WEB_APP_ID)
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Referer", canonicalUrl)
            .header("Accept", "application/json")
            .apply {
                if (!cookieHeader.isNullOrBlank()) header("Cookie", cookieHeader)
                if (!csrfToken.isNullOrBlank()) header("X-CSRFToken", csrfToken)
            }
            .build()

        executeTextRequest(gqlRequest).let { result ->
            if (result.isAuthWall) sawAuthError = true
            result.body?.let { body ->
                parseGraphQlJson(body, canonicalUrl, shortcode)?.let { return it }
            }
        }

        // Tier 3: Public embed/captioned page
        val embedUrl = "https://www.instagram.com/p/$shortcode/embed/captioned/"
        val embedRequest = Request.Builder()
            .url(embedUrl)
            .header("User-Agent", DESKTOP_USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml")
            .apply {
                if (!cookieHeader.isNullOrBlank()) header("Cookie", cookieHeader)
            }
            .build()

        executeTextRequest(embedRequest).let { result ->
            if (result.isAuthWall) sawAuthError = true
            result.body?.let { html ->
                parseEmbedHtml(html, canonicalUrl, shortcode)?.let { return it }
            }
        }

        // Tier 4: Post page OpenGraph metadata fallback
        val pageRequest = Request.Builder()
            .url("https://www.instagram.com/p/$shortcode/")
            .header("User-Agent", DESKTOP_USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml")
            .apply {
                if (!cookieHeader.isNullOrBlank()) header("Cookie", cookieHeader)
            }
            .build()

        executeTextRequest(pageRequest).let { result ->
            if (result.isAuthWall) sawAuthError = true
            result.body?.let { html ->
                parseOpenGraphHtml(html, canonicalUrl, shortcode)?.let { return it }
            }
        }

        if (sawAuthError) {
            throw IOException("Login required: Ten post na Instagramie wymaga zalogowania (cookies.txt).")
        }
        throw IOException("Nie znaleziono zdjęć w tym poście na Instagramie.")
    }

    suspend fun downloadImagesToDir(
        photoUrls: List<String>,
        targetDir: File,
        cookiesFile: File?,
        onProgress: (completedIndex: Int, total: Int, percent: Int) -> Unit
    ): List<File> {
        if (photoUrls.isEmpty()) {
            throw IOException("Nie znaleziono zdjęć do pobrania.")
        }
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            throw IOException("Nie udało się utworzyć katalogu tymczasowego.")
        }

        val cookies = NetscapeCookieParser.parseForDomain(cookiesFile, "instagram.com")
        val cookieHeader = if (cookies.isNotEmpty()) NetscapeCookieParser.toCookieHeader(cookies) else null
        val total = photoUrls.size
        val downloadedFiles = mutableListOf<File>()

        try {
            photoUrls.forEachIndexed { index, imageUrl ->
                currentCoroutineContext().ensureActive()
                val request = Request.Builder()
                    .url(imageUrl)
                    .header("User-Agent", DESKTOP_USER_AGENT)
                    .header("Referer", "https://www.instagram.com/")
                    .apply {
                        if (!cookieHeader.isNullOrBlank()) header("Cookie", cookieHeader)
                    }
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("Nie udało się pobrać zdjęcia ${index + 1}/$total (HTTP ${response.code}).")
                    }
                    val body = response.body
                        ?: throw IOException("Pusta odpowiedź podczas pobierania zdjęcia ${index + 1}/$total.")

                    val ext = inferImageExtension(response.header("Content-Type"), imageUrl)
                    val outFile = File(targetDir, "photo_${index + 1}.$ext")
                    val contentLength = body.contentLength()
                    var bytesReadTotal = 0L

                    body.byteStream().use { input ->
                        outFile.outputStream().use { output ->
                            val buffer = ByteArray(32 * 1024)
                            var read = input.read(buffer)
                            while (read >= 0) {
                                currentCoroutineContext().ensureActive()
                                output.write(buffer, 0, read)
                                bytesReadTotal += read
                                if (total == 1 && contentLength > 0L) {
                                    val pct = ((bytesReadTotal * 100L) / contentLength).toInt().coerceIn(0, 100)
                                    onProgress(1, 1, pct)
                                }
                                read = input.read(buffer)
                            }
                        }
                    }

                    if (!outFile.exists() || outFile.length() == 0L) {
                        throw IOException("Pobrane zdjęcie ${index + 1}/$total jest puste.")
                    }
                    downloadedFiles.add(outFile)
                }

                val overallPercent = (((index + 1) * 100) / total).coerceIn(0, 100)
                onProgress(index + 1, total, overallPercent)
            }
            return downloadedFiles
        } catch (e: CancellationException) {
            runCatching { targetDir.deleteRecursively() }
            throw e
        } catch (e: Throwable) {
            runCatching { targetDir.deleteRecursively() }
            throw e
        }
    }

    internal fun shortcodeToMediaId(shortcode: String): String {
        val clean = shortcode.substringBefore('_').trim()
        var result = BigInteger.ZERO
        val base = BigInteger.valueOf(64L)
        for (ch in clean) {
            val digit = SHORTCODE_ALPHABET.indexOf(ch)
            if (digit < 0) break
            result = result.multiply(base).add(BigInteger.valueOf(digit.toLong()))
        }
        return result.toString()
    }

    internal fun parseApiV1Json(
        json: String,
        canonicalUrl: String,
        shortcode: String
    ): InstagramPhotoPost? {
        val root = runCatching { objectMapper.readTree(json) }.getOrNull() ?: return null
        val item = root.path("items").takeIf { it.isArray && it.size() > 0 }?.get(0) ?: return null

        val photoUrls = mutableListOf<String>()
        val carousel = item.path("carousel_media")
        if (carousel.isArray && carousel.size() > 0) {
            val photoSlides = mutableListOf<String>()
            val allSlideImages = mutableListOf<String>()
            for (slide in carousel) {
                val url = bestCandidateUrl(slide.path("image_versions2").path("candidates")) ?: continue
                allSlideImages.add(url)
                if (slide.path("media_type").asInt(1) == 1) {
                    photoSlides.add(url)
                }
            }
            photoUrls.addAll(if (photoSlides.isNotEmpty()) photoSlides else allSlideImages)
        } else {
            bestCandidateUrl(item.path("image_versions2").path("candidates"))?.let {
                photoUrls.add(it)
            }
        }

        val uniquePhotos = photoUrls.distinct()
        if (uniquePhotos.isEmpty()) return null

        val username = item.path("user").path("username").asText("").takeIf { it.isNotBlank() }
        val fullName = item.path("user").path("full_name").asText("").takeIf { it.isNotBlank() }
        val author = username?.let { "@$it" } ?: fullName ?: "Instagram"

        val caption = item.path("caption").path("text").asText("").trim()
        val title = buildPostTitle(caption, author, shortcode)

        return InstagramPhotoPost(
            canonicalUrl = canonicalUrl,
            shortcode = shortcode,
            title = title,
            author = author,
            photoUrls = uniquePhotos
        )
    }

    internal fun parseGraphQlJson(
        json: String,
        canonicalUrl: String,
        shortcode: String
    ): InstagramPhotoPost? {
        val root = runCatching { objectMapper.readTree(json) }.getOrNull() ?: return null
        val dataNode = root.path("data")
        val media = when {
            dataNode.hasNonNull("xdt_shortcode_media") -> dataNode.path("xdt_shortcode_media")
            dataNode.hasNonNull("shortcode_media") -> dataNode.path("shortcode_media")
            else -> return null
        }
        return extractMediaFromGraphQlNode(media, canonicalUrl, shortcode)
    }

    internal fun parseEmbedHtml(
        html: String,
        canonicalUrl: String,
        shortcode: String
    ): InstagramPhotoPost? {
        // Attempt 1: embedded gql_data / shortcode_media JSON inside script tags
        EMBED_GQL_REGEX.find(html)?.let { match ->
            val rawEscaped = match.groupValues[1]
            val unescapedJson = unescapeJsJsonString(rawEscaped)
            runCatching { objectMapper.readTree(unescapedJson) }.getOrNull()?.let { node ->
                val media = when {
                    node.hasNonNull("shortcode_media") -> node.path("shortcode_media")
                    node.hasNonNull("gql_data") -> node.path("gql_data").path("shortcode_media")
                    else -> node
                }
                extractMediaFromGraphQlNode(media, canonicalUrl, shortcode)?.let { return it }
            }
        }

        // Attempt 2: EmbeddedMediaImage <img> tags directly from HTML
        val imageUrls = EMBED_IMG_REGEX.findAll(html)
            .map { unescapeHtmlAndUnicode(it.groupValues[1]) }
            .filter { it.startsWith("http", ignoreCase = true) }
            .distinct()
            .toList()

        if (imageUrls.isEmpty()) return null

        val username = EMBED_USERNAME_REGEX.find(html)?.groupValues?.get(1)?.trim()
            ?.takeIf { it.isNotBlank() }
        val author = username?.let { if (it.startsWith("@")) it else "@$it" } ?: "Instagram"

        val caption = EMBED_CAPTION_REGEX.find(html)?.groupValues?.get(1)
            ?.let { stripHtmlTags(unescapeHtmlAndUnicode(it)).trim() }
            .orEmpty()

        return InstagramPhotoPost(
            canonicalUrl = canonicalUrl,
            shortcode = shortcode,
            title = buildPostTitle(caption, author, shortcode),
            author = author,
            photoUrls = imageUrls
        )
    }

    internal fun parseOpenGraphHtml(
        html: String,
        canonicalUrl: String,
        shortcode: String
    ): InstagramPhotoPost? {
        val ogImage = extractMetaContent(html, "og:image")
            ?.let { unescapeHtmlAndUnicode(it) }
            ?.takeIf { it.startsWith("http", ignoreCase = true) }
            ?: return null

        val ogTitle = extractMetaContent(html, "og:title")
            ?.let { unescapeHtmlAndUnicode(it).trim() }
            .orEmpty()
        val ogDescription = extractMetaContent(html, "og:description")
            ?.let { unescapeHtmlAndUnicode(it).trim() }
            .orEmpty()

        val author = OG_HANDLE_REGEX.find(ogTitle)?.groupValues?.get(1)
            ?.let { "@$it" }
            ?: ogTitle.substringBefore(" on Instagram").trim().takeIf { it.isNotBlank() }
            ?: "Instagram"

        val title = buildPostTitle(ogDescription.ifBlank { ogTitle }, author, shortcode)

        return InstagramPhotoPost(
            canonicalUrl = canonicalUrl,
            shortcode = shortcode,
            title = title,
            author = author,
            photoUrls = listOf(ogImage)
        )
    }

    private fun extractMediaFromGraphQlNode(
        media: JsonNode,
        canonicalUrl: String,
        shortcode: String
    ): InstagramPhotoPost? {
        if (media.isMissingNode || media.isNull) return null

        val photoUrls = mutableListOf<String>()
        val sidecarEdges = media.path("edge_sidecar_to_children").path("edges")
        if (sidecarEdges.isArray && sidecarEdges.size() > 0) {
            val nonVideo = mutableListOf<String>()
            val allNodes = mutableListOf<String>()
            for (edge in sidecarEdges) {
                val node = edge.path("node")
                val url = bestDisplayUrl(node) ?: continue
                allNodes.add(url)
                if (!node.path("is_video").asBoolean(false)) {
                    nonVideo.add(url)
                }
            }
            photoUrls.addAll(if (nonVideo.isNotEmpty()) nonVideo else allNodes)
        } else {
            bestDisplayUrl(media)?.let { photoUrls.add(it) }
        }

        val uniquePhotos = photoUrls.distinct()
        if (uniquePhotos.isEmpty()) return null

        val ownerUsername = media.path("owner").path("username").asText("").takeIf { it.isNotBlank() }
        val ownerFullName = media.path("owner").path("full_name").asText("").takeIf { it.isNotBlank() }
        val author = ownerUsername?.let { "@$it" } ?: ownerFullName ?: "Instagram"

        val caption = media.path("edge_media_to_caption")
            .path("edges")
            .takeIf { it.isArray && it.size() > 0 }
            ?.get(0)
            ?.path("node")
            ?.path("text")
            ?.asText("")
            .orEmpty()
            .trim()

        return InstagramPhotoPost(
            canonicalUrl = canonicalUrl,
            shortcode = shortcode,
            title = buildPostTitle(caption, author, shortcode),
            author = author,
            photoUrls = uniquePhotos
        )
    }

    private fun bestCandidateUrl(candidates: JsonNode): String? {
        if (!candidates.isArray || candidates.size() == 0) return null
        return candidates
            .mapNotNull { node ->
                val url = node.path("url").asText("").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val area = node.path("width").asLong(0L) * node.path("height").asLong(0L)
                url to area
            }
            .maxByOrNull { it.second }
            ?.first
    }

    private fun bestDisplayUrl(node: JsonNode): String? {
        val resources = node.path("display_resources")
        if (resources.isArray && resources.size() > 0) {
            val best = resources
                .mapNotNull { res ->
                    val url = res.path("src").asText("").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val width = res.path("config_width").asLong(0L)
                    val height = res.path("config_height").asLong(0L)
                    url to (width * height)
                }
                .maxByOrNull { it.second }
                ?.first
            if (!best.isNullOrBlank()) return best
        }
        return node.path("display_url").asText("").takeIf { it.isNotBlank() }
    }

    private fun resolveCanonicalUrlAndShortcode(
        rawUrl: String,
        cookieHeader: String?
    ): Pair<String, String?> {
        val directShortcode = PlatformDetector.extractInstagramShortcode(rawUrl)
        if (!directShortcode.isNullOrBlank()) {
            return "https://www.instagram.com/p/$directShortcode/" to directShortcode
        }

        // Handle redirect URLs like /share/p/... or instagr.am/...
        val request = Request.Builder()
            .url(rawUrl)
            .header("User-Agent", DESKTOP_USER_AGENT)
            .apply {
                if (!cookieHeader.isNullOrBlank()) header("Cookie", cookieHeader)
            }
            .build()

        val finalUrl = runCatching {
            client.newCall(request).execute().use { response ->
                response.request.url.toString()
            }
        }.getOrDefault(rawUrl)

        val resolvedShortcode = PlatformDetector.extractInstagramShortcode(finalUrl)
        val canonical = if (!resolvedShortcode.isNullOrBlank()) {
            "https://www.instagram.com/p/$resolvedShortcode/"
        } else {
            finalUrl
        }
        return canonical to resolvedShortcode
    }

    private data class HttpTextResult(
        val body: String?,
        val isAuthWall: Boolean
    )

    private fun executeTextRequest(request: Request): HttpTextResult {
        return try {
            client.newCall(request).execute().use { response ->
                val finalUrl = response.request.url.toString().lowercase()
                val redirectedToLogin = finalUrl.contains("/accounts/login")
                if (response.code == 401 || response.code == 403 || redirectedToLogin) {
                    return HttpTextResult(null, isAuthWall = true)
                }
                if (!response.isSuccessful) {
                    return HttpTextResult(null, isAuthWall = false)
                }
                val body = response.body?.string()
                val bodyLooksLikeLogin = body != null && (
                    body.contains("\"require_login\":true", ignoreCase = true) ||
                        body.contains("login required", ignoreCase = true)
                    )
                HttpTextResult(body = body, isAuthWall = bodyLooksLikeLogin)
            }
        } catch (_: IOException) {
            HttpTextResult(null, isAuthWall = false)
        }
    }

    private fun inferImageExtension(contentType: String?, imageUrl: String): String {
        val lowerType = contentType.orEmpty().lowercase()
        return when {
            lowerType.contains("image/webp") -> "webp"
            lowerType.contains("image/png") -> "png"
            lowerType.contains("image/jpeg") || lowerType.contains("image/jpg") -> "jpg"
            imageUrl.contains(".webp", ignoreCase = true) -> "webp"
            imageUrl.contains(".png", ignoreCase = true) -> "png"
            else -> "jpg"
        }
    }

    private fun buildPostTitle(caption: String, author: String, shortcode: String): String {
        val singleLine = caption.lineSequence().map { it.trim() }.firstOrNull { it.isNotBlank() }
        if (!singleLine.isNullOrBlank()) {
            return if (singleLine.length > 90) singleLine.take(90).trimEnd() + "…" else singleLine
        }
        return if (author.isNotBlank() && author != "Instagram") {
            "Post $author ($shortcode)"
        } else {
            "Instagram $shortcode"
        }
    }

    private fun extractMetaContent(html: String, property: String): String? {
        val escapedProp = Regex.escape(property)
        val regexA = Regex(
            """<meta[^>]*property=["']$escapedProp["'][^>]*content=["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        )
        val regexB = Regex(
            """<meta[^>]*content=["']([^"']+)["'][^>]*property=["']$escapedProp["']""",
            RegexOption.IGNORE_CASE
        )
        return regexA.find(html)?.groupValues?.get(1)
            ?: regexB.find(html)?.groupValues?.get(1)
    }

    private fun unescapeHtmlAndUnicode(input: String): String {
        var text = input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("\\/", "/")
            .replace("\\u0026", "&")
            .replace("\\u003d", "=")
            .replace("\\u003D", "=")
        text = NUMERIC_HTML_ENTITY_REGEX.replace(text) { match ->
            match.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: match.value
        }
        return text
    }

    private fun unescapeJsJsonString(raw: String): String {
        return raw
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
            .replace("\\/", "/")
            .replace("\\u0026", "&")
    }

    private fun stripHtmlTags(input: String): String {
        return HTML_TAG_REGEX.replace(input, " ")
            .replace(MULTI_SPACE_REGEX, " ")
    }

    companion object {
        private const val IG_WEB_APP_ID = "936619743392459"
        private const val GRAPHQL_DOC_ID = "8845758582119845"
        private const val SHORTCODE_ALPHABET =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

        private val EMBED_GQL_REGEX = Regex(
            """window\.__additionalDataLoaded\s*\(\s*['"]extra['"]\s*,\s*(\{.*?\})\s*\)\s*;""",
            setOf(RegexOption.DOT_MATCHES_ALL)
        )
        private val EMBED_IMG_REGEX = Regex(
            """<img[^>]*class=["'][^"']*EmbeddedMediaImage[^"']*["'][^>]*src=["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        )
        private val EMBED_USERNAME_REGEX = Regex(
            """class=["'][^"']*UsernameText[^"']*["'][^>]*>([^<]+)<""",
            RegexOption.IGNORE_CASE
        )
        private val EMBED_CAPTION_REGEX = Regex(
            """<div[^>]*class=["'][^"']*Caption[^"']*["'][^>]*>(.*?)</div>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        private val OG_HANDLE_REGEX = Regex("""\(@([A-Za-z0-9._]+)\)""")
        private val NUMERIC_HTML_ENTITY_REGEX = Regex("""&#(\d+);""")
        private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
        private val MULTI_SPACE_REGEX = Regex("""\s+""")

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
}
