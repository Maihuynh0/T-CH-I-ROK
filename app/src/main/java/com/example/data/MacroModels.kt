package com.example.data

import org.json.JSONArray
import org.json.JSONObject

enum class ScriptMode(val label: String) {
    RECORD("Ghi lại"),
    MANUAL("Thủ công"),
    PRESET("RoK Mẫu"),
}

enum class StepActionType(val label: String) {
    TAP("Chạm"),
    LONG_PRESS("Nhấn giữ"),
    SWIPE("Vuốt"),
    BACK("Quay lại"),
    HOME("Trang chủ"),
    RECENTS("Đa nhiệm"),
    SCREENSHOT("Chụp màn hình"),
    WAIT("Chờ"),
    ;

    val isPointerAction: Boolean
        get() = this == TAP || this == LONG_PRESS || this == SWIPE

    val isSystemAction: Boolean
        get() = this == BACK || this == HOME || this == RECENTS || this == SCREENSHOT || this == WAIT
}

enum class StopCondition(val label: String) {
    INFINITE("Không giới hạn"),
    LOOPS("Theo số vòng lặp"),
    DURATION("Theo thời gian"),
}

enum class ThemeOption(val label: String) {
    DARK("Tối (Mặc định)"),
    LIGHT("Sáng"),
    SYSTEM("Theo hệ thống"),
}

enum class RokEdition(
    val shortLabel: String,
    val displayName: String,
    val packageName: String,
    val regionTag: String,
) {
    GAMOTA(
        shortLabel = "RoK Gamota",
        displayName = "Rise of Kingdoms - Gamota",
        packageName = "com.rok.gp.vn",
        regionTag = "VN",
    ),
    INTERNATIONAL(
        shortLabel = "RoK Quốc tế",
        displayName = "Rise of Kingdoms: Lost Crusade",
        packageName = "com.lilithgame.roc.gp",
        regionTag = "QT",
    ),
}

enum class CanvasAspect(
    val label: String,
    val ratio: Float?,
) {
    LANDSCAPE_16_9("Ngang 16:9", 16f / 9f),
    LANDSCAPE_20_9("Ngang 20:9", 20f / 9f),
    TABLET_4_3("Máy bảng 4:3", 4f / 3f),
    FULL_SCREEN("Toàn màn hình", null),
}

data class MacroStep(
    val id: Long = 0L,
    val scriptId: Long = 0L,
    val orderIndex: Int = 0,
    val actionType: StepActionType = StepActionType.TAP,
    val startX: Float = 0.5f,
    val startY: Float = 0.5f,
    val endX: Float = 0.5f,
    val endY: Float = 0.5f,
    val delayBeforeMs: Long = 450L,
    val durationMs: Long = 80L,
    val repeatCount: Int = 1,
    val label: String = "",
)

data class MacroScript(
    val id: Long = 0L,
    val name: String,
    val description: String = "",
    val mode: ScriptMode = ScriptMode.MANUAL,
    val category: String = "Tùy chỉnh",
    val loopCount: Int = 1,
    val speedMultiplier: Float = 1.0f,
    val jitterMs: Long = 35L,
    val jitterPx: Int = 6,
    val stopCondition: StopCondition = StopCondition.LOOPS,
    val stopDurationMinutes: Int = 10,
    val updatedAt: Long = System.currentTimeMillis(),
    val steps: List<MacroStep> = emptyList(),
) {
    val estimatedSingleRunMs: Long
        get() = steps.sumOf { (it.delayBeforeMs + it.durationMs) * it.repeatCount.coerceAtLeast(1) }
}

data class CombinationEntry(
    val id: Long = 0L,
    val combinationId: Long = 0L,
    val scriptId: Long,
    val scriptName: String = "",
    val orderIndex: Int = 0,
    val repeatCount: Int = 1,
    val delayAfterMs: Long = 1000L,
    val speedMultiplier: Float = 1.0f,
)

data class Combination(
    val id: Long = 0L,
    val name: String,
    val description: String = "",
    val loopCount: Int = 1,
    val globalSpeed: Float = 1.0f,
    val jitterMs: Long = 50L,
    val jitterPx: Int = 8,
    val stopCondition: StopCondition = StopCondition.LOOPS,
    val stopDurationMinutes: Int = 30,
    val updatedAt: Long = System.currentTimeMillis(),
    val entries: List<CombinationEntry> = emptyList(),
)

data class RunLog(
    val id: Long = 0L,
    val title: String,
    val sourceType: String,
    val loopsCompleted: Int,
    val stepsExecuted: Int,
    val durationMs: Long,
    val status: String,
    val timestamp: Long = System.currentTimeMillis(),
)

