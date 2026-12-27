package com.fetch.downloader.data.repository

import android.content.Context
import com.fetch.downloader.ui.i18n.AppLanguage
import com.fetch.downloader.ui.i18n.AppStrings
import com.fetch.downloader.ui.i18n.strings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class LanguageRepository(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _language = MutableStateFlow(
        AppLanguage.fromCode(prefs.getString(KEY_APP_LANGUAGE, AppLanguage.PL.code))
    )
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    val currentLanguage: AppLanguage
        get() = _language.value

    val currentStrings: AppStrings
        get() = _language.value.strings()

    fun setLanguage(newLanguage: AppLanguage) {
        if (_language.value == newLanguage) return
        prefs.edit().putString(KEY_APP_LANGUAGE, newLanguage.code).apply()
        _language.value = newLanguage
    }

    companion object {
        private const val PREFS_NAME = "fetch_prefs"
        private const val KEY_APP_LANGUAGE = "app_language"
    }
}
