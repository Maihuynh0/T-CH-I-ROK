package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.Combination
import com.example.data.CombinationEntry
import com.example.data.MacroJsonCodec
import com.example.data.MacroRepository
import com.example.data.MacroScript
import com.example.data.MacroSettings
import com.example.data.MacroStep
import com.example.data.RunLog
import com.example.data.ScriptMode
import com.example.data.StepActionType
import com.example.engine.MacroPlaybackEngine
import com.example.engine.PlaybackState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MainTab {
    HOME,
    SCRIPTS,
    COMBINATIONS,
    SETTINGS,
}

sealed interface AppScreen {
    data object MainTabs : AppScreen
    data class MacroCanvas(
        val startInRecordMode: Boolean = false,
        val autoPlayOnEnter: Boolean = false,
        val activeCombination: Combination? = null,
    ) : AppScreen

    data class CombinationEditor(
        val combination: Combination,
    ) : AppScreen
}

class MacroViewModel(
    private val repository: MacroRepository,
) : ViewModel() {

    val scripts: StateFlow<List<MacroScript>> = repository.scriptsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val combinations: StateFlow<List<Combination>> = repository.combinationsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val runLogs: StateFlow<List<RunLog>> = repository.runLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<MacroSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MacroSettings())

    private val _currentTab = MutableStateFlow(MainTab.HOME)
    val currentTab: StateFlow<MainTab> = _currentTab.asStateFlow()

    private val _currentScreen = MutableStateFlow<AppScreen>(AppScreen.MainTabs)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _editingScript = MutableStateFlow(newDraftScript(ScriptMode.MANUAL))
    val editingScript: StateFlow<MacroScript> = _editingScript.asStateFlow()

    private val _screenshotUri = MutableStateFlow<Uri?>(null)
    val screenshotUri: StateFlow<Uri?> = _screenshotUri.asStateFlow()

    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbar: SharedFlow<String> = _snackbar.asSharedFlow()

    val playbackEngine = MacroPlaybackEngine(viewModelScope) { title, source, loops, steps, dur, status ->
        viewModelScope.launch {
            repository.addRunLog(title, source, loops, steps, dur, status)
        }
    }

    val playbackState: StateFlow<PlaybackState> = playbackEngine.state

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    fun selectTab(tab: MainTab) {
        _currentTab.value = tab
    }

    fun navigateBack() {
        playbackEngine.stop()
        _currentScreen.value = AppScreen.MainTabs
    }

    fun setScreenshotUri(uri: Uri?) {
        _screenshotUri.value = uri
        if (uri != null) {
            emitMessage("Đã nạp ảnh nền game để canh tọa độ")
        } else {
            emitMessage("Đã đặt lại bản đồ mặc định")
        }
    }

    fun openNewScriptCanvas(mode: ScriptMode) {
        val draft = newDraftScript(mode)
        _editingScript.value = draft
        _currentScreen.value = AppScreen.MacroCanvas(
            startInRecordMode = mode == ScriptMode.RECORD,
            autoPlayOnEnter = false,
        )
    }

    fun openScriptCanvas(script: MacroScript, autoPlay: Boolean = false) {
        _editingScript.value = script
        _currentScreen.value = AppScreen.MacroCanvas(
            startInRecordMode = false,
            autoPlayOnEnter = autoPlay,
        )
    }

    fun openCombinationPlayback(combination: Combination) {
        if (combination.entries.isEmpty()) {
            emitMessage("Chuỗi kết hợp chưa có kịch bản nào")
            return
        }
        val firstScript = scripts.value.find { it.id == combination.entries.first().scriptId }
        if (firstScript != null) {
            _editingScript.value = firstScript
        }
        _currentScreen.value = AppScreen.MacroCanvas(
            startInRecordMode = false,
            autoPlayOnEnter = true,
            activeCombination = combination,
        )
    }

    fun openNewCombinationEditor() {
        val cfg = settings.value
        _currentScreen.value = AppScreen.CombinationEditor(
            Combination(
                name = "Chuỗi tự động mới",
                description = "",
                loopCount = cfg.defaultLoopCount,
                globalSpeed = cfg.defaultSpeed,
                jitterMs = cfg.defaultJitterMs,
                jitterPx = cfg.defaultJitterPx,
                stopCondition = cfg.defaultStopCondition,
                stopDurationMinutes = cfg.defaultStopMinutes,
            )
        )
    }

    fun openCombinationEditor(combination: Combination) {
        _currentScreen.value = AppScreen.CombinationEditor(combination)
    }

    fun updateEditingScript(transform: (MacroScript) -> MacroScript) {
        _editingScript.value = transform(_editingScript.value)
    }

    fun addStepToEditingScript(step: MacroStep) {
        _editingScript.value = _editingScript.value.let { current ->
            val updated = current.steps + step.copy(orderIndex = current.steps.size)
            current.copy(steps = updated)
        }
    }

    fun updateStepInEditingScript(index: Int, updatedStep: MacroStep) {
        _editingScript.value = _editingScript.value.let { current ->
            if (index !in current.steps.indices) return@let current
            val mutable = current.steps.toMutableList()
            mutable[index] = updatedStep.copy(orderIndex = index)
            current.copy(steps = mutable)
        }
    }

    fun removeStepFromEditingScript(index: Int) {
        _editingScript.value = _editingScript.value.let { current ->
            if (index !in current.steps.indices) return@let current
            val mutable = current.steps.toMutableList().apply { removeAt(index) }
                .mapIndexed { idx, s -> s.copy(orderIndex = idx) }
            current.copy(steps = mutable)
        }
    }

    fun moveStepInEditingScript(fromIndex: Int, toIndex: Int) {
        _editingScript.value = _editingScript.value.let { current ->
            if (fromIndex !in current.steps.indices || toIndex !in current.steps.indices) return@let current
            val mutable = current.steps.toMutableList()
            val item = mutable.removeAt(fromIndex)
            mutable.add(toIndex, item)
            current.copy(steps = mutable.mapIndexed { idx, s -> s.copy(orderIndex = idx) })
        }
    }

    fun clearEditingSteps() {
        _editingScript.value = _editingScript.value.copy(steps = emptyList())
    }

    fun saveEditingScript() {
        val current = _editingScript.value
        viewModelScope.launch {
            val savedId = repository.saveScript(current)
            _editingScript.value = current.copy(id = savedId, updatedAt = System.currentTimeMillis())
            emitMessage("Đã lưu kịch bản \"${current.name}\"")
        }
    }

    fun duplicateScript(script: MacroScript) {
        viewModelScope.launch {
            repository.duplicateScript(script)
            emitMessage("Đã nhân bản kịch bản")
        }
    }

    fun deleteScript(script: MacroScript) {
        viewModelScope.launch {
            repository.deleteScript(script.id)
            emitMessage("Đã xóa \"${script.name}\"")
        }
    }

    fun importScriptJson(jsonText: String): Boolean {
        val result = MacroJsonCodec.importScript(jsonText)
        return result.fold(
            onSuccess = { script ->
                viewModelScope.launch {
                    repository.saveScript(script)
                    emitMessage("Đã nhập kịch bản \"${script.name}\" (${script.steps.size} bước)")
                }
                true
            },
            onFailure = {
                emitMessage("JSON không hợp lệ. Vui lòng kiểm tra định dạng.")
                false
            },
        )
    }

    fun exportScriptJson(script: MacroScript): String = MacroJsonCodec.exportScript(script)

    fun saveCombination(combination: Combination) {
        viewModelScope.launch {
            repository.saveCombination(combination)
            emitMessage("Đã lưu chuỗi \"${combination.name}\"")
            _currentScreen.value = AppScreen.MainTabs
        }
    }

    fun deleteCombination(combination: Combination) {
        viewModelScope.launch {
            repository.deleteCombination(combination.id)
            emitMessage("Đã xóa chuỗi \"${combination.name}\"")
        }
    }

    fun updateSettings(newSettings: MacroSettings) {
        repository.updateSettings(newSettings)
    }

    fun clearRunLogs() {
        viewModelScope.launch {
            repository.clearRunLogs()
            emitMessage("Đã xóa lịch sử chạy thử")
        }
    }

    fun handleExternalRunIntent(scriptId: Long) {
        viewModelScope.launch {
            val target = scripts.value.find { it.id == scriptId } ?: scripts.value.firstOrNull()
            if (target != null) {
                openScriptCanvas(target, autoPlay = true)
                emitMessage("Khởi chạy từ Intent: ${target.name}")
            } else {
                emitMessage("Không tìm thấy kịch bản ID=$scriptId")
            }
        }
    }

    fun emitMessage(message: String) {
        _snackbar.tryEmit(message)
    }

    private fun newDraftScript(mode: ScriptMode): MacroScript {
        val cfg = settings.value
        val label = if (mode == ScriptMode.RECORD) "Bản ghi mới" else "Kịch bản thủ công"
        return MacroScript(
            id = 0L,
            name = label,
            description = "",
            mode = mode,
            category = if (mode == ScriptMode.RECORD) "Ghi lại" else "Thủ công",
            loopCount = cfg.defaultLoopCount,
            speedMultiplier = cfg.defaultSpeed,
            jitterMs = cfg.defaultJitterMs,
            jitterPx = cfg.defaultJitterPx,
            stopCondition = cfg.defaultStopCondition,
            stopDurationMinutes = cfg.defaultStopMinutes,
            steps = emptyList(),
        )
    }

    fun defaultTapStep(x: Float, y: Float, label: String = ""): MacroStep = MacroStep(
        actionType = StepActionType.TAP,
        startX = x.coerceIn(0.04f, 0.96f),
        startY = y.coerceIn(0.04f, 0.96f),
        endX = x.coerceIn(0.04f, 0.96f),
        endY = y.coerceIn(0.04f, 0.96f),
        delayBeforeMs = settings.value.defaultTapDelayMs,
        durationMs = 80L,
        repeatCount = 1,
        label = label,
    )

    fun defaultSwipeStep(x1: Float, y1: Float, x2: Float, y2: Float, label: String = ""): MacroStep = MacroStep(
        actionType = StepActionType.SWIPE,
        startX = x1.coerceIn(0.04f, 0.96f),
        startY = y1.coerceIn(0.04f, 0.96f),
        endX = x2.coerceIn(0.04f, 0.96f),
        endY = y2.coerceIn(0.04f, 0.96f),
        delayBeforeMs = settings.value.defaultTapDelayMs,
        durationMs = settings.value.defaultSwipeDurationMs,
        repeatCount = 1,
        label = label,
    )

    class Factory(private val repository: MacroRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MacroViewModel(repository) as T
        }
    }
}
