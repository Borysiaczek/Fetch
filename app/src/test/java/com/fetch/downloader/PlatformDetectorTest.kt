package com.fetch.downloader

import com.fetch.downloader.data.model.Platform
import com.fetch.downloader.util.PlatformDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlatformDetectorTest {

    @Test
    fun detectsYouTubeVariants() {
        assertEquals(Platform.YOUTUBE, PlatformDetector.detectPlatform("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals(Platform.YOUTUBE, PlatformDetector.detectPlatform("https://youtu.be/dQw4w9WgXcQ"))
        assertEquals(Platform.YOUTUBE, PlatformDetector.detectPlatform("https://youtube.com/shorts/abc123"))
        assertEquals(Platform.YOUTUBE, PlatformDetector.detectPlatform("https://music.youtube.com/watch?v=abc123"))
        assertEquals(Platform.YOUTUBE, PlatformDetector.detectPlatform("https://m.youtube.com/watch?v=abc123"))
    }

    @Test
    fun detectsTikTokVariants() {
        assertEquals(Platform.TIKTOK, PlatformDetector.detectPlatform("https://www.tiktok.com/@user/video/1234567890"))
        assertEquals(Platform.TIKTOK, PlatformDetector.detectPlatform("https://vm.tiktok.com/ZGeABCDEF/"))
        assertEquals(Platform.TIKTOK, PlatformDetector.detectPlatform("https://vt.tiktok.com/ZSL123456/"))
    }

    @Test
    fun detectsInstagramVariants() {
        assertEquals(Platform.INSTAGRAM, PlatformDetector.detectPlatform("https://www.instagram.com/reel/CxYz123/"))
        assertEquals(Platform.INSTAGRAM, PlatformDetector.detectPlatform("https://instagram.com/p/CxYz123/"))
        assertEquals(Platform.INSTAGRAM, PlatformDetector.detectPlatform("https://instagr.am/p/CxYz123/"))
    }

    @Test
    fun returnsUnknownForUnsupportedHosts() {
        assertEquals(Platform.UNKNOWN, PlatformDetector.detectPlatform("https://example.com/video"))
        assertEquals(Platform.UNKNOWN, PlatformDetector.detectPlatform("https://notyoutube.com/watch?v=1"))
        assertEquals(Platform.UNKNOWN, PlatformDetector.detectPlatform("https://vimeo.com/12345"))
        assertFalse(PlatformDetector.isSupportedUrl("https://vimeo.com/12345"))
        assertTrue(PlatformDetector.isSupportedUrl("https://youtu.be/abc"))
    }

    @Test
    fun extractsFirstUrlFromSharedTextAndTrimsPunctuation() {
        val shared = "Zobacz ten film: https://www.instagram.com/reel/AbC123/?igsh=xyz."
        assertEquals(
            "https://www.instagram.com/reel/AbC123/?igsh=xyz",
            PlatformDetector.extractFirstUrl(shared)
        )
        assertNull(PlatformDetector.extractFirstUrl("Brak linku w tekście"))
    }
}
