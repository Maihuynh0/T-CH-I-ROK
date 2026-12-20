package com.example.engine

import com.example.data.Combination
import com.example.data.MacroScript
import com.example.data.MacroStep
import com.example.data.StepActionType
import com.example.data.StopCondition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class PlaybackPhase {
    IDLE,
    RUNNING,
    PAUSED,
}

data class ActivePulse(
    val pulseId: Long,
    val stepIndex: Int,
    val actionType: StepActionType,
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val durationMs: Long,
    val label: String,
)

data class PlaybackState(
    val phase: PlaybackPhase = PlaybackPhase.IDLE,
    val title: String = "",
    val currentScriptName: String = "",
    val isCombination: Boolean = false,
    val currentLoop: Int = 0,
    val totalLoops: Int = 1,
    val stopCondition: StopCondition = StopCondition.LOOPS,
    val currentStepIndex: Int = -1,
    val totalStepsInCurrentScript: Int = 0,
    val totalStepsExecuted: Int = 0,
    val elapsedMs: Long = 0L,
    val statusNote: String = "",
    val activePulse: ActivePulse? = null,
    val activeScriptSteps: List<MacroStep> = emptyList(),
)

class MacroPlaybackEngine(
    private val scope: CoroutineScope,
    private val onRunFinished: (title: String, sourceType: String, loops: Int, steps: Int, durationMs: Long, status: String) -> Unit,
) {
    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private var runJob: Job? = null
    private var pulseCounter = 0L
    @Volatile
    private var paused = false

    fun playScript(script: MacroScript) {
        if (script.steps.isEmpty()) return
        stop(logIfActive = false)
        paused = false
        val startTime = System.currentTimeMillis()
        runJob = scope.launch {
            var completedLoops = 0
            var totalStepsExecuted = 0
            val deadlineMs = if (script.stopCondition == StopCondition.DURATION) {
                startTime + script.stopDurationMinutes * 60_000L
            } else {
                Long.MAX_VALUE
            }
            val maxLoops = when (script.stopCondition) {
                StopCondition.INFINITE -> Int.MAX_VALUE
                StopCondition.DURATION -> Int.MAX_VALUE
                StopCondition.LOOPS -> script.loopCount.coerceAtLeast(1)
            }
            var statusLabel = "Hoàn thành"
            try {
                while (isActive && completedLoops < maxLoops && System.currentTimeMillis() < deadlineMs) {
                    val loopNumber = completedLoops + 1
                    val sortedSteps = script.steps.sortedBy { it.orderIndex }
                    _state.value = PlaybackState(
                        phase = PlaybackPhase.RUNNING,
                        title = script.name,
                        currentScriptName = script.name,
                        isCombination = false,
                        currentLoop = loopNumber,
                        totalLoops = if (script.stopCondition == StopCondition.LOOPS) maxLoops else 0,
                        stopCondition = script.stopCondition,
                        currentStepIndex = 0,
                        totalStepsInCurrentScript = sortedSteps.size,
                        totalStepsExecuted = totalStepsExecuted,
                        elapsedMs = System.currentTimeMillis() - startTime,
                        statusNote = "Đang chạy vòng $loopNumber",
                        activeScriptSteps = sortedSteps,
                    )

                    sortedSteps.forEachIndexed { idx, step ->
                        repeat(step.repeatCount.coerceAtLeast(1)) { rep ->
                            if (!isActive || System.currentTimeMillis() >= deadlineMs) return@forEachIndexed
                            waitIfPaused()
                            val speed = script.speedMultiplier.coerceIn(0.25f, 4.0f)
                            val delayMs = computeDelay(step.delayBeforeMs, script.jitterMs, speed)
                            responsiveDelay(delayMs, startTime)
                            if (!isActive || System.currentTimeMillis() >= deadlineMs) return@forEachIndexed
                            waitIfPaused()

                            val jitterNorm = (script.jitterPx.coerceAtLeast(0)) / 1000f
                            val jx = if (jitterNorm > 0f) Random.nextFloat() * jitterNorm * 2 - jitterNorm else 0f
                            val jy = if (jitterNorm > 0f) Random.nextFloat() * jitterNorm * 2 - jitterNorm else 0f
                            val durMs = (step.durationMs / speed).toLong().coerceIn(80L, 4000L)

                            pulseCounter += 1
                            val pulse = ActivePulse(
                                pulseId = pulseCounter,
                                stepIndex = idx,
                                actionType = step.actionType,
                                startX = (step.startX + jx).coerceIn(0.03f, 0.97f),
                                startY = (step.startY + jy).coerceIn(0.03f, 0.97f),
                                endX = (step.endX + jx).coerceIn(0.03f, 0.97f),
                                endY = (step.endY + jy).coerceIn(0.03f, 0.97f),
                                durationMs = durMs,
                                label = step.label.ifBlank { step.actionType.label },
                            )
                            totalStepsExecuted += 1
                            val repTag = if (step.repeatCount > 1) " (${rep + 1}/${step.repeatCount})" else ""
                            val note = when {
                                step.actionType.isSystemAction -> "Mô phỏng: ${step.actionType.label}$repTag"
                                else -> "${step.label.ifBlank { step.actionType.label }}$repTag"
                            }
                            _state.value = _state.value.copy(
                                phase = PlaybackPhase.RUNNING,
                                currentStepIndex = idx,
                                totalStepsExecuted = totalStepsExecuted,
                                elapsedMs = System.currentTimeMillis() - startTime,
                                statusNote = note,
                                activePulse = pulse,
                            )
                            responsiveDelay(durMs + 120L, startTime)
                        }
                    }
                    completedLoops += 1
                }
            } catch (_: kotlinx.coroutines.CancellationException) {
                statusLabel = "Đã dừng"
            } finally {
                val totalDuration = System.currentTimeMillis() - startTime
                onRunFinished(
                    script.name,
                    script.mode.label,
                    completedLoops,
                    totalStepsExecuted,
                    totalDuration,
                    statusLabel,
                )
                _state.value = PlaybackState(
                    phase = PlaybackPhase.IDLE,
                    statusNote = "$statusLabel · $totalStepsExecuted bước",
                )
            }
        }
    }

    fun playCombination(combination: Combination, allScripts: Map<Long, MacroScript>) {
        val validEntries = combination.entries
            .sortedBy { it.orderIndex }
            .mapNotNull { entry ->
                val script = allScripts[entry.scriptId]
                if (script != null && script.steps.isNotEmpty()) entry to script else null
            }
        if (validEntries.isEmpty()) return

        stop(logIfActive = false)
        paused = false
        val startTime = System.currentTimeMillis()
        runJob = scope.launch {
            var completedLoops = 0
            var totalStepsExecuted = 0
            val deadlineMs = if (combination.stopCondition == StopCondition.DURATION) {
                startTime + combination.stopDurationMinutes * 60_000L
            } else {
                Long.MAX_VALUE
            }
            val maxLoops = when (combination.stopCondition) {
                StopCondition.INFINITE -> Int.MAX_VALUE
                StopCondition.DURATION -> Int.MAX_VALUE
                StopCondition.LOOPS -> combination.loopCount.coerceAtLeast(1)
            }
            var statusLabel = "Hoàn thành"
            try {
                while (isActive && completedLoops < maxLoops && System.currentTimeMillis() < deadlineMs) {
                    val loopNumber = completedLoops + 1
                    validEntries.forEach { (entry, script) ->
                        val sortedSteps = script.steps.sortedBy { it.orderIndex }
                        repeat(entry.repeatCount.coerceAtLeast(1)) { subRep ->
                            if (!isActive || System.currentTimeMillis() >= deadlineMs) return@forEach
                            _state.value = PlaybackState(
                                phase = PlaybackPhase.RUNNING,
                                title = combination.name,
                                currentScriptName = "${script.name}" + if (entry.repeatCount > 1) " (${subRep + 1}/${entry.repeatCount})" else "",
                                isCombination = true,
                                currentLoop = loopNumber,
                                totalLoops = if (combination.stopCondition == StopCondition.LOOPS) maxLoops else 0,
                                stopCondition = combination.stopCondition,
                                currentStepIndex = 0,
                                totalStepsInCurrentScript = sortedSteps.size,
                                totalStepsExecuted = totalStepsExecuted,
                                elapsedMs = System.currentTimeMillis() - startTime,
                                statusNote = "Đang chạy: ${script.name}",
                                activeScriptSteps = sortedSteps,
                            )

                            val speed = (combination.globalSpeed * entry.speedMultiplier).coerceIn(0.25f, 4.0f)
                            sortedSteps.forEachIndexed { idx, step ->
                                repeat(step.repeatCount.coerceAtLeast(1)) {
                                    if (!isActive || System.currentTimeMillis() >= deadlineMs) return@forEachIndexed
                                    waitIfPaused()
                                    val delayMs = computeDelay(step.delayBeforeMs, combination.jitterMs, speed)
                                    responsiveDelay(delayMs, startTime)
                                    if (!isActive || System.currentTimeMillis() >= deadlineMs) return@forEachIndexed
                                    waitIfPaused()

                                    val jitterNorm = combination.jitterPx.coerceAtLeast(0) / 1000f
                                    val jx = if (jitterNorm > 0f) Random.nextFloat() * jitterNorm * 2 - jitterNorm else 0f
                                    val jy = if (jitterNorm > 0f) Random.nextFloat() * jitterNorm * 2 - jitterNorm else 0f
                                    val durMs = (step.durationMs / speed).toLong().coerceIn(80L, 4000L)

                                    pulseCounter += 1
                                    totalStepsExecuted += 1
                                    val pulse = ActivePulse(
                                        pulseId = pulseCounter,
                                        stepIndex = idx,
                                        actionType = step.actionType,
                                        startX = (step.startX + jx).coerceIn(0.03f, 0.97f),
                                        startY = (step.startY + jy).coerceIn(0.03f, 0.97f),
                                        endX = (step.endX + jx).coerceIn(0.03f, 0.97f),
                                        endY = (step.endY + jy).coerceIn(0.03f, 0.97f),
                                        durationMs = durMs,
                                        label = step.label.ifBlank { step.actionType.label },
                                    )
                                    _state.value = _state.value.copy(
                                        phase = PlaybackPhase.RUNNING,
                                        currentStepIndex = idx,
                                        totalStepsExecuted = totalStepsExecuted,
                                        elapsedMs = System.currentTimeMillis() - startTime,
                                        statusNote = if (step.actionType.isSystemAction) {
                                            "Mô phỏng: ${step.actionType.label}"
                                        } else {
                                            step.label.ifBlank { step.actionType.label }
                                        },
                                        activePulse = pulse,
                                    )
                                    responsiveDelay(durMs + 120L, startTime)
                                }
                            }
                        }
                        if (entry.delayAfterMs > 0L && isActive) {
                            _state.value = _state.value.copy(
                                statusNote = "Nghỉ chuyển kịch bản (${entry.delayAfterMs}ms)",
                                elapsedMs = System.currentTimeMillis() - startTime,
                            )
                            responsiveDelay(
                                (entry.delayAfterMs / combination.globalSpeed.coerceIn(0.25f, 4.0f)).toLong(),
                                startTime,
                            )
                        }
                    }
                    completedLoops += 1
                }
            } catch (_: kotlinx.coroutines.CancellationException) {
                statusLabel = "Đã dừng"
            } finally {
                val totalDuration = System.currentTimeMillis() - startTime
                onRunFinished(
                    combination.name,
                    "Kết hợp",
                    completedLoops,
                    totalStepsExecuted,
                    totalDuration,
                    statusLabel,
                )
                _state.value = PlaybackState(
                    phase = PlaybackPhase.IDLE,
                    statusNote = "$statusLabel · $totalStepsExecuted bước",
                )
            }
        }
    }

    fun togglePause() {
        if (_state.value.phase == PlaybackPhase.IDLE) return
        paused = !paused
        _state.value = _state.value.copy(
            phase = if (paused) PlaybackPhase.PAUSED else PlaybackPhase.RUNNING,
            statusNote = if (paused) "Đang tạm dừng" else "Tiếp tục chạy",
        )
    }

    fun stop(logIfActive: Boolean = true) {
        val job = runJob
        runJob = null
        paused = false
        if (job != null && job.isActive) {
            job.cancel()
        } else if (!logIfActive) {
            _state.value = PlaybackState()
        }
    }

    private suspend fun waitIfPaused() {
        while (paused) {
            delay(80L)
        }
    }

    private suspend fun responsiveDelay(targetMs: Long, startTime: Long) {
        var remaining = targetMs.coerceAtLeast(40L)
        while (remaining > 0L) {
            waitIfPaused()
            val chunk = remaining.coerceAtMost(80L)
            delay(chunk)
            remaining -= chunk
            _state.value = _state.value.copy(elapsedMs = System.currentTimeMillis() - startTime)
        }
    }

    private fun computeDelay(baseMs: Long, jitterMs: Long, speed: Float): Long {
        val jitter = if (jitterMs > 0L) Random.nextLong(-jitterMs, jitterMs + 1L) else 0L
        return ((baseMs + jitter) / speed).toLong().coerceAtLeast(70L)
    }
}
