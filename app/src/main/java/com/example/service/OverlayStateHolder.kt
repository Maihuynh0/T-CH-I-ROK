package com.example.service

import com.example.data.Combination
import com.example.data.MacroScript
import com.example.data.MacroStep
import com.example.engine.PlaybackPhase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class OverlayStatus(
    val isServiceConnected: Boolean = false,
    val isOverlayVisible: Boolean = false,
    val isRecording: Boolean = false,
    val recordingElapsedMs: Long = 0L,
    val recordedStepCount: Int = 0,
    val playbackPhase: PlaybackPhase = PlaybackPhase.IDLE,
    val activeTitle: String = "",
    val currentLoop: Int = 0,
    val totalLoops: Int = 0,
    val currentStepIndex: Int = -1,
    val totalSteps: Int = 0,
    val statusText: String = "",
    val detectedEditionTag: String? = null,
    val isLandscape: Boolean = false,
)

object OverlayStateHolder {
    private val _status = MutableStateFlow(OverlayStatus())
    val status: StateFlow<OverlayStatus> = _status.asStateFlow()

    @Volatile
    var activeService: RokAccessibilityService? = null

    fun update(transform: (OverlayStatus) -> OverlayStatus) {
        _status.value = transform(_status.value)
    }

    fun showOverlayWithScript(script: MacroScript, autoPlay: Boolean = false): Boolean {
        val svc = activeService ?: return false
        svc.loadScriptAndShowOverlay(script, autoPlay)
        return true
    }

    fun showOverlayWithCombination(
        combination: Combination,
        allScripts: Map<Long, MacroScript>,
        autoPlay: Boolean = true,
    ): Boolean {
        val svc = activeService ?: return false
        svc.loadCombinationAndShowOverlay(combination, allScripts, autoPlay)
        return true
    }

    fun showFloatingBarForRecording(): Boolean {
        val svc = activeService ?: return false
        svc.showOverlayEmptyForRecording()
        return true
    }

    fun hideOverlay() {
        activeService?.hideOverlay()
    }

    fun currentStepsSnapshot(): List<MacroStep> = activeService?.getOverlaySteps().orEmpty()
}
