package com.example.accessibility

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CoverDiagnostics(
    val isRunning: Boolean = false,
    val detectedDisplaySummary: String? = null,
    val lastAttachStatus: String? = null,
    val displaysSnapshot: String? = null,
    val hingeAngle: Float? = null,
)

object CoverServiceState {
    private val _diagnostics = MutableStateFlow(CoverDiagnostics())
    val diagnostics: StateFlow<CoverDiagnostics> = _diagnostics.asStateFlow()

    val isRunning: StateFlow<Boolean>
        get() = _isRunning

    private val _isRunning = MutableStateFlow(false)

    fun setRunning(running: Boolean) {
        _isRunning.value = running
        _diagnostics.value = _diagnostics.value.copy(
            isRunning = running,
            lastAttachStatus = if (running) _diagnostics.value.lastAttachStatus else null,
        )
    }

    fun updateDisplaySnapshot(summary: String?, allDisplays: String) {
        _diagnostics.value = _diagnostics.value.copy(
            detectedDisplaySummary = summary ?: _diagnostics.value.detectedDisplaySummary,
            displaysSnapshot = allDisplays,
        )
    }

    fun updateAttachStatus(status: String) {
        _diagnostics.value = _diagnostics.value.copy(lastAttachStatus = status)
    }

    fun updateHingeAngle(angle: Float) {
        _diagnostics.value = _diagnostics.value.copy(hingeAngle = angle)
    }
}
