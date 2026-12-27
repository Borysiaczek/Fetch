package com.fetch.downloader

import com.fetch.downloader.data.repository.InstagramPhotoExtractor
import com.fetch.downloader.util.FormatUtils
import com.fetch.downloader.util.NetscapeCookieParser
import com.fetch.downloader.util.PlatformDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InstagramPhotoExtractorTest {

    private val extractor = InstagramPhotoExtractor()

    @Test
    fun extractsInstagramShortcodesAndDetectsPosts() {
        assertEquals("CxYz123AB", PlatformDetector.extractInstagramShortcode("https://www.instagram.com/p/CxYz123AB/?igsh=foo"))
        assertEquals("AbC987", PlatformDetector.extractInstagramShortcode("https://instagram.com/some_user/p/AbC987/"))
        assertEquals("ReeL555", PlatformDetector.extractInstagramShortcode("https://www.instagram.com/reel/ReeL555/"))
        assertEquals("Short1", PlatformDetector.extractInstagramShortcode("https://instagr.am/p/Short1/"))

        assertTrue(PlatformDetector.isInstagramPostUrl("https://www.instagram.com/p/CxYz123AB/"))
        assertTrue(PlatformDetector.isInstagramPostUrl("https://instagr.am/p/Short1/"))
        assertFalse(PlatformDetector.isInstagramPostUrl("https://www.instagram.com/reel/ReeL555/"))
    }

    @Test
    fun convertsShortcodeToNumericMediaId() {
        val mediaId = extractor.shortcodeToMediaId("B")
        assertEquals("1", mediaId)
        val larger = extractor.shortcodeToMediaId("CxYz123AB")
        assertTrue(larger.toBigInteger() > 0.toBigInteger())
    }

    @Test
    fun parsesNetscapeCookiesWithHttpOnlyAndExpiry() {
        val now = 1_700_000_000L
        val lines = sequenceOf(
            "# Netscape HTTP Cookie File",
            "",
            ".instagram.com\tTRUE\t/\tTRUE\t${now + 3600}\tcsrftoken\tabc123",
            "#HttpOnly_.instagram.com\tTRUE\t/\tTRUE\t0\tsessionid\tsecret_val",
            ".instagram.com\tTRUE\t/\tTRUE\t${now - 10}\told_cookie\texpired",
            ".example.com\tTRUE\t/\tTRUE\t${now + 3600}\tother\tignored"
        )
        val parsed = NetscapeCookieParser.parseLines(lines, "instagram.com", nowEpochSeconds = now)
        assertEquals(2, parsed.size)
        assertEquals("abc123", parsed["csrftoken"])
        assertEquals("secret_val", parsed["sessionid"])
        assertTrue(NetscapeCookieParser.toCookieHeader(parsed).contains("csrftoken=abc123"))
    }

    @Test
    fun parsesApiV1SingleAndCarouselPhotos() {
        val singleJson = """
            {
              "items": [{
                "media_type": 1,
                "user": { "username": "photo_author" },
                "caption": { "text": "Zachód słońca" },
                "image_versions2": {
                  "candidates": [
                    { "url": "https://cdn.test/low.jpg", "width": 320, "height": 320 },
                    { "url": "https://cdn.test/high.jpg", "width": 1080, "height": 1350 }
                  ]
                }
              }]
            }
        """.trimIndent()

        val single = extractor.parseApiV1Json(singleJson, "https://www.instagram.com/p/S1/", "S1")
        assertNotNull(single)
        assertEquals("@photo_author", single!!.author)
        assertEquals("Zachód słońca", single.title)
        assertEquals(listOf("https://cdn.test/high.jpg"), single.photoUrls)

        val carouselJson = """
            {
              "items": [{
                "media_type": 8,
                "user": { "username": "car_user" },
                "carousel_media": [
                  { "media_type": 1, "image_versions2": { "candidates": [{ "url": "https://cdn.test/1.jpg", "width": 1080, "height": 1080 }] } },
                  { "media_type": 2, "image_versions2": { "candidates": [{ "url": "https://cdn.test/vid_thumb.jpg", "width": 1080, "height": 1080 }] } },
                  { "media_type": 1, "image_versions2": { "candidates": [{ "url": "https://cdn.test/2.jpg", "width": 1080, "height": 1080 }] } }
                ]
              }]
            }
        """.trimIndent()

        val carousel = extractor.parseApiV1Json(carouselJson, "https://www.instagram.com/p/C1/", "C1")
        assertNotNull(carousel)
        assertEquals(listOf("https://cdn.test/1.jpg", "https://cdn.test/2.jpg"), carousel!!.photoUrls)
    }

    @Test
    fun parsesGraphQlSingleAndSidecarPhotos() {
        val sidecarJson = """
            {
              "data": {
                "xdt_shortcode_media": {
                  "__typename": "GraphSidecar",
                  "owner": { "username": "ig_creator" },
                  "edge_media_to_caption": { "edges": [{ "node": { "text": "Galeria z podróży" } }] },
                  "edge_sidecar_to_children": {
                    "edges": [
                      { "node": { "is_video": false, "display_url": "https://cdn.test/g1_fallback.jpg", "display_resources": [
                        { "src": "https://cdn.test/g1_small.jpg", "config_width": 640, "config_height": 640 },
                        { "src": "https://cdn.test/g1_full.jpg", "config_width": 1080, "config_height": 1080 }
                      ] } },
                      { "node": { "is_video": false, "display_url": "https://cdn.test/g2_full.jpg" } }
                    ]
                  }
                }
              }
            }
        """.trimIndent()

        val post = extractor.parseGraphQlJson(sidecarJson, "https://www.instagram.com/p/G1/", "G1")
        assertNotNull(post)
        assertEquals("@ig_creator", post!!.author)
        assertEquals("Galeria z podróży", post.title)
        assertEquals(listOf("https://cdn.test/g1_full.jpg", "https://cdn.test/g2_full.jpg"), post.photoUrls)
    }

    @Test
    fun parsesEmbedAndOpenGraphHtml() {
        val embedHtml = """
            <span class="UsernameText">jan_kowalski</span>
            <img class="EmbeddedMediaImage" src="https://cdn.test/embed1.jpg?a=1&amp;b=2" />
            <div class="Caption">Super zdjęcie</div>
        """.trimIndent()

        val fromEmbed = extractor.parseEmbedHtml(embedHtml, "https://www.instagram.com/p/E1/", "E1")
        assertNotNull(fromEmbed)
        assertEquals("@jan_kowalski", fromEmbed!!.author)
        assertEquals(listOf("https://cdn.test/embed1.jpg?a=1&b=2"), fromEmbed.photoUrls)

        val ogHtml = """
            <meta property="og:image" content="https://cdn.test/og1.jpg?x=1&amp;y=2" />
            <meta property="og:title" content="Anna (@anna_photo) on Instagram" />
            <meta property="og:description" content="Opis posta z OG" />
        """.trimIndent()

        val fromOg = extractor.parseOpenGraphHtml(ogHtml, "https://www.instagram.com/p/O1/", "O1")
        assertNotNull(fromOg)
        assertEquals("@anna_photo", fromOg!!.author)
        assertEquals("Opis posta z OG", fromOg.title)
        assertEquals(listOf("https://cdn.test/og1.jpg?x=1&y=2"), fromOg.photoUrls)
    }

    @Test
    fun formatsPolishPhotoCounts() {
        assertEquals("1 zdjęcie", FormatUtils.formatPolishPhotoCount(1))
        assertEquals("2 zdjęcia", FormatUtils.formatPolishPhotoCount(2))
        assertEquals("4 zdjęcia", FormatUtils.formatPolishPhotoCount(4))
        assertEquals("5 zdjęć", FormatUtils.formatPolishPhotoCount(5))
        assertEquals("12 zdjęć", FormatUtils.formatPolishPhotoCount(12))
        assertEquals("22 zdjęcia", FormatUtils.formatPolishPhotoCount(22))
    }
}
