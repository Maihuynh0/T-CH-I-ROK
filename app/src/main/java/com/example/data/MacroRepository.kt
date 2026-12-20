package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine

class MacroRepository(
    context: Context,
    private val dao: MacroDao,
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("rok_macro_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settingsFlow: Flow<MacroSettings> = _settings.asStateFlow()

    val scriptsFlow: Flow<List<MacroScript>> = combine(
        dao.observeScripts(),
        dao.observeAllSteps(),
    ) { scripts, allSteps ->
        val stepsByScript = allSteps.groupBy { it.scriptId }
        scripts.map { entity ->
            MacroScript(
                id = entity.id,
                name = entity.name,
                description = entity.description,
                mode = runCatching { ScriptMode.valueOf(entity.mode) }.getOrDefault(ScriptMode.MANUAL),
                category = entity.category,
                loopCount = entity.loopCount,
                speedMultiplier = entity.speedMultiplier,
                jitterMs = entity.jitterMs,
                jitterPx = entity.jitterPx,
                stopCondition = runCatching { StopCondition.valueOf(entity.stopCondition) }
                    .getOrDefault(StopCondition.LOOPS),
                stopDurationMinutes = entity.stopDurationMinutes,
                updatedAt = entity.updatedAt,
                steps = stepsByScript[entity.id].orEmpty().map { s ->
                    MacroStep(
                        id = s.id,
                        scriptId = s.scriptId,
                        orderIndex = s.orderIndex,
                        actionType = runCatching { StepActionType.valueOf(s.actionType) }
                            .getOrDefault(StepActionType.TAP),
                        startX = s.startX,
                        startY = s.startY,
                        endX = s.endX,
                        endY = s.endY,
                        delayBeforeMs = s.delayBeforeMs,
                        durationMs = s.durationMs,
                        repeatCount = s.repeatCount,
                        label = s.label,
                    )
                }.sortedBy { it.orderIndex },
            )
        }
    }

    val combinationsFlow: Flow<List<Combination>> = combine(
        dao.observeCombinations(),
        dao.observeAllCombinationItems(),
        dao.observeScripts(),
    ) { combos, items, scripts ->
        val scriptNames = scripts.associate { it.id to it.name }
        val itemsByCombo = items.groupBy { it.combinationId }
        combos.map { entity ->
            Combination(
                id = entity.id,
                name = entity.name,
                description = entity.description,
                loopCount = entity.loopCount,
                globalSpeed = entity.globalSpeed,
                jitterMs = entity.jitterMs,
                jitterPx = entity.jitterPx,
                stopCondition = runCatching { StopCondition.valueOf(entity.stopCondition) }
                    .getOrDefault(StopCondition.LOOPS),
                stopDurationMinutes = entity.stopDurationMinutes,
                updatedAt = entity.updatedAt,
                entries = itemsByCombo[entity.id].orEmpty().map { item ->
                    CombinationEntry(
                        id = item.id,
                        combinationId = item.combinationId,
                        scriptId = item.scriptId,
                        scriptName = scriptNames[item.scriptId] ?: "Kịch bản đã xóa",
                        orderIndex = item.orderIndex,
                        repeatCount = item.repeatCount,
                        delayAfterMs = item.delayAfterMs,
                        speedMultiplier = item.speedMultiplier,
                    )
                }.sortedBy { it.orderIndex },
            )
        }
    }

    val runLogsFlow: Flow<List<RunLog>> = dao.observeRunLogs().combine(_settings) { logs, _ ->
        logs.map {
            RunLog(
                id = it.id,
                title = it.title,
                sourceType = it.sourceType,
                loopsCompleted = it.loopsCompleted,
                stepsExecuted = it.stepsExecuted,
                durationMs = it.durationMs,
                status = it.status,
                timestamp = it.timestamp,
            )
        }
    }

    suspend fun ensureSeeded() {
        if (dao.countScripts() > 0) return
        val presetIds = mutableListOf<Long>()
        RokPresets.buildDefaultScripts().forEach { script ->
            val id = saveScript(script)
            presetIds.add(id)
        }
        if (presetIds.size >= 3) {
            val starterCombo = Combination(
                name = "Chuỗi Quản Lý Thành Mỗi Giờ",
                description = "Kết hợp thu hoạch tài nguyên → trợ giúp liên minh → huấn luyện lính theo chu kỳ.",
                loopCount = 2,
                globalSpeed = 1.0f,
                jitterMs = 50L,
                jitterPx = 8,
                entries = listOf(
                    CombinationEntry(scriptId = presetIds[0], orderIndex = 0, repeatCount = 1, delayAfterMs = 800L, speedMultiplier = 1.0f),
                    CombinationEntry(scriptId = presetIds[1], orderIndex = 1, repeatCount = 1, delayAfterMs = 900L, speedMultiplier = 1.25f),
                    CombinationEntry(scriptId = presetIds[2], orderIndex = 2, repeatCount = 1, delayAfterMs = 1200L, speedMultiplier = 1.0f),
                ),
            )
            saveCombination(starterCombo)
        }
    }

    suspend fun saveScript(script: MacroScript): Long {
        val now = System.currentTimeMillis()
        val entity = MacroScriptEntity(
            id = script.id,
            name = script.name.trim().ifBlank { "Kịch bản mới" },
            description = script.description.trim(),
            mode = script.mode.name,
            category = script.category.ifBlank { "Tùy chỉnh" },
            loopCount = script.loopCount.coerceIn(1, 999),
            speedMultiplier = script.speedMultiplier.coerceIn(0.25f, 4.0f),
            jitterMs = script.jitterMs.coerceIn(0L, 1000L),
            jitterPx = script.jitterPx.coerceIn(0, 50),
            stopCondition = script.stopCondition.name,
            stopDurationMinutes = script.stopDurationMinutes.coerceIn(1, 240),
            updatedAt = now,
        )
        val scriptId = if (script.id == 0L) {
            dao.insertScript(entity)
        } else {
            dao.updateScript(entity)
            script.id
        }
        val stepEntities = script.steps.mapIndexed { idx, s ->
            MacroStepEntity(
                id = 0L,
                scriptId = scriptId,
                orderIndex = idx,
                actionType = s.actionType.name,
                startX = s.startX.coerceIn(0.02f, 0.98f),
                startY = s.startY.coerceIn(0.02f, 0.98f),
                endX = s.endX.coerceIn(0.02f, 0.98f),
                endY = s.endY.coerceIn(0.02f, 0.98f),
                delayBeforeMs = s.delayBeforeMs.coerceAtLeast(50L),
                durationMs = s.durationMs.coerceIn(30L, 60_000L),
                repeatCount = s.repeatCount.coerceIn(1, 99),
                label = s.label.trim(),
            )
        }
        dao.replaceSteps(scriptId, stepEntities)
        return scriptId
    }

    suspend fun duplicateScript(script: MacroScript): Long {
        return saveScript(
            script.copy(
                id = 0L,
                name = "${script.name} (Bản sao)",
                mode = if (script.mode == ScriptMode.PRESET) ScriptMode.MANUAL else script.mode,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun deleteScript(id: Long) {
        dao.deleteScriptById(id)
    }

    suspend fun saveCombination(combination: Combination): Long {
        val entity = CombinationEntity(
            id = combination.id,
            name = combination.name.trim().ifBlank { "Chuỗi kết hợp mới" },
            description = combination.description.trim(),
            loopCount = combination.loopCount.coerceIn(1, 999),
            globalSpeed = combination.globalSpeed.coerceIn(0.25f, 4.0f),
            jitterMs = combination.jitterMs.coerceIn(0L, 1000L),
            jitterPx = combination.jitterPx.coerceIn(0, 50),
            stopCondition = combination.stopCondition.name,
            stopDurationMinutes = combination.stopDurationMinutes.coerceIn(1, 240),
            updatedAt = System.currentTimeMillis(),
        )
        val comboId = if (combination.id == 0L) {
            dao.insertCombination(entity)
        } else {
            dao.updateCombination(entity)
            combination.id
        }
        val items = combination.entries.mapIndexed { idx, entry ->
            CombinationItemEntity(
                id = 0L,
                combinationId = comboId,
                scriptId = entry.scriptId,
                orderIndex = idx,
                repeatCount = entry.repeatCount.coerceIn(1, 99),
                delayAfterMs = entry.delayAfterMs.coerceIn(0L, 60_000L),
                speedMultiplier = entry.speedMultiplier.coerceIn(0.25f, 4.0f),
            )
        }
        dao.replaceCombinationItems(comboId, items)
        return comboId
    }

    suspend fun deleteCombination(id: Long) {
        dao.deleteCombinationById(id)
    }

    suspend fun addRunLog(
        title: String,
        sourceType: String,
        loopsCompleted: Int,
        stepsExecuted: Int,
        durationMs: Long,
        status: String,
    ) {
        dao.insertRunLog(
            RunLogEntity(
                title = title,
                sourceType = sourceType,
                loopsCompleted = loopsCompleted,
                stepsExecuted = stepsExecuted,
                durationMs = durationMs,
                status = status,
                timestamp = System.currentTimeMillis(),
            )
        )
    }

    suspend fun clearRunLogs() {
        dao.clearRunLogs()
    }

    fun updateSettings(newSettings: MacroSettings) {
        _settings.value = newSettings
        prefs.edit()
            .putLong("defaultTapDelayMs", newSettings.defaultTapDelayMs)
            .putLong("defaultHoldDurationMs", newSettings.defaultHoldDurationMs)
            .putLong("defaultSwipeDurationMs", newSettings.defaultSwipeDurationMs)
            .putInt("defaultLoopCount", newSettings.defaultLoopCount)
            .putFloat("defaultSpeed", newSettings.defaultSpeed)
            .putLong("defaultJitterMs", newSettings.defaultJitterMs)
            .putInt("defaultJitterPx", newSettings.defaultJitterPx)
            .putString("defaultStopCondition", newSettings.defaultStopCondition.name)
            .putInt("defaultStopMinutes", newSettings.defaultStopMinutes)
            .putBoolean("showGridOverlay", newSettings.showGridOverlay)
            .putBoolean("hapticFeedback", newSettings.hapticFeedback)
            .putString("themeOption", newSettings.themeOption.name)
            .putString("preferredEdition", newSettings.preferredEdition.name)
            .putString("preferredAspect", newSettings.preferredAspect.name)
            .putBoolean("autoLaunchGame", newSettings.autoLaunchGame)
            .apply()
    }

    private fun loadSettings(): MacroSettings {
        val stopStr = prefs.getString("defaultStopCondition", StopCondition.LOOPS.name)
        val themeStr = prefs.getString("themeOption", ThemeOption.DARK.name)
        val editionStr = prefs.getString("preferredEdition", RokEdition.GAMOTA.name)
        val aspectStr = prefs.getString("preferredAspect", CanvasAspect.LANDSCAPE_16_9.name)
        return MacroSettings(
            defaultTapDelayMs = prefs.getLong("defaultTapDelayMs", 450L),
            defaultHoldDurationMs = prefs.getLong("defaultHoldDurationMs", 600L),
            defaultSwipeDurationMs = prefs.getLong("defaultSwipeDurationMs", 320L),
            defaultLoopCount = prefs.getInt("defaultLoopCount", 3),
            defaultSpeed = prefs.getFloat("defaultSpeed", 1.0f),
            defaultJitterMs = prefs.getLong("defaultJitterMs", 40L),
            defaultJitterPx = prefs.getInt("defaultJitterPx", 6),
            defaultStopCondition = runCatching { StopCondition.valueOf(stopStr ?: "") }
                .getOrDefault(StopCondition.LOOPS),
            defaultStopMinutes = prefs.getInt("defaultStopMinutes", 15),
            showGridOverlay = prefs.getBoolean("showGridOverlay", true),
            hapticFeedback = prefs.getBoolean("hapticFeedback", true),
            themeOption = runCatching { ThemeOption.valueOf(themeStr ?: "") }
                .getOrDefault(ThemeOption.DARK),
            preferredEdition = runCatching { RokEdition.valueOf(editionStr ?: "") }
                .getOrDefault(RokEdition.GAMOTA),
            preferredAspect = runCatching { CanvasAspect.valueOf(aspectStr ?: "") }
                .getOrDefault(CanvasAspect.LANDSCAPE_16_9),
            autoLaunchGame = prefs.getBoolean("autoLaunchGame", true),
        )
    }
}
