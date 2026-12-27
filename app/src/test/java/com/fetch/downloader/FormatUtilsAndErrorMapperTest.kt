package com.fetch.downloader

import com.fetch.downloader.data.model.Platform
import com.fetch.downloader.util.ErrorMapper
import com.fetch.downloader.util.FormatUtils
import com.fetch.downloader.util.MediaStoreException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.UnknownHostException

class FormatUtilsAndErrorMapperTest {

    @Test
    fun formatsDurationProperly() {
        assertEquals("--:--", FormatUtils.formatDuration(0))
        assertEquals("--:--", FormatUtils.formatDuration(-5))
        assertEquals("0:07", FormatUtils.formatDuration(7))
        assertEquals("1:05", FormatUtils.formatDuration(65))
        assertEquals("1:01:05", FormatUtils.formatDuration(3665))
    }

    @Test
    fun formatsFileSizeProperly() {
        assertEquals("0 B", FormatUtils.formatFileSize(0))
        assertEquals("512 B", FormatUtils.formatFileSize(512))
        assertTrue(FormatUtils.formatFileSize(2048).endsWith("KB"))
        assertTrue(FormatUtils.formatFileSize(5 * 1024 * 1024).endsWith("MB"))
    }

    @Test
    fun sanitizesIllegalFileNameCharacters() {
        assertEquals("My Video 2026 Test", FormatUtils.sanitizeFileName("My:Video/2026*Test?"))
        assertTrue(FormatUtils.sanitizeFileName("   ").startsWith("media_"))
        assertEquals(10, FormatUtils.sanitizeFileName("abcdefghijklmnop", maxLength = 10).length)
    }

    @Test
    fun mapsNetworkAndAuthAndStorageErrorsToPolishMessages() {
        val networkErr = ErrorMapper.mapThrowable(UnknownHostException("youtube.com"))
        assertTrue(networkErr.message.contains("Brak połączenia z internetem"))
        assertFalse(networkErr.showCookiesHint)

        val igErr = ErrorMapper.mapThrowable(
            RuntimeException("ERROR: [Instagram] Login required. Use --cookies-from-browser or --cookies"),
            Platform.INSTAGRAM
        )
        assertTrue(igErr.showCookiesHint)
        assertTrue(igErr.message.contains("cookies.txt"))

        val unsupportedErr = ErrorMapper.mapThrowable(RuntimeException("ERROR: Unsupported URL: https://x.test"))
        assertTrue(unsupportedErr.message.contains("Nieobsługiwany link"))

        val storageErr = ErrorMapper.mapThrowable(MediaStoreException("Błąd zapisu"))
        assertTrue(storageErr.message.contains("zapisać pliku"))
    }
}
