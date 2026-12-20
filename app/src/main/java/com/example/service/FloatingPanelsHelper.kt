package com.example.service

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.example.data.Combination
import com.example.data.MacroScript
import com.example.data.StopCondition

data class FloatingTimingConfig(
    val name: String,
    val loopCount: Int,
    val speedMultiplier: Float,
    val defaultDelayMs: Long,
    val defaultDurationMs: Long,
    val jitterMs: Long,
    val jitterPx: Int,
    val stopDurationMinutes: Int,
    val stopCondition: StopCondition,
)

/**
 * Các bảng nổi (Lưu trữ kịch bản & Cài đặt nhập số thời gian) hiển thị trực tiếp
 * trên Rise of Kingdoms mà không cần quay lại ứng dụng.
 */
object FloatingPanelsHelper {

    private fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    private fun roundedBg(colorHex: String, radiusDp: Int, context: Context, strokeHex: String? = null): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(context, radiusDp).toFloat()
            setColor(Color.parseColor(colorHex))
            if (strokeHex != null) {
                setStroke(dp(context, 1), Color.parseColor(strokeHex))
            }
        }
    }

    fun buildStoragePanel(
        context: Context,
        maxWidthPx: Int,
        maxHeightPx: Int,
        scripts: List<MacroScript>,
        combinations: List<Combination>,
        initialTabCombos: Boolean,
        onSwitchTab: (Boolean) -> Unit,
        onRunScript: (MacroScript) -> Unit,
        onLoadScript: (MacroScript) -> Unit,
        onDeleteScript: (MacroScript) -> Unit,
        onRunCombination: (Combination) -> Unit,
        onDeleteCombination: (Combination) -> Unit,
        onClose: () -> Unit,
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 14), dp(context, 12), dp(context, 14), dp(context, 12))
            background = roundedBg("#F2111724", 18, context, "#AAE5B24C")
            layoutParams = ViewGroup.LayoutParams(maxWidthPx, maxHeightPx)
        }

        // Header
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        }
        val title = TextView(context).apply {
            text = "Lưu trữ kịch bản"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#F5D27D"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeBtn = TextView(context).apply {
            text = "✕"
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#CFD8E6"))
            width = dp(context, 36)
            height = dp(context, 36)
            setOnClickListener { onClose() }
        }
        header.addView(title)
        header.addView(closeBtn)
        root.addView(header)

        // Tabs: Kịch bản / Chuỗi
        val tabRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(context, 6), 0, dp(context, 8))
        }
        val tabScripts = TextView(context).apply {
            text = "Kịch bản (${scripts.size})"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(context, 10), dp(context, 8), dp(context, 10), dp(context, 8))
            setTextColor(if (!initialTabCombos) Color.parseColor("#0E1117") else Color.parseColor("#BAC6DA"))
            background = roundedBg(if (!initialTabCombos) "#E5B24C" else "#1D2638", 10, context)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(context, 6)
            }
            setOnClickListener { onSwitchTab(false) }
        }
        val tabCombos = TextView(context).apply {
            text = "Chuỗi (${combinations.size})"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(context, 10), dp(context, 8), dp(context, 10), dp(context, 8))
            setTextColor(if (initialTabCombos) Color.parseColor("#0E1117") else Color.parseColor("#BAC6DA"))
            background = roundedBg(if (initialTabCombos) "#B084F5" else "#1D2638", 10, context)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { onSwitchTab(true) }
        }
        tabRow.addView(tabScripts)
        tabRow.addView(tabCombos)
        root.addView(tabRow)

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f,
            )
        }
        val listLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        if (!initialTabCombos) {
            if (scripts.isEmpty()) {
                listLayout.addView(emptyText(context, "Chưa có bản lưu nào. Bấm ● để ghi trực tiếp trong game."))
            } else {
                scripts.forEach { script ->
                    listLayout.addView(
                        buildScriptRow(
                            context = context,
                            title = script.name,
                            meta = "${script.steps.size} bước · ${if (script.stopCondition == StopCondition.INFINITE) "Lặp ∞" else "Lặp ${script.loopCount}×"} · ${script.speedMultiplier}x",
                            accentHex = "#E5B24C",
                            onRun = { onRunScript(script) },
                            onLoad = { onLoadScript(script) },
                            onDelete = { onDeleteScript(script) },
                        )
                    )
                }
            }
        } else {
            if (combinations.isEmpty()) {
                listLayout.addView(emptyText(context, "Chưa có chuỗi kết hợp nào."))
            } else {
                combinations.forEach { combo ->
                    listLayout.addView(
                        buildScriptRow(
                            context = context,
                            title = combo.name,
                            meta = "${combo.entries.size} kịch bản · ${combo.globalSpeed}x",
                            accentHex = "#B084F5",
                            onRun = { onRunCombination(combo) },
                            onLoad = null,
                            onDelete = { onDeleteCombination(combo) },
                        )
                    )
                }
            }
        }

        scroll.addView(listLayout)
        root.addView(scroll)
        return root
    }

    private fun emptyText(context: Context, message: String): TextView {
        return TextView(context).apply {
            text = message
            textSize = 12f
            setTextColor(Color.parseColor("#9BA7BC"))
            gravity = Gravity.CENTER
            setPadding(dp(context, 12), dp(context, 24), dp(context, 12), dp(context, 24))
        }
    }

    private fun buildScriptRow(
        context: Context,
        title: String,
        meta: String,
        accentHex: String,
        onRun: () -> Unit,
        onLoad: (() -> Unit)?,
        onDelete: () -> Unit,
    ): View {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(context, 10), dp(context, 8), dp(context, 6), dp(context, 8))
            background = roundedBg("#1A2233", 12, context, "#334157")
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                bottomMargin = dp(context, 6)
            }
        }

        val textCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(context, 6)
            }
        }
        textCol.addView(
            TextView(context).apply {
                text = title
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                maxLines = 1
            }
        )
        textCol.addView(
            TextView(context).apply {
                text = meta
                textSize = 10.5f
                typeface = Typeface.MONOSPACE
                setTextColor(Color.parseColor("#9BA7BC"))
                maxLines = 1
            }
        )
        card.addView(textCol)

        card.addView(actionPill(context, "▶", "#34C77B", "#113524") { onRun() })
        if (onLoad != null) {
            card.addView(actionPill(context, "◎", accentHex, "#2A2412") { onLoad() })
        }
        card.addView(actionPill(context, "🗑", "#FF7070", "#3A1818") { onDelete() })
        return card
    }

    private fun actionPill(
        context: Context,
        symbol: String,
        fgHex: String,
        bgHex: String,
        onClick: () -> Unit,
    ): TextView {
        return TextView(context).apply {
            text = symbol
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(fgHex))
            background = roundedBg(bgHex, 9, context)
            width = dp(context, 34)
            height = dp(context, 34)
            layoutParams = LinearLayout.LayoutParams(dp(context, 34), dp(context, 34)).apply {
                marginStart = dp(context, 4)
            }
            setOnClickListener { onClick() }
        }
    }

    fun buildTimingPanel(
        context: Context,
        maxWidthPx: Int,
        maxHeightPx: Int,
        initial: FloatingTimingConfig,
        onApply: (FloatingTimingConfig, Boolean) -> Unit,
        onClose: () -> Unit,
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 14), dp(context, 12), dp(context, 14), dp(context, 12))
            background = roundedBg("#F5111724", 18, context, "#AAE5B24C")
            layoutParams = ViewGroup.LayoutParams(maxWidthPx, maxHeightPx)
        }

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(
            TextView(context).apply {
                text = "Nhập số thời gian & lưu bản ghi"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#F5D27D"))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        header.addView(
            TextView(context).apply {
                text = "✕"
                textSize = 16f
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#CFD8E6"))
                width = dp(context, 34)
                height = dp(context, 34)
                setOnClickListener { onClose() }
            }
        )
        root.addView(header)

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f,
            )
        }
        val form = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(context, 6), 0, dp(context, 6))
        }

        val nameInput = labeledInput(
            context,
            "Tên bản ghi / kịch bản:",
            initial.name,
            InputType.TYPE_CLASS_TEXT,
        )
        val loopInput = labeledInput(
            context,
            "Số vòng lặp (0 = Vô hạn ∞):",
            if (initial.stopCondition == StopCondition.INFINITE) "0" else initial.loopCount.toString(),
            InputType.TYPE_CLASS_NUMBER,
        )
        val speedInput = labeledInput(
            context,
            "Tốc độ phát (VD: 1.0, 1.5, 2.0):",
            initial.speedMultiplier.toString(),
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL,
        )
        val delayInput = labeledInput(
            context,
            "Độ trễ áp dụng nhanh (ms, 0 = giữ nguyên):",
            "0",
            InputType.TYPE_CLASS_NUMBER,
        )
        val durationInput = labeledInput(
            context,
            "Thời lượng nhấn/vuốt mặc định (ms):",
            initial.defaultDurationMs.toString(),
            InputType.TYPE_CLASS_NUMBER,
        )
        val jitterMsInput = labeledInput(
            context,
            "Lệch thời gian ngẫu nhiên (±ms):",
            initial.jitterMs.toString(),
            InputType.TYPE_CLASS_NUMBER,
        )
        val jitterPxInput = labeledInput(
            context,
            "Lệch tọa độ ngẫu nhiên (±px):",
            initial.jitterPx.toString(),
            InputType.TYPE_CLASS_NUMBER,
        )
        val stopMinInput = labeledInput(
            context,
            "Tự dừng sau (phút, 0 = không giới hạn):",
            if (initial.stopCondition == StopCondition.DURATION) initial.stopDurationMinutes.toString() else "0",
            InputType.TYPE_CLASS_NUMBER,
        )

        listOf(nameInput, loopInput, speedInput, delayInput, durationInput, jitterMsInput, jitterPxInput, stopMinInput)
            .forEach { form.addView(it.first) }

        scroll.addView(form)
        root.addView(scroll)

        fun parseConfig(): FloatingTimingConfig {
            val loops = loopInput.second.text.toString().toIntOrNull() ?: initial.loopCount
            val stopMin = stopMinInput.second.text.toString().toIntOrNull() ?: 0
            val stopCond = when {
                stopMin > 0 -> StopCondition.DURATION
                loops <= 0 -> StopCondition.INFINITE
                else -> StopCondition.LOOPS
            }
            return FloatingTimingConfig(
                name = nameInput.second.text.toString().trim().ifBlank { initial.name },
                loopCount = loops.coerceAtLeast(1),
                speedMultiplier = (speedInput.second.text.toString().replace(',', '.').toFloatOrNull() ?: initial.speedMultiplier)
                    .coerceIn(0.25f, 4.0f),
                defaultDelayMs = (delayInput.second.text.toString().toLongOrNull() ?: 0L).coerceAtLeast(0L),
                defaultDurationMs = (durationInput.second.text.toString().toLongOrNull() ?: initial.defaultDurationMs)
                    .coerceIn(30L, 60_000L),
                jitterMs = (jitterMsInput.second.text.toString().toLongOrNull() ?: initial.jitterMs)
                    .coerceIn(0L, 5000L),
                jitterPx = (jitterPxInput.second.text.toString().toIntOrNull() ?: initial.jitterPx)
                    .coerceIn(0, 80),
                stopDurationMinutes = stopMin.coerceAtLeast(1),
                stopCondition = stopCond,
            )
        }

        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(context, 8), 0, 0)
        }
        val applyBtn = TextView(context).apply {
            text = "Áp dụng"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = roundedBg("#253349", 10, context)
            setPadding(0, dp(context, 10), 0, dp(context, 10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(context, 6)
            }
            setOnClickListener { onApply(parseConfig(), false) }
        }
        val saveBtn = TextView(context).apply {
            text = "Lưu vào kho"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#0E1117"))
            background = roundedBg("#E5B24C", 10, context)
            setPadding(0, dp(context, 10), 0, dp(context, 10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { onApply(parseConfig(), true) }
        }
        btnRow.addView(applyBtn)
        btnRow.addView(saveBtn)
        root.addView(btnRow)
        return root
    }

    private fun labeledInput(
        context: Context,
        labelText: String,
        value: String,
        inputType: Int,
    ): Pair<LinearLayout, EditText> {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                bottomMargin = dp(context, 6)
            }
        }
        row.addView(
            TextView(context).apply {
                text = labelText
                textSize = 11f
                setTextColor(Color.parseColor("#BAC6DA"))
                setPadding(0, 0, 0, dp(context, 2))
            }
        )
        val input = EditText(context).apply {
            setText(value)
            this.inputType = inputType
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#6D7B93"))
            background = roundedBg("#1A2233", 8, context, "#334157")
            setPadding(dp(context, 10), dp(context, 6), dp(context, 10), dp(context, 6))
            isSingleLine = true
        }
        row.addView(input)
        return row to input
    }
}
