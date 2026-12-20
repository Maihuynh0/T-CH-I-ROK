package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.example.RokMacroApp
import com.example.data.Combination
import com.example.data.MacroScript
import com.example.data.MacroStep
import com.example.data.RokEdition
import com.example.data.ScriptMode
import com.example.data.StepActionType
import com.example.data.StopCondition
import com.example.engine.PlaybackPhase
import com.example.ui.components.formatClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Dịch vụ Trợ năng thực hiện chạm/nhấn giữ/vuốt thật trên toàn màn hình
 * và hiển thị thanh điều khiển nổi trên Rise of Kingdoms (thời gian ghi không giới hạn).
 */
class RokAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var windowManager: WindowManager

    private var controlBarView: View? = null
    private var controlBarParams: WindowManager.LayoutParams? = null
    private var statusBadgeText: TextView? = null
    private var btnPlayPause: TextView? = null
    private var btnRecord: TextView? = null

    private var captureOverlayView: View? = null
    private val markerViews = mutableListOf<View>()

    private var activeScript: MacroScript = MacroScript(
        name = "Bản ghi trực tiếp",
        mode = ScriptMode.RECORD,
        category = "Ghi lại",
        loopCount = 1,
        stopCondition = StopCondition.INFINITE,
    )
    private var activeCombination: Combination? = null
    private var comboScriptsMap: Map<Long, MacroScript> = emptyMap()
    private val overlaySteps = mutableListOf<MacroStep>()

    private var playbackJob: Job? = null
    private var recordingTimerJob: Job? = null
    @Volatile
    private var paused = false
    private var isRecording = false
    private var recordStartMs = 0L
    private var lastTouchUpMs = 0L

    private var lastIsLandscape = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        lastIsLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        OverlayStateHolder.activeService = this
        OverlayStateHolder.update {
            it.copy(isServiceConnected = true, isLandscape = lastIsLandscape)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val nowLandscape = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        val orientationChanged = nowLandscape != lastIsLandscape
        lastIsLandscape = nowLandscape
        OverlayStateHolder.update { it.copy(isLandscape = nowLandscape) }

        if (controlBarView != null) {
            if (orientationChanged) {
                // Dựng lại thanh điều khiển theo hướng mới (Ngang -> thanh ngang gọn, Dọc -> thanh dọc)
                controlBarView?.let { runCatching { windowManager.removeView(it) } }
                controlBarView = null
                controlBarParams = null
                showFloatingBar()
            } else {
                clampControlBarInsideScreen()
            }
            refreshMarkers()
            updateBarUi()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Chỉ nhận diện tên gói trò chơi mục tiêu để hiển thị nhãn VN / QT trên thanh nổi.
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString() ?: return
            val tag = when (pkg) {
                RokEdition.GAMOTA.packageName -> RokEdition.GAMOTA.regionTag
                RokEdition.INTERNATIONAL.packageName -> RokEdition.INTERNATIONAL.regionTag
                else -> null
            }
            if (tag != null && tag != OverlayStateHolder.status.value.detectedEditionTag) {
                OverlayStateHolder.update { it.copy(detectedEditionTag = tag) }
                updateBarUi()
            }
        }
    }

    override fun onInterrupt() {
        stopPlayback()
        stopRecording()
    }

    override fun onDestroy() {
        super.onDestroy()
        stopPlayback()
        stopRecording()
        hideOverlay()
        OverlayStateHolder.activeService = null
        OverlayStateHolder.update {
            it.copy(
                isServiceConnected = false,
                isOverlayVisible = false,
                isRecording = false,
                playbackPhase = PlaybackPhase.IDLE,
            )
        }
        serviceScope.cancel()
    }

    fun getOverlaySteps(): List<MacroStep> = overlaySteps.toList()

    fun loadScriptAndShowOverlay(script: MacroScript, autoPlay: Boolean) {
        activeCombination = null
        activeScript = script
        overlaySteps.clear()
        overlaySteps.addAll(script.steps.sortedBy { it.orderIndex })
        showFloatingBar()
        refreshMarkers()
        updateBarUi()
        if (autoPlay && overlaySteps.isNotEmpty()) {
            startPlayback()
        }
    }

    fun loadCombinationAndShowOverlay(
        combination: Combination,
        allScripts: Map<Long, MacroScript>,
        autoPlay: Boolean,
    ) {
        activeCombination = combination
        comboScriptsMap = allScripts
        overlaySteps.clear()
        showFloatingBar()
        clearMarkers()
        updateBarUi()
        if (autoPlay) {
            startPlayback()
        }
    }

    fun showOverlayEmptyForRecording() {
        activeCombination = null
        activeScript = MacroScript(
            name = "Bản ghi mới",
            description = "Ghi trực tiếp trên màn hình không giới hạn thời gian",
            mode = ScriptMode.RECORD,
            category = "Ghi lại",
            loopCount = 1,
            speedMultiplier = 1.0f,
            jitterMs = 30L,
            jitterPx = 5,
            stopCondition = StopCondition.LOOPS,
        )
        overlaySteps.clear()
        showFloatingBar()
        clearMarkers()
        updateBarUi()
    }

    fun hideOverlay() {
        stopPlayback()
        stopRecording()
        clearMarkers()
        removeCaptureOverlay()
        controlBarView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        controlBarView = null
        controlBarParams = null
        OverlayStateHolder.update { it.copy(isOverlayVisible = false) }
    }

    private fun overlayWindowType(): Int {
        // Ưu tiên TYPE_ACCESSIBILITY_OVERLAY để chạy mượt ngay trên game toàn màn hình.
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && Settings.canDrawOverlays(this)) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun getScreenSizePx(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            bounds.width().coerceAtLeast(1) to bounds.height().coerceAtLeast(1)
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(dm)
            dm.widthPixels.coerceAtLeast(1) to dm.heightPixels.coerceAtLeast(1)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun clampControlBarInsideScreen() {
        val bar = controlBarView ?: return
        val params = controlBarParams ?: return
        val (sw, sh) = getScreenSizePx()
        val bw = bar.width.takeIf { it > 0 } ?: dp(if (lastIsLandscape) 340 else 56)
        val bh = bar.height.takeIf { it > 0 } ?: dp(if (lastIsLandscape) 56 else 360)
        params.x = params.x.coerceIn(0, (sw - bw).coerceAtLeast(0))
        params.y = params.y.coerceIn(0, (sh - bh).coerceAtLeast(0))
        runCatching { windowManager.updateViewLayout(bar, params) }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showFloatingBar() {
        if (controlBarView != null) {
            OverlayStateHolder.update { it.copy(isOverlayVisible = true) }
            return
        }
        val (screenW, screenH) = getScreenSizePx()
        val isLand = screenW > screenH
        lastIsLandscape = isLand

        val container = LinearLayout(this).apply {
            orientation = if (isLand) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            if (isLand) {
                setPadding(dp(8), dp(4), dp(8), dp(4))
            } else {
                setPadding(dp(6), dp(8), dp(6), dp(8))
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24).toFloat()
                setColor(Color.parseColor("#E6121824"))
                setStroke(dp(1), Color.parseColor("#99E5B24C"))
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (isLand) {
                x = (screenW * 0.22f).toInt().coerceAtLeast(dp(16))
                y = dp(10)
            } else {
                x = dp(12)
                y = (screenH * 0.22f).toInt().coerceAtLeast(dp(80))
            }
        }

        // Drag Handle
        val dragHandle = TextView(this).apply {
            text = "≡"
            textSize = 18f
            setTextColor(Color.parseColor("#E5B24C"))
            gravity = Gravity.CENTER
            minWidth = dp(if (isLand) 30 else 42)
            minHeight = dp(if (isLand) 40 else 26)
        }
        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        dragHandle.setOnTouchListener { _, event ->
            val (curW, curH) = getScreenSizePx()
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = params.x
                    initY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val maxX = (curW - container.width).coerceAtLeast(0)
                    val maxY = (curH - container.height).coerceAtLeast(0)
                    params.x = (initX + (event.rawX - touchX)).toInt().coerceIn(0, maxX)
                    params.y = (initY + (event.rawY - touchY)).toInt().coerceIn(0, maxY)
                    runCatching { windowManager.updateViewLayout(container, params) }
                    true
                }
                else -> false
            }
        }
        container.addView(dragHandle)

        // Status / Unlimited Record Timer Badge
        val badge = TextView(this).apply {
            text = "0 pts"
            textSize = 10f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#9BA7BC"))
            gravity = Gravity.CENTER
            setPadding(dp(2), dp(2), dp(2), dp(4))
        }
        statusBadgeText = badge
        container.addView(badge)

        // Play / Pause
        val playBtn = createBarButton("▶", "#34C77B") {
            if (playbackJob?.isActive == true) {
                togglePause()
            } else {
                if (isRecording) stopRecording()
                startPlayback()
            }
        }
        btnPlayPause = playBtn
        container.addView(playBtn)

        // Stop
        container.addView(createBarButton("■", "#E05252") {
            stopPlayback()
            if (isRecording) stopRecording()
            updateBarUi()
        })

        // Record (Unlimited duration!)
        val recBtn = createBarButton("●", "#FF6B6B") {
            if (playbackJob?.isActive == true) stopPlayback()
            if (isRecording) {
                stopRecording()
            } else {
                startRecording()
            }
        }
        btnRecord = recBtn
        container.addView(recBtn)

        // Add Manual Target
        container.addView(createBarButton("+", "#E5B24C") {
            if (activeCombination != null) return@createBarButton
            if (isRecording) stopRecording()
            val idx = overlaySteps.size
            val offset = ((idx % 5) - 2) * 0.05f
            overlaySteps.add(
                MacroStep(
                    orderIndex = idx,
                    actionType = StepActionType.TAP,
                    startX = (0.5f + offset).coerceIn(0.15f, 0.85f),
                    startY = (0.5f + offset).coerceIn(0.15f, 0.85f),
                    endX = (0.5f + offset).coerceIn(0.15f, 0.85f),
                    endY = (0.5f + offset).coerceIn(0.15f, 0.85f),
                    delayBeforeMs = 450L,
                    durationMs = 80L,
                    repeatCount = 1,
                    label = "Điểm #${idx + 1}",
                )
            )
            refreshMarkers()
            updateBarUi()
        })

        // Add Swipe
        container.addView(createBarButton("⇢", "#5B9BFF") {
            if (activeCombination != null) return@createBarButton
            if (isRecording) stopRecording()
            val idx = overlaySteps.size
            overlaySteps.add(
                MacroStep(
                    orderIndex = idx,
                    actionType = StepActionType.SWIPE,
                    startX = 0.30f,
                    startY = 0.55f,
                    endX = 0.72f,
                    endY = 0.42f,
                    delayBeforeMs = 500L,
                    durationMs = 340L,
                    repeatCount = 1,
                    label = "Vuốt #${idx + 1}",
                )
            )
            refreshMarkers()
            updateBarUi()
        })

        // Save Script to Room
        container.addView(createBarButton("💾", "#F5D27D") {
            saveOverlayScript()
        })

        // Close Overlay
        container.addView(createBarButton("✕", "#9BA7BC") {
            hideOverlay()
        })

        runCatching {
            windowManager.addView(container, params)
            controlBarView = container
            controlBarParams = params
            OverlayStateHolder.update { it.copy(isOverlayVisible = true) }
        }
    }

    private fun createBarButton(symbol: String, colorHex: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = symbol
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(colorHex))
            width = dp(42)
            height = dp(42)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.TRANSPARENT)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun updateBarUi() {
        mainHandler.post {
            val status = OverlayStateHolder.status.value
            val isRunning = playbackJob?.isActive == true
            btnPlayPause?.text = if (isRunning && !paused) "❚❚" else "▶"
            btnRecord?.setTextColor(
                if (isRecording) Color.parseColor("#FF2E2E") else Color.parseColor("#FF8A8A")
            )
            val regionPrefix = status.detectedEditionTag?.let { "$it·" } ?: ""
            statusBadgeText?.text = when {
                isRecording -> "$regionPrefix${formatClock(status.recordingElapsedMs)}"
                isRunning -> "${regionPrefix}B${status.currentStepIndex + 1}/${status.totalSteps}"
                activeCombination != null -> "${regionPrefix}CHUỖI"
                else -> "$regionPrefix${overlaySteps.size}đ"
            }
            statusBadgeText?.setTextColor(
                when {
                    isRecording -> Color.parseColor("#FF6B6B")
                    isRunning -> Color.parseColor("#34C77B")
                    else -> Color.parseColor("#9BA7BC")
                }
            )
        }
    }

    // ---- Unlimited Duration Real-Screen Touch Recorder ----

    @SuppressLint("ClickableViewAccessibility")
    private fun startRecording() {
        if (isRecording) return
        activeCombination = null
        isRecording = true
        recordStartMs = System.currentTimeMillis()
        lastTouchUpMs = 0L
        clearMarkers()

        val (screenW, screenH) = getScreenSizePx()
        val overlay = View(this).apply {
            setBackgroundColor(Color.parseColor("#08FF4444"))
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        )

        var downRawX = 0f
        var downRawY = 0f
        var downTime = 0L

        overlay.setOnTouchListener { view, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    downTime = System.currentTimeMillis()
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val upRawX = event.rawX
                    val upRawY = event.rawY
                    val upTime = System.currentTimeMillis()
                    val holdMs = (upTime - downTime).coerceAtLeast(60L)
                    // Không giới hạn thời gian chờ giữa các lần chạm!
                    val delaySinceLast = if (lastTouchUpMs == 0L) 350L else (downTime - lastTouchUpMs).coerceAtLeast(50L)
                    lastTouchUpMs = upTime

                    val dist = hypot(upRawX - downRawX, upRawY - downRawY)
                    val nx1 = (downRawX / screenW).coerceIn(0.01f, 0.99f)
                    val ny1 = (downRawY / screenH).coerceIn(0.01f, 0.99f)
                    val nx2 = (upRawX / screenW).coerceIn(0.01f, 0.99f)
                    val ny2 = (upRawY / screenH).coerceIn(0.01f, 0.99f)

                    val step = when {
                        dist > 36f -> MacroStep(
                            orderIndex = overlaySteps.size,
                            actionType = StepActionType.SWIPE,
                            startX = nx1,
                            startY = ny1,
                            endX = nx2,
                            endY = ny2,
                            delayBeforeMs = delaySinceLast,
                            durationMs = holdMs.coerceIn(120L, 5000L),
                            label = "Vuốt #${overlaySteps.size + 1}",
                        )
                        holdMs >= 380L -> MacroStep(
                            orderIndex = overlaySteps.size,
                            actionType = StepActionType.LONG_PRESS,
                            startX = nx1,
                            startY = ny1,
                            endX = nx1,
                            endY = ny1,
                            delayBeforeMs = delaySinceLast,
                            durationMs = holdMs.coerceIn(380L, 10_000L),
                            label = "Giữ #${overlaySteps.size + 1}",
                        )
                        else -> MacroStep(
                            orderIndex = overlaySteps.size,
                            actionType = StepActionType.TAP,
                            startX = nx1,
                            startY = ny1,
                            endX = nx1,
                            endY = ny1,
                            delayBeforeMs = delaySinceLast,
                            durationMs = 80L,
                            label = "Chạm #${overlaySteps.size + 1}",
                        )
                    }
                    overlaySteps.add(step)
                    OverlayStateHolder.update { it.copy(recordedStepCount = overlaySteps.size) }

                    // Cho phép thao tác xuyên qua xuống game Rise of Kingdoms ngay lập tức
                    val passParams = (view.layoutParams as WindowManager.LayoutParams).apply {
                        flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    }
                    runCatching { windowManager.updateViewLayout(view, passParams) }
                    serviceScope.launch {
                        dispatchStepGesture(step, screenW, screenH, jitterPx = 0)
                        delay(40L)
                        if (isRecording && captureOverlayView === view) {
                            val restoreParams = (view.layoutParams as WindowManager.LayoutParams).apply {
                                flags = flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                            }
                            runCatching { windowManager.updateViewLayout(view, restoreParams) }
                        }
                    }
                    true
                }
                else -> true
            }
        }

        // Đặt lớp bắt chạm bên dưới thanh điều khiển nổi bằng cách add trước rồi re-add control bar lên trên
        runCatching {
            windowManager.addView(overlay, params)
            captureOverlayView = overlay
            controlBarView?.let { bar ->
                controlBarParams?.let { barParams ->
                    windowManager.removeView(bar)
                    windowManager.addView(bar, barParams)
                }
            }
        }

        OverlayStateHolder.update {
            it.copy(
                isRecording = true,
                recordingElapsedMs = 0L,
                recordedStepCount = overlaySteps.size,
                statusText = "Đang ghi không giới hạn...",
            )
        }
        // Bộ đếm thời gian ghi chạy vô hạn (không có timeout tự dừng)
        recordingTimerJob?.cancel()
        recordingTimerJob = serviceScope.launch {
            while (isActive && isRecording) {
                val elapsed = System.currentTimeMillis() - recordStartMs
                OverlayStateHolder.update { it.copy(recordingElapsedMs = elapsed) }
                updateBarUi()
                delay(500L)
            }
        }
        Toast.makeText(this, "Đang ghi (không giới hạn thời gian). Bấm ● để dừng.", Toast.LENGTH_SHORT).show()
    }

    private fun stopRecording() {
        if (!isRecording) return
        isRecording = false
        recordingTimerJob?.cancel()
        recordingTimerJob = null
        removeCaptureOverlay()
        refreshMarkers()
        OverlayStateHolder.update {
            it.copy(
                isRecording = false,
                recordedStepCount = overlaySteps.size,
                statusText = "Đã ghi ${overlaySteps.size} bước",
            )
        }
        updateBarUi()
    }

    private fun removeCaptureOverlay() {
        captureOverlayView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        captureOverlayView = null
    }

    // ---- Draggable Target Markers Over Game ----

    @SuppressLint("ClickableViewAccessibility")
    private fun refreshMarkers() {
        clearMarkers()
        if (isRecording || activeCombination != null) return
        val (screenW, screenH) = getScreenSizePx()
        val bubbleSize = dp(34)
        overlaySteps.forEachIndexed { idx, step ->
            if (!step.actionType.isPointerAction) return@forEachIndexed
            val bubble = TextView(this).apply {
                text = "${idx + 1}"
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#0E1117"))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(
                        when (step.actionType) {
                            StepActionType.SWIPE -> Color.parseColor("#D95B9BFF")
                            StepActionType.LONG_PRESS -> Color.parseColor("#D9F59E0B")
                            else -> Color.parseColor("#D9E5B24C")
                        }
                    )
                    setStroke(dp(2), Color.WHITE)
                }
            }
            val lp = WindowManager.LayoutParams(
                bubbleSize,
                bubbleSize,
                overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = (step.startX * screenW - bubbleSize / 2f).toInt().coerceAtLeast(0)
                y = (step.startY * screenH - bubbleSize / 2f).toInt().coerceAtLeast(0)
            }
            var initX = 0
            var initY = 0
            var downX = 0f
            var downY = 0f
            bubble.setOnTouchListener { v, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initX = lp.x
                        initY = lp.y
                        downX = event.rawX
                        downY = event.rawY
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        lp.x = (initX + (event.rawX - downX)).toInt().coerceIn(0, (screenW - bubbleSize).coerceAtLeast(0))
                        lp.y = (initY + (event.rawY - downY)).toInt().coerceIn(0, (screenH - bubbleSize).coerceAtLeast(0))
                        runCatching { windowManager.updateViewLayout(v, lp) }
                        val nx = ((lp.x + bubbleSize / 2f) / screenW).coerceIn(0.02f, 0.98f)
                        val ny = ((lp.y + bubbleSize / 2f) / screenH).coerceIn(0.02f, 0.98f)
                        val current = overlaySteps.getOrNull(idx)
                        if (current != null) {
                            val dx = nx - current.startX
                            val dy = ny - current.startY
                            overlaySteps[idx] = current.copy(
                                startX = nx,
                                startY = ny,
                                endX = (current.endX + dx).coerceIn(0.02f, 0.98f),
                                endY = (current.endY + dy).coerceIn(0.02f, 0.98f),
                            )
                        }
                        true
                    }
                    else -> false
                }
            }
            runCatching {
                windowManager.addView(bubble, lp)
                markerViews.add(bubble)
            }
        }
    }

    private fun clearMarkers() {
        markerViews.forEach { v -> runCatching { windowManager.removeView(v) } }
        markerViews.clear()
    }

    // ---- Real Gesture Playback Engine ----

    private fun startPlayback() {
        val combo = activeCombination
        if (combo != null) {
            playCombinationOnScreen(combo)
            return
        }
        if (overlaySteps.isEmpty()) {
            Toast.makeText(this, "Chưa có điểm thao tác nào", Toast.LENGTH_SHORT).show()
            return
        }
        clearMarkers()
        paused = false
        val snapshotScript = activeScript.copy(steps = overlaySteps.toList())
        val startTime = System.currentTimeMillis()
        playbackJob?.cancel()
        playbackJob = serviceScope.launch {
            var completedLoops = 0
            var totalStepsExecuted = 0
            val deadlineMs = if (snapshotScript.stopCondition == StopCondition.DURATION) {
                startTime + snapshotScript.stopDurationMinutes * 60_000L
            } else Long.MAX_VALUE
            val maxLoops = when (snapshotScript.stopCondition) {
                StopCondition.INFINITE, StopCondition.DURATION -> Int.MAX_VALUE
                StopCondition.LOOPS -> snapshotScript.loopCount.coerceAtLeast(1)
            }
            var finalStatus = "Hoàn thành"
            try {
                while (isActive && completedLoops < maxLoops && System.currentTimeMillis() < deadlineMs) {
                    val loop = completedLoops + 1
                    val steps = snapshotScript.steps.sortedBy { it.orderIndex }
                    val speed = snapshotScript.speedMultiplier.coerceIn(0.25f, 4.0f)
                    steps.forEachIndexed { idx, step ->
                        repeat(step.repeatCount.coerceAtLeast(1)) {
                            if (!isActive || System.currentTimeMillis() >= deadlineMs) return@forEachIndexed
                            waitIfPaused()
                            val jitter = if (snapshotScript.jitterMs > 0) {
                                Random.nextLong(-snapshotScript.jitterMs, snapshotScript.jitterMs + 1L)
                            } else 0L
                            val delayMs = ((step.delayBeforeMs + jitter) / speed).toLong().coerceAtLeast(50L)
                            responsiveDelay(delayMs)
                            if (!isActive || System.currentTimeMillis() >= deadlineMs) return@forEachIndexed
                            waitIfPaused()

                            val (sw, sh) = getScreenSizePx()
                            dispatchStepGesture(step, sw, sh, snapshotScript.jitterPx)
                            totalStepsExecuted += 1
                            OverlayStateHolder.update {
                                it.copy(
                                    playbackPhase = PlaybackPhase.RUNNING,
                                    activeTitle = snapshotScript.name,
                                    currentLoop = loop,
                                    totalLoops = if (snapshotScript.stopCondition == StopCondition.LOOPS) maxLoops else 0,
                                    currentStepIndex = idx,
                                    totalSteps = steps.size,
                                    statusText = "Đang chạm bước ${idx + 1}/${steps.size} (vòng $loop)",
                                )
                            }
                            updateBarUi()
                            responsiveDelay((step.durationMs / speed).toLong().coerceAtLeast(40L))
                        }
                    }
                    completedLoops += 1
                }
            } catch (_: CancellationException) {
                finalStatus = "Đã dừng"
            } finally {
                val repo = (application as RokMacroApp).repository
                repo.addRunLog(
                    title = snapshotScript.name,
                    sourceType = "Chạm thật",
                    loopsCompleted = completedLoops,
                    stepsExecuted = totalStepsExecuted,
                    durationMs = System.currentTimeMillis() - startTime,
                    status = finalStatus,
                )
                OverlayStateHolder.update {
                    it.copy(
                        playbackPhase = PlaybackPhase.IDLE,
                        statusText = "$finalStatus · $totalStepsExecuted bước",
                    )
                }
                refreshMarkers()
                updateBarUi()
            }
        }
        updateBarUi()
    }

    private fun playCombinationOnScreen(combination: Combination) {
        val valid = combination.entries.sortedBy { it.orderIndex }.mapNotNull { entry ->
            val s = comboScriptsMap[entry.scriptId]
            if (s != null && s.steps.isNotEmpty()) entry to s else null
        }
        if (valid.isEmpty()) {
            Toast.makeText(this, "Chuỗi kết hợp chưa có kịch bản hợp lệ", Toast.LENGTH_SHORT).show()
            return
        }
        paused = false
        val startTime = System.currentTimeMillis()
        playbackJob?.cancel()
        playbackJob = serviceScope.launch {
            var completedLoops = 0
            var totalStepsExecuted = 0
            val deadlineMs = if (combination.stopCondition == StopCondition.DURATION) {
                startTime + combination.stopDurationMinutes * 60_000L
            } else Long.MAX_VALUE
            val maxLoops = when (combination.stopCondition) {
                StopCondition.INFINITE, StopCondition.DURATION -> Int.MAX_VALUE
                StopCondition.LOOPS -> combination.loopCount.coerceAtLeast(1)
            }
            var finalStatus = "Hoàn thành"
            try {
                while (isActive && completedLoops < maxLoops && System.currentTimeMillis() < deadlineMs) {
                    val loop = completedLoops + 1
                    valid.forEach { (entry, script) ->
                        val speed = (combination.globalSpeed * entry.speedMultiplier).coerceIn(0.25f, 4.0f)
                        val steps = script.steps.sortedBy { it.orderIndex }
                        repeat(entry.repeatCount.coerceAtLeast(1)) {
                            steps.forEachIndexed { idx, step ->
                                repeat(step.repeatCount.coerceAtLeast(1)) {
                                    if (!isActive || System.currentTimeMillis() >= deadlineMs) return@forEach
                                    waitIfPaused()
                                    val jitter = if (combination.jitterMs > 0) {
                                        Random.nextLong(-combination.jitterMs, combination.jitterMs + 1L)
                                    } else 0L
                                    responsiveDelay(((step.delayBeforeMs + jitter) / speed).toLong().coerceAtLeast(50L))
                                    val (sw, sh) = getScreenSizePx()
                                    dispatchStepGesture(step, sw, sh, combination.jitterPx)
                                    totalStepsExecuted += 1
                                    OverlayStateHolder.update {
                                        it.copy(
                                            playbackPhase = PlaybackPhase.RUNNING,
                                            activeTitle = combination.name,
                                            currentLoop = loop,
                                            totalLoops = if (combination.stopCondition == StopCondition.LOOPS) maxLoops else 0,
                                            currentStepIndex = idx,
                                            totalSteps = steps.size,
                                            statusText = "${script.name} · ${idx + 1}/${steps.size}",
                                        )
                                    }
                                    updateBarUi()
                                    responsiveDelay((step.durationMs / speed).toLong().coerceAtLeast(40L))
                                }
                            }
                        }
                        if (entry.delayAfterMs > 0) {
                            responsiveDelay((entry.delayAfterMs / combination.globalSpeed.coerceIn(0.25f, 4.0f)).toLong())
                        }
                    }
                    completedLoops += 1
                }
            } catch (_: CancellationException) {
                finalStatus = "Đã dừng"
            } finally {
                val repo = (application as RokMacroApp).repository
                repo.addRunLog(
                    title = combination.name,
                    sourceType = "Kết hợp thật",
                    loopsCompleted = completedLoops,
                    stepsExecuted = totalStepsExecuted,
                    durationMs = System.currentTimeMillis() - startTime,
                    status = finalStatus,
                )
                OverlayStateHolder.update {
                    it.copy(
                        playbackPhase = PlaybackPhase.IDLE,
                        statusText = "$finalStatus · $totalStepsExecuted bước",
                    )
                }
                updateBarUi()
            }
        }
        updateBarUi()
    }

    private fun togglePause() {
        paused = !paused
        OverlayStateHolder.update {
            it.copy(
                playbackPhase = if (paused) PlaybackPhase.PAUSED else PlaybackPhase.RUNNING,
                statusText = if (paused) "Tạm dừng" else "Đang tiếp tục",
            )
        }
        updateBarUi()
    }

    private fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        paused = false
        OverlayStateHolder.update { it.copy(playbackPhase = PlaybackPhase.IDLE) }
    }

    private suspend fun waitIfPaused() {
        while (paused) delay(80L)
    }

    private suspend fun responsiveDelay(targetMs: Long) {
        var remaining = targetMs.coerceAtLeast(20L)
        while (remaining > 0L) {
            waitIfPaused()
            val chunk = remaining.coerceAtMost(100L)
            delay(chunk)
            remaining -= chunk
        }
    }

    private suspend fun dispatchStepGesture(step: MacroStep, screenW: Int, screenH: Int, jitterPx: Int) {
        when (step.actionType) {
            StepActionType.BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
            StepActionType.HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
            StepActionType.RECENTS -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            StepActionType.SCREENSHOT -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
                }
            }
            StepActionType.WAIT -> Unit
            StepActionType.TAP, StepActionType.LONG_PRESS, StepActionType.SWIPE -> {
                val jx = if (jitterPx > 0) Random.nextInt(-jitterPx, jitterPx + 1) else 0
                val jy = if (jitterPx > 0) Random.nextInt(-jitterPx, jitterPx + 1) else 0
                val x1 = (step.startX * screenW + jx).coerceIn(2f, screenW - 2f)
                val y1 = (step.startY * screenH + jy).coerceIn(2f, screenH - 2f)
                val path = Path().apply {
                    moveTo(x1, y1)
                    if (step.actionType == StepActionType.SWIPE) {
                        val x2 = (step.endX * screenW + jx).coerceIn(2f, screenW - 2f)
                        val y2 = (step.endY * screenH + jy).coerceIn(2f, screenH - 2f)
                        lineTo(x2, y2)
                    } else {
                        lineTo(x1 + 0.5f, y1 + 0.5f)
                    }
                }
                val dur = when (step.actionType) {
                    StepActionType.TAP -> step.durationMs.coerceIn(30L, 250L)
                    StepActionType.LONG_PRESS -> step.durationMs.coerceIn(350L, 15_000L)
                    StepActionType.SWIPE -> step.durationMs.coerceIn(80L, 10_000L)
                    else -> 80L
                }
                val gesture = GestureDescription.Builder()
                    .addStroke(GestureDescription.StrokeDescription(path, 0L, dur))
                    .build()
                suspendCancellableCoroutine<Unit> { cont ->
                    val accepted = dispatchGesture(
                        gesture,
                        object : GestureResultCallback() {
                            override fun onCompleted(gestureDescription: GestureDescription?) {
                                if (cont.isActive) cont.resume(Unit)
                            }
                            override fun onCancelled(gestureDescription: GestureDescription?) {
                                if (cont.isActive) cont.resume(Unit)
                            }
                        },
                        mainHandler,
                    )
                    if (!accepted && cont.isActive) {
                        cont.resume(Unit)
                    }
                }
            }
        }
    }

    private fun saveOverlayScript() {
        if (overlaySteps.isEmpty()) {
            Toast.makeText(this, "Chưa có điểm nào để lưu", Toast.LENGTH_SHORT).show()
            return
        }
        val toSave = activeScript.copy(
            steps = overlaySteps.mapIndexed { idx, s -> s.copy(orderIndex = idx) },
            updatedAt = System.currentTimeMillis(),
        )
        serviceScope.launch {
            val repo = (application as RokMacroApp).repository
            val newId = repo.saveScript(toSave)
            activeScript = toSave.copy(id = newId)
            Toast.makeText(this@RokAccessibilityService, "Đã lưu \"${activeScript.name}\" (${overlaySteps.size} bước)", Toast.LENGTH_SHORT).show()
        }
    }
}
