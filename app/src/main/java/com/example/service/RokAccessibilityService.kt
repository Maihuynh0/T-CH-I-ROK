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
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Dịch vụ Trợ năng thực hiện chạm/nhấn giữ/vuốt thật trên toàn màn hình:
 * - Ghi trực tiếp trong game (thời gian KHÔNG giới hạn, chuyển tiếp chạm thật xuống game)
 * - Nút thu gọn thanh điều khiển thành nút tròn nhỏ kéo thả tự do
 * - Nút Lưu trữ (📂) mở ngay danh sách bản lưu kịch bản/chuỗi trên màn hình game
 * - Nút Thời gian (⏱) mở bảng nhập số chính xác (vòng lặp, tốc độ, ms, phút) ngay trên game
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

    private var storagePanelView: View? = null
    private var timingPanelView: View? = null
    private var captureOverlayView: View? = null
    private val markerViews = mutableListOf<View>()

    private var isCollapsed = false
    private var lastIsLandscape = false
    private var storageShowCombos = false
    private var defaultManualDurationMs = 80L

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
            closeFloatingPanels()
            if (orientationChanged) {
                removeControlBar()
                showFloatingBar()
            } else {
                clampControlBarInsideScreen()
            }
            refreshMarkers()
            updateBarUi()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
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
        isCollapsed = false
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
        isCollapsed = false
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
            name = "Bản ghi trong game",
            description = "Ghi trực tiếp trong game không giới hạn thời gian",
            mode = ScriptMode.RECORD,
            category = "Ghi lại",
            loopCount = 1,
            speedMultiplier = 1.0f,
            jitterMs = 30L,
            jitterPx = 5,
            stopCondition = StopCondition.LOOPS,
        )
        overlaySteps.clear()
        isCollapsed = false
        showFloatingBar()
        clearMarkers()
        updateBarUi()
    }

    fun hideOverlay() {
        stopPlayback()
        stopRecording()
        closeFloatingPanels()
        clearMarkers()
        removeCaptureOverlay()
        removeControlBar()
        OverlayStateHolder.update { it.copy(isOverlayVisible = false) }
    }

    private fun removeControlBar() {
        controlBarView?.let { runCatching { windowManager.removeView(it) } }
        controlBarView = null
        controlBarParams = null
    }

    private fun overlayWindowType(): Int {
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
        val bw = bar.width.takeIf { it > 0 } ?: dp(56)
        val bh = bar.height.takeIf { it > 0 } ?: dp(56)
        params.x = params.x.coerceIn(0, (sw - bw).coerceAtLeast(0))
        params.y = params.y.coerceIn(0, (sh - bh).coerceAtLeast(0))
        runCatching { windowManager.updateViewLayout(bar, params) }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showFloatingBar() {
        removeControlBar()
        val (screenW, screenH) = getScreenSizePx()
        val isLand = screenW > screenH
        lastIsLandscape = isLand

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (isCollapsed) {
                x = dp(10)
                y = (screenH * 0.35f).toInt().coerceAtLeast(dp(40))
            } else if (isLand) {
                x = (screenW * 0.14f).toInt().coerceAtLeast(dp(12))
                y = dp(8)
            } else {
                x = dp(10)
                y = (screenH * 0.18f).toInt().coerceAtLeast(dp(64))
            }
        }

        if (isCollapsed) {
            val bubble = buildCollapsedBubble(params)
            runCatching {
                windowManager.addView(bubble, params)
                controlBarView = bubble
                controlBarParams = params
                OverlayStateHolder.update { it.copy(isOverlayVisible = true) }
            }
            return
        }

        val items = LinearLayout(this).apply {
            orientation = if (isLand) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            if (isLand) {
                setPadding(dp(6), dp(3), dp(6), dp(3))
            } else {
                setPadding(dp(4), dp(6), dp(4), dp(6))
            }
        }

        val rootBar: View = if (isLand) {
            HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(24).toFloat()
                    setColor(Color.parseColor("#E6121824"))
                    setStroke(dp(1), Color.parseColor("#AAE5B24C"))
                }
                addView(items)
            }
        } else {
            ScrollView(this).apply {
                isVerticalScrollBarEnabled = false
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(24).toFloat()
                    setColor(Color.parseColor("#E6121824"))
                    setStroke(dp(1), Color.parseColor("#AAE5B24C"))
                }
                addView(items)
            }
        }

        // Drag Handle
        val dragHandle = TextView(this).apply {
            text = "≡"
            textSize = 18f
            setTextColor(Color.parseColor("#E5B24C"))
            gravity = Gravity.CENTER
            minWidth = dp(if (isLand) 28 else 40)
            minHeight = dp(if (isLand) 38 else 26)
        }
        attachDragListener(dragHandle, rootBar, params, onTap = null)
        items.addView(dragHandle)

        // Status / Unlimited Record Timer Badge
        val badge = TextView(this).apply {
            text = "0đ"
            textSize = 10f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#9BA7BC"))
            gravity = Gravity.CENTER
            setPadding(dp(3), dp(2), dp(3), dp(2))
        }
        statusBadgeText = badge
        items.addView(badge)

        // Play / Pause
        val playBtn = createBarButton("▶", "#34C77B") {
            closeFloatingPanels()
            if (playbackJob?.isActive == true) {
                togglePause()
            } else {
                if (isRecording) stopRecording()
                startPlayback()
            }
        }
        btnPlayPause = playBtn
        items.addView(playBtn)

        // Stop
        items.addView(createBarButton("■", "#E05252") {
            stopPlayback()
            if (isRecording) stopRecording()
            updateBarUi()
        })

        // Record directly in game (unlimited duration!)
        val recBtn = createBarButton("●", "#FF6B6B") {
            closeFloatingPanels()
            if (playbackJob?.isActive == true) stopPlayback()
            if (isRecording) stopRecording() else startRecording()
        }
        btnRecord = recBtn
        items.addView(recBtn)

        // Add Manual Target
        items.addView(createBarButton("+", "#E5B24C") {
            closeFloatingPanels()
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
                    durationMs = defaultManualDurationMs,
                    repeatCount = 1,
                    label = "Điểm #${idx + 1}",
                )
            )
            refreshMarkers()
            updateBarUi()
        })

        // Add Swipe
        items.addView(createBarButton("⇢", "#5B9BFF") {
            closeFloatingPanels()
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

        // Storage Drawer Button (mở các bản lưu ngay trên game!)
        items.addView(createBarButton("📂", "#F5D27D") {
            if (storagePanelView != null) closeFloatingPanels() else openStoragePanel()
        })

        // Numeric Timing Settings Button (nhập số thời gian trực tiếp!)
        items.addView(createBarButton("⏱", "#B084F5") {
            if (timingPanelView != null) closeFloatingPanels() else openTimingPanel()
        })

        // Save Script quickly
        items.addView(createBarButton("💾", "#F5D27D") {
            saveOverlayScript()
        })

        // Collapse button (thu gọn thanh điều khiển thành nút tròn nhỏ!)
        items.addView(createBarButton(if (isLand) "▾" else "◂", "#CFD8E6") {
            closeFloatingPanels()
            isCollapsed = true
            showFloatingBar()
            updateBarUi()
        })

        // Close Overlay
        items.addView(createBarButton("✕", "#9BA7BC") {
            hideOverlay()
        })

        runCatching {
            windowManager.addView(rootBar, params)
            controlBarView = rootBar
            controlBarParams = params
            OverlayStateHolder.update { it.copy(isOverlayVisible = true) }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildCollapsedBubble(params: WindowManager.LayoutParams): View {
        val size = dp(44)
        val bubble = TextView(this).apply {
            text = when {
                isRecording -> "●"
                playbackJob?.isActive == true -> "▶"
                else -> "RoK"
            }
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(
                when {
                    isRecording -> Color.parseColor("#FF5252")
                    playbackJob?.isActive == true -> Color.parseColor("#34C77B")
                    else -> Color.parseColor("#E5B24C")
                }
            )
            width = size
            height = size
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#E6121824"))
                setStroke(dp(2), Color.parseColor(if (isRecording) "#FF5252" else "#E5B24C"))
            }
        }
        statusBadgeText = null
        btnPlayPause = null
        btnRecord = null
        attachDragListener(bubble, bubble, params) {
            isCollapsed = false
            showFloatingBar()
            updateBarUi()
        }
        return bubble
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragListener(
        handle: View,
        moveTarget: View,
        params: WindowManager.LayoutParams,
        onTap: (() -> Unit)?,
    ) {
        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        handle.setOnTouchListener { _, event ->
            val (curW, curH) = getScreenSizePx()
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = params.x
                    initY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - touchX
                    val dy = event.rawY - touchY
                    if (hypot(dx, dy) > 10f) moved = true
                    val maxX = (curW - moveTarget.width).coerceAtLeast(0)
                    val maxY = (curH - moveTarget.height).coerceAtLeast(0)
                    params.x = (initX + dx).toInt().coerceIn(0, maxX)
                    params.y = (initY + dy).toInt().coerceIn(0, maxY)
                    runCatching { windowManager.updateViewLayout(moveTarget, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) onTap?.invoke()
                    true
                }
                else -> false
            }
        }
    }

    private fun createBarButton(symbol: String, colorHex: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = symbol
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(colorHex))
            width = dp(38)
            height = dp(38)
            setOnClickListener { onClick() }
        }
    }

    private fun updateBarUi() {
        mainHandler.post {
            val status = OverlayStateHolder.status.value
            val isRunning = playbackJob?.isActive == true
            if (isCollapsed && controlBarView is TextView) {
                val bubble = controlBarView as TextView
                bubble.text = when {
                    isRecording -> "●"
                    isRunning -> "▶"
                    else -> "RoK"
                }
                bubble.setTextColor(
                    when {
                        isRecording -> Color.parseColor("#FF5252")
                        isRunning -> Color.parseColor("#34C77B")
                        else -> Color.parseColor("#E5B24C")
                    }
                )
                return@post
            }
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

    // ---- Floating Saved Storage Panel (no need to enter the app!) ----

    private fun closeFloatingPanels() {
        storagePanelView?.let { runCatching { windowManager.removeView(it) } }
        storagePanelView = null
        timingPanelView?.let { runCatching { windowManager.removeView(it) } }
        timingPanelView = null
    }

    private fun openStoragePanel() {
        closeFloatingPanels()
        serviceScope.launch {
            val repo = (application as RokMacroApp).repository
            val scripts = repo.scriptsFlow.first()
            val combos = repo.combinationsFlow.first()
            val (sw, sh) = getScreenSizePx()
            val panelW = (sw * if (sw > sh) 0.56f else 0.86f).toInt().coerceIn(dp(260), dp(460))
            val panelH = (sh * if (sw > sh) 0.78f else 0.56f).toInt().coerceIn(dp(240), dp(480))

            val view = FloatingPanelsHelper.buildStoragePanel(
                context = this@RokAccessibilityService,
                maxWidthPx = panelW,
                maxHeightPx = panelH,
                scripts = scripts,
                combinations = combos,
                initialTabCombos = storageShowCombos,
                onSwitchTab = { showCombos ->
                    storageShowCombos = showCombos
                    openStoragePanel()
                },
                onRunScript = { script ->
                    closeFloatingPanels()
                    loadScriptAndShowOverlay(script, autoPlay = true)
                },
                onLoadScript = { script ->
                    closeFloatingPanels()
                    loadScriptAndShowOverlay(script, autoPlay = false)
                    Toast.makeText(this@RokAccessibilityService, "Đã nạp \"${script.name}\"", Toast.LENGTH_SHORT).show()
                },
                onDeleteScript = { script ->
                    serviceScope.launch {
                        repo.deleteScript(script.id)
                        openStoragePanel()
                    }
                },
                onRunCombination = { combo ->
                    closeFloatingPanels()
                    loadCombinationAndShowOverlay(combo, scripts.associateBy { it.id }, autoPlay = true)
                },
                onDeleteCombination = { combo ->
                    serviceScope.launch {
                        repo.deleteCombination(combo.id)
                        openStoragePanel()
                    }
                },
                onClose = { closeFloatingPanels() },
            )
            val lp = WindowManager.LayoutParams(
                panelW,
                panelH,
                overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.CENTER
            }
            runCatching {
                windowManager.addView(view, lp)
                storagePanelView = view
            }
        }
    }

    // ---- Floating Numeric Timing Panel (direct number entry right over game!) ----

    private fun openTimingPanel() {
        closeFloatingPanels()
        val (sw, sh) = getScreenSizePx()
        val panelW = (sw * if (sw > sh) 0.56f else 0.86f).toInt().coerceIn(dp(260), dp(460))
        val panelH = (sh * if (sw > sh) 0.82f else 0.62f).toInt().coerceIn(dp(260), dp(520))
        val cfg = FloatingTimingConfig(
            name = activeScript.name,
            loopCount = activeScript.loopCount,
            speedMultiplier = activeScript.speedMultiplier,
            defaultDelayMs = 0L,
            defaultDurationMs = defaultManualDurationMs,
            jitterMs = activeScript.jitterMs,
            jitterPx = activeScript.jitterPx,
            stopDurationMinutes = activeScript.stopDurationMinutes,
            stopCondition = activeScript.stopCondition,
        )
        val view = FloatingPanelsHelper.buildTimingPanel(
            context = this,
            maxWidthPx = panelW,
            maxHeightPx = panelH,
            initial = cfg,
            onApply = { updated, shouldSave ->
                defaultManualDurationMs = updated.defaultDurationMs
                activeScript = activeScript.copy(
                    name = updated.name,
                    loopCount = updated.loopCount,
                    speedMultiplier = updated.speedMultiplier,
                    jitterMs = updated.jitterMs,
                    jitterPx = updated.jitterPx,
                    stopCondition = updated.stopCondition,
                    stopDurationMinutes = updated.stopDurationMinutes,
                )
                if (updated.defaultDelayMs > 0L) {
                    for (i in overlaySteps.indices) {
                        overlaySteps[i] = overlaySteps[i].copy(delayBeforeMs = updated.defaultDelayMs)
                    }
                }
                closeFloatingPanels()
                updateBarUi()
                if (shouldSave) {
                    saveOverlayScript()
                } else {
                    Toast.makeText(this, "Đã áp dụng thông số", Toast.LENGTH_SHORT).show()
                }
            },
            onClose = { closeFloatingPanels() },
        )
        // Không gắn FLAG_NOT_FOCUSABLE để bàn phím số hiện lên nhập trực tiếp được!
        val lp = WindowManager.LayoutParams(
            panelW,
            panelH,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        runCatching {
            windowManager.addView(view, lp)
            timingPanelView = view
        }
    }

    // ---- Unlimited Direct In-Game Touch Recorder ----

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
                    val delaySinceLast = if (lastTouchUpMs == 0L) 350L else (downTime - lastTouchUpMs).coerceAtLeast(50L)
                    lastTouchUpMs = upTime

                    val (curW, curH) = getScreenSizePx()
                    val dist = hypot(upRawX - downRawX, upRawY - downRawY)
                    val nx1 = (downRawX / curW).coerceIn(0.01f, 0.99f)
                    val ny1 = (downRawY / curH).coerceIn(0.01f, 0.99f)
                    val nx2 = (upRawX / curW).coerceIn(0.01f, 0.99f)
                    val ny2 = (upRawY / curH).coerceIn(0.01f, 0.99f)

                    val step = when {
                        dist > 36f -> MacroStep(
                            orderIndex = overlaySteps.size,
                            actionType = StepActionType.SWIPE,
                            startX = nx1,
                            startY = ny1,
                            endX = nx2,
                            endY = ny2,
                            delayBeforeMs = delaySinceLast,
                            durationMs = holdMs.coerceIn(120L, 10_000L),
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
                            durationMs = holdMs.coerceIn(380L, 20_000L),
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
                    showRecordRipple(downRawX, downRawY)

                    // Chuyển tiếp cử chỉ thật xuyên xuống Rise of Kingdoms ngay lập tức
                    val passParams = (view.layoutParams as WindowManager.LayoutParams).apply {
                        flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    }
                    runCatching { windowManager.updateViewLayout(view, passParams) }
                    serviceScope.launch {
                        dispatchStepGesture(step, curW, curH, jitterPx = 0)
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
                statusText = "Đang ghi trực tiếp trong game...",
            )
        }
        recordingTimerJob?.cancel()
        recordingTimerJob = serviceScope.launch {
            while (isActive && isRecording) {
                val elapsed = System.currentTimeMillis() - recordStartMs
                OverlayStateHolder.update { it.copy(recordingElapsedMs = elapsed) }
                updateBarUi()
                delay(500L)
            }
        }
        Toast.makeText(this, "Đang ghi trực tiếp trong game (vô hạn). Bấm ● để dừng.", Toast.LENGTH_SHORT).show()
    }

    private fun showRecordRipple(rawX: Float, rawY: Float) {
        val sz = dp(28)
        val dot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#55FF5252"))
                setStroke(dp(2), Color.parseColor("#FFFF6B6B"))
            }
        }
        val lp = WindowManager.LayoutParams(
            sz,
            sz,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (rawX - sz / 2f).toInt().coerceAtLeast(0)
            y = (rawY - sz / 2f).toInt().coerceAtLeast(0)
        }
        runCatching {
            windowManager.addView(dot, lp)
            mainHandler.postDelayed({ runCatching { windowManager.removeView(dot) } }, 280L)
        }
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
        captureOverlayView?.let { runCatching { windowManager.removeView(it) } }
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

    // ---- Real Gesture Playback ----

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
                            responsiveDelay(((step.delayBeforeMs + jitter) / speed).toLong().coerceAtLeast(50L))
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
                    StepActionType.LONG_PRESS -> step.durationMs.coerceIn(350L, 20_000L)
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
