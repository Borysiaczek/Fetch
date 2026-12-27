package com.fetch.downloader.data.repository

import com.fetch.downloader.data.model.DownloadState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class DownloadStateHolder {
    private val _state = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val state: StateFlow<DownloadState> = _state.asStateFlow()

    @Volatile
    var activeProcessId: String? = null

    fun update(newState: DownloadState) {
        _state.value = newState
    }

    fun isActive(): Boolean {
        return _state.value is DownloadState.Preparing || _state.value is DownloadState.Downloading
    }
}