data class MacroSettings(
    val defaultTapDelayMs: Long = 450L,
    val defaultHoldDurationMs: Long = 600L,
    val defaultSwipeDurationMs: Long = 320L,
    val defaultLoopCount: Int = 3,
    val defaultSpeed: Float = 1.0f,
    val defaultJitterMs: Long = 40L,
    val defaultJitterPx: Int = 6,
    val defaultStopCondition: StopCondition = StopCondition.LOOPS,
    val defaultStopMinutes: Int = 15,
    val showGridOverlay: Boolean = true,
    val hapticFeedback: Boolean = true,
    val themeOption: ThemeOption = ThemeOption.DARK,
    val preferredEdition: RokEdition = RokEdition.GAMOTA,
    val preferredAspect: CanvasAspect = CanvasAspect.LANDSCAPE_16_9,
    val autoLaunchGame: Boolean = true,
)

object MacroJsonCodec {
    fun exportScript(script: MacroScript): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("app", "RoK Macro")
        root.put("name", script.name)
        root.put("description", script.description)
        root.put("mode", script.mode.name)
        root.put("category", script.category)
        root.put("loopCount", script.loopCount)
        root.put("speedMultiplier", script.speedMultiplier.toDouble())
        root.put("jitterMs", script.jitterMs)
        root.put("jitterPx", script.jitterPx)
        root.put("stopCondition", script.stopCondition.name)
        root.put("stopDurationMinutes", script.stopDurationMinutes)
        val arr = JSONArray()
        script.steps.sortedBy { it.orderIndex }.forEach { step ->
            val obj = JSONObject()
            obj.put("orderIndex", step.orderIndex)
            obj.put("actionType", step.actionType.name)
            obj.put("startX", step.startX.toDouble())
            obj.put("startY", step.startY.toDouble())
            obj.put("endX", step.endX.toDouble())
            obj.put("endY", step.endY.toDouble())
            obj.put("delayBeforeMs", step.delayBeforeMs)
            obj.put("durationMs", step.durationMs)
            obj.put("repeatCount", step.repeatCount)
            obj.put("label", step.label)
            arr.put(obj)
        }
        root.put("steps", arr)
        return root.toString(2)
    }

    fun importScript(jsonText: String): Result<MacroScript> = runCatching {
        val root = JSONObject(jsonText.trim())
        val name = root.optString("name", "").ifBlank { "Kịch bản nhập" }
        val mode = runCatching { ScriptMode.valueOf(root.optString("mode", ScriptMode.MANUAL.name)) }
            .getOrDefault(ScriptMode.MANUAL)
        val stopCond = runCatching {
            StopCondition.valueOf(root.optString("stopCondition", StopCondition.LOOPS.name))
        }.getOrDefault(StopCondition.LOOPS)
        val arr = root.optJSONArray("steps") ?: JSONArray()
        val steps = mutableListOf<MacroStep>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val actionType = runCatching {
                StepActionType.valueOf(obj.optString("actionType", StepActionType.TAP.name))
            }.getOrDefault(StepActionType.TAP)
            steps.add(
                MacroStep(
                    orderIndex = obj.optInt("orderIndex", i),
                    actionType = actionType,
                    startX = obj.optDouble("startX", 0.5).toFloat().coerceIn(0.02f, 0.98f),
                    startY = obj.optDouble("startY", 0.5).toFloat().coerceIn(0.02f, 0.98f),
                    endX = obj.optDouble("endX", 0.5).toFloat().coerceIn(0.02f, 0.98f),
                    endY = obj.optDouble("endY", 0.5).toFloat().coerceIn(0.02f, 0.98f),
                    delayBeforeMs = obj.optLong("delayBeforeMs", 450L).coerceAtLeast(50L),
                    durationMs = obj.optLong("durationMs", 80L).coerceIn(30L, 60_000L),
                    repeatCount = obj.optInt("repeatCount", 1).coerceIn(1, 99),
                    label = obj.optString("label", ""),
                )
            )
        }
        MacroScript(
            name = name,
            description = root.optString("description", "Nhập từ JSON"),
            mode = if (mode == ScriptMode.PRESET) ScriptMode.MANUAL else mode,
            category = root.optString("category", "Đã nhập"),
            loopCount = root.optInt("loopCount", 1).coerceIn(1, 999),
            speedMultiplier = root.optDouble("speedMultiplier", 1.0).toFloat().coerceIn(0.25f, 4.0f),
            jitterMs = root.optLong("jitterMs", 35L).coerceIn(0L, 500L),
            jitterPx = root.optInt("jitterPx", 6).coerceIn(0, 40),
            stopCondition = stopCond,
            stopDurationMinutes = root.optInt("stopDurationMinutes", 10).coerceIn(1, 240),
            updatedAt = System.currentTimeMillis(),
            steps = steps,
        )
    }
}
