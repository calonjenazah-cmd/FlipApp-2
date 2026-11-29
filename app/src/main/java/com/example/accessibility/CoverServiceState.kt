package com.example.accessibility

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object CoverServiceState {
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _detectedDisplaySummary = MutableStateFlow<String?>(null)
    val detectedDisplaySummary: StateFlow<String?> = _detectedDisplaySummary.asStateFlow()

    fun setRunning(running: Boolean) {
        _isRunning.value = running
        if (!running) {
            _detectedDisplaySummary.value = null
        }
    }

    fun updateDisplaySummary(summary: String?) {
        _detectedDisplaySummary.value = summary
    }
}
