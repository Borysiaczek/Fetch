package com.fetch.downloader

import com.fetch.downloader.data.model.Platform
import com.fetch.downloader.ui.i18n.AppLanguage
import com.fetch.downloader.ui.i18n.EnglishStrings
import com.fetch.downloader.ui.i18n.PolishStrings
import com.fetch.downloader.util.ErrorMapper
import com.fetch.downloader.util.MediaStoreException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.UnknownHostException

class LocalizationTest {

    @Test
    fun resolvesLanguageCodesWithPolishFallback() {
        assertEquals(AppLanguage.PL, AppLanguage.fromCode("pl"))
        assertEquals(AppLanguage.EN, AppLanguage.fromCode("en"))
        assertEquals(AppLanguage.EN, AppLanguage.fromCode("EN"))
        assertEquals(AppLanguage.PL, AppLanguage.fromCode(null))
        assertEquals(AppLanguage.PL, AppLanguage.fromCode("de"))
    }

    @Test
    fun formatsPhotoCountsInPolishAndEnglish() {
        assertEquals("1 zdjęcie", PolishStrings.formatPhotoCount(1))
        assertEquals("2 zdjęcia", PolishStrings.formatPhotoCount(2))
        assertEquals("5 zdjęć", PolishStrings.formatPhotoCount(5))

        assertEquals("1 photo", EnglishStrings.formatPhotoCount(1))
        assertEquals("2 photos", EnglishStrings.formatPhotoCount(2))
        assertEquals("5 photos", EnglishStrings.formatPhotoCount(5))
    }

    @Test
    fun mapsErrorsInEnglishWhenSelected() {
        val network = ErrorMapper.mapThrowable(UnknownHostException("youtube.com"), language = AppLanguage.EN)
        assertTrue(network.message.contains("No internet connection"))
        assertFalse(network.showCookiesHint)

        val igAuth = ErrorMapper.mapThrowable(
            RuntimeException("ERROR: [Instagram] Login required"),
            platform = Platform.INSTAGRAM,
            language = AppLanguage.EN
        )
        assertTrue(igAuth.showCookiesHint)
        assertTrue(igAuth.message.contains("cookies.txt"))

        val unsupported = ErrorMapper.mapThrowable(
            RuntimeException("ERROR: Unsupported URL"),
            language = AppLanguage.EN
        )
        assertTrue(unsupported.message.contains("Unsupported link"))

        val storage = ErrorMapper.mapThrowable(
            MediaStoreException("disk error"),
            language = AppLanguage.EN
        )
        assertTrue(storage.message.contains("Failed to save file"))
    }
}
