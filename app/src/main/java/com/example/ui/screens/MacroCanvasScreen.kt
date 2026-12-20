package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CanvasAspect
import com.example.data.Combination
import com.example.data.MacroScript
import com.example.data.MacroSettings
import com.example.data.MacroStep
import com.example.data.StepActionType
import com.example.data.StopCondition
import com.example.engine.PlaybackPhase
import com.example.engine.PlaybackState
import com.example.ui.components.ScriptSettingsSheet
import com.example.ui.components.StepInspectorSheet
import com.example.ui.components.SystemActionPickerDialog
import com.example.ui.components.decodeScaledBitmap
import com.example.ui.components.formatClock
import com.example.ui.components.stepActionColor
import com.example.ui.components.stepActionIcon
import com.example.ui.theme.MonoCoordStyle
import com.example.ui.theme.RokTheme
import kotlinx.coroutines.delay
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun MacroCanvasScreen(
    script: MacroScript,
    activeCombination: Combination?,
    playbackState: PlaybackState,
    settings: MacroSettings,
    screenshotUri: Uri?,
    startInRecordMode: Boolean,
    autoPlayOnEnter: Boolean,
    onBack: () -> Unit,
    onPickScreenshot: () -> Unit,
    onResetScreenshot: () -> Unit,
    onAddStep: (MacroStep) -> Unit,
    onUpdateStep: (Int, MacroStep) -> Unit,
    onRemoveStep: (Int) -> Unit,
    onMoveStep: (Int, Int) -> Unit,
    onClearSteps: () -> Unit,
    onUpdateScript: ((MacroScript) -> MacroScript) -> Unit,
    onSaveScript: () -> Unit,
    onPlayScript: () -> Unit,
    onPlayCombination: (Combination) -> Unit,
    onTogglePause: () -> Unit,
    onStopPlayback: () -> Unit,
    onCreateTapStep: (Float, Float, String) -> MacroStep,
    onCreateSwipeStep: (Float, Float, Float, Float, String) -> MacroStep,
    onLaunchOverlay: () -> Unit,
    onNotify: (String) -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val accents = RokTheme.accents

    var isRecording by remember { mutableStateOf(startInRecordMode) }
    var lastRecordedTimeMs by remember { mutableLongStateOf(0L) }
    var recordStartMs by remember { mutableLongStateOf(0L) }
    var recordElapsedMs by remember { mutableLongStateOf(0L) }
    var toolbarExpanded by remember { mutableStateOf(true) }
    var toolbarOffset by remember { mutableFloatStateOf(0f) }

    var selectedAspect by remember(settings.preferredAspect) { mutableStateOf(settings.preferredAspect) }
    var showAspectMenu by remember { mutableStateOf(false) }

    var editingStepIndex by remember { mutableStateOf<Int?>(null) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showSystemPicker by remember { mutableStateOf(false) }
    var customBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var lastTapFeedback by remember { mutableStateOf<Pair<Offset, Long>?>(null) }

    LaunchedEffect(screenshotUri) {
        customBitmap = if (screenshotUri != null) decodeScaledBitmap(context, screenshotUri) else null
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordStartMs = System.currentTimeMillis()
            recordElapsedMs = 0L
            while (isRecording) {
                recordElapsedMs = System.currentTimeMillis() - recordStartMs
                delay(500L)
            }
        }
    }

    LaunchedEffect(autoPlayOnEnter) {
        if (autoPlayOnEnter) {
            if (activeCombination != null) {
                onPlayCombination(activeCombination)
            } else if (script.steps.isNotEmpty()) {
                onPlayScript()
            }
        }
    }

    val isRunning = playbackState.phase != PlaybackPhase.IDLE
    val displayedSteps = if (isRunning && playbackState.activeScriptSteps.isNotEmpty()) {
        playbackState.activeScriptSteps
    } else {
        script.steps
    }

    val pulseProgress = remember { Animatable(0f) }
    val activePulse = playbackState.activePulse
    LaunchedEffect(activePulse?.pulseId) {
        if (activePulse != null) {
            pulseProgress.snapTo(0f)
            pulseProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = activePulse.durationMs.toInt().coerceIn(220, 1800),
                    easing = LinearEasing,
                ),
            )
        }
    }

    val recRipple = remember { Animatable(0f) }
    LaunchedEffect(lastTapFeedback?.second) {
        if (lastTapFeedback != null) {
            recRipple.snapTo(0f)
            recRipple.animateTo(1f, animationSpec = tween(420))
        }
    }

    val goldColor = MaterialTheme.colorScheme.primary
    val swipeColor = accents.swipe
    val longPressColor = accents.longPress
    val systemColor = accents.system

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D14))
            .testTag("macro_canvas_screen"),
    ) {
        val isDeviceLandscape = maxWidth > maxHeight

        // 1. Khung game chuẩn tỷ lệ (tọa độ 0..1 map chính xác theo khung này khi xoay ngang trên RoK!)
        val stageModifier = when (val ratio = selectedAspect.ratio) {
            null -> Modifier.fillMaxSize()
            else -> {
                val containerRatio = (maxWidth.value / maxHeight.value.coerceAtLeast(1f))
                if (containerRatio > ratio) {
                    Modifier
                        .fillMaxHeight()
                        .aspectRatio(ratio)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(ratio)
                }
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar cleanly outside the scaled game frame so it never covers RoK top HUD
            Surface(
                color = Color(0xF010151F),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("canvas_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = Color.White,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (activeCombination != null) activeCombination.name else "${script.name} · ${settings.preferredEdition.regionTag}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when {
                                isRunning -> "Đang chạy · B${playbackState.currentStepIndex + 1}/${playbackState.totalStepsInCurrentScript} · ${formatClock(playbackState.elapsedMs)}"
                                isRecording -> "ĐANG GHI · ${formatClock(recordElapsedMs)} · ${script.steps.size}đ (vô hạn)"
                                else -> "${selectedAspect.label} · ${script.steps.size} điểm · Kéo để chỉnh"
                            },
                            style = MonoCoordStyle,
                            color = when {
                                isRunning -> accents.running
                                isRecording -> accents.danger
                                else -> Color(0xFFBAC6DA)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showAspectMenu = true },
                            modifier = Modifier.testTag("canvas_aspect_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.AspectRatio,
                                contentDescription = "Chọn tỷ lệ màn hình",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        DropdownMenu(
                            expanded = showAspectMenu,
                            onDismissRequest = { showAspectMenu = false },
                        ) {
                            CanvasAspect.entries.forEach { aspect ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (selectedAspect == aspect) "✓ ${aspect.label}" else aspect.label,
                                            fontWeight = if (selectedAspect == aspect) FontWeight.Bold else FontWeight.Normal,
                                        )
                                    },
                                    onClick = {
                                        selectedAspect = aspect
                                        showAspectMenu = false
                                    },
                                )
                            }
                        }
                    }
                    IconButton(onClick = onPickScreenshot, modifier = Modifier.testTag("canvas_pick_image")) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = stringResource(R.string.action_import_screenshot),
                            tint = Color.White,
                        )
                    }
                    if (screenshotUri != null) {
                        IconButton(onClick = onResetScreenshot) {
                            Icon(
                                imageVector = Icons.Default.Restore,
                                contentDescription = stringResource(R.string.action_reset_canvas),
                                tint = Color(0xFFBAC6DA),
                            )
                        }
                    }
                    IconButton(
                        onClick = onLaunchOverlay,
                        modifier = Modifier.testTag("canvas_launch_overlay"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = "Mở thanh nổi trên game",
                            tint = accents.running,
                        )
                    }
                    if (activeCombination == null) {
                        IconButton(
                            onClick = onSaveScript,
                            modifier = Modifier.testTag("canvas_save_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Save,
                                contentDescription = stringResource(R.string.action_save),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            // Middle Interactive Stage Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF070A0F)),
                contentAlignment = Alignment.Center,
            ) {
                BoxWithConstraints(
                    modifier = stageModifier
                        .clip(RoundedCornerShape(if (selectedAspect.ratio == null) 0.dp else 12.dp))
                        .border(
                            width = if (selectedAspect.ratio == null) 0.dp else 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(if (selectedAspect.ratio == null) 0.dp else 12.dp),
                        ),
                ) {
                    val canvasWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                    val canvasHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

                    // Background Image (User screenshot or Landscape 16:9 RoK blueprint)
                    if (customBitmap != null) {
                        Image(
                            bitmap = customBitmap!!.asImageBitmap(),
                            contentDescription = stringResource(R.string.cd_canvas_map),
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Image(
                            painter = painterResource(
                                id = if (selectedAspect.ratio != null || isDeviceLandscape) {
                                    R.drawable.img_rok_canvas_land
                                } else {
                                    R.drawable.img_rok_canvas
                                }
                            ),
                            contentDescription = stringResource(R.string.cd_canvas_map),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x280A0D14)),
                    )

                    // Recording Gesture Capture & Drawing Layer
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(isRecording, isRunning, canvasWidthPx, canvasHeightPx) {
                                if (!isRecording || isRunning) return@pointerInput
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val downTime = System.currentTimeMillis()
                                    val startPos = down.position
                                    var endPos = startPos
                                    var moved = false
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull() ?: break
                                        endPos = change.position
                                        if (hypot(endPos.x - startPos.x, endPos.y - startPos.y) > 30f) {
                                            moved = true
                                        }
                                        if (!change.pressed) break
                                    }
                                    val upTime = System.currentTimeMillis()
                                    val holdMs = (upTime - downTime).coerceAtLeast(60L)
                                    val delaySinceLast = if (lastRecordedTimeMs == 0L) {
                                        settings.defaultTapDelayMs
                                    } else {
                                        (downTime - lastRecordedTimeMs).coerceAtLeast(50L)
                                    }
                                    lastRecordedTimeMs = upTime
                                    val nx1 = (startPos.x / canvasWidthPx).coerceIn(0.02f, 0.98f)
                                    val ny1 = (startPos.y / canvasHeightPx).coerceIn(0.03f, 0.97f)
                                    val nx2 = (endPos.x / canvasWidthPx).coerceIn(0.02f, 0.98f)
                                    val ny2 = (endPos.y / canvasHeightPx).coerceIn(0.03f, 0.97f)

                                    if (moved) {
                                        onAddStep(
                                            onCreateSwipeStep(nx1, ny1, nx2, ny2, "Vuốt ghi lại").copy(
                                                delayBeforeMs = delaySinceLast,
                                                durationMs = holdMs.coerceIn(140L, 5000L),
                                            )
                                        )
                                    } else if (holdMs >= 350L) {
                                        onAddStep(
                                            onCreateTapStep(nx1, ny1, "Nhấn giữ").copy(
                                                actionType = StepActionType.LONG_PRESS,
                                                delayBeforeMs = delaySinceLast,
                                                durationMs = holdMs.coerceIn(350L, 10_000L),
                                            )
                                        )
                                    } else {
                                        onAddStep(
                                            onCreateTapStep(nx1, ny1, "Điểm #${script.steps.size + 1}").copy(
                                                delayBeforeMs = delaySinceLast,
                                                durationMs = 80L,
                                            )
                                        )
                                    }
                                    lastTapFeedback = startPos to upTime
                                    if (settings.hapticFeedback) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            },
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height

                            if (settings.showGridOverlay) {
                                val gridColor = Color(0x2AFFFFFF)
                                for (i in 1..9) {
                                    val x = w * (i / 10f)
                                    val y = h * (i / 10f)
                                    drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                                }
                            }

                            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                            var prevEnd: Offset? = null
                            displayedSteps.forEach { step ->
                                val startPt = Offset(step.startX * w, step.startY * h)
                                val endPt = Offset(step.endX * w, step.endY * h)
                                if (prevEnd != null && step.actionType.isPointerAction) {
                                    drawLine(
                                        color = Color(0x4AE5B24C),
                                        start = prevEnd!!,
                                        end = startPt,
                                        strokeWidth = 2.5f,
                                        pathEffect = dashEffect,
                                    )
                                }
                                if (step.actionType == StepActionType.SWIPE) {
                                    drawLine(
                                        color = swipeColor,
                                        start = startPt,
                                        end = endPt,
                                        strokeWidth = 6f,
                                        cap = StrokeCap.Round,
                                    )
                                    val angle = atan2((endPt.y - startPt.y).toDouble(), (endPt.x - startPt.x).toDouble())
                                    val arrowLen = 22f
                                    val p1 = Offset(
                                        endPt.x - arrowLen * cos(angle - 0.5).toFloat(),
                                        endPt.y - arrowLen * sin(angle - 0.5).toFloat(),
                                    )
                                    val p2 = Offset(
                                        endPt.x - arrowLen * cos(angle + 0.5).toFloat(),
                                        endPt.y - arrowLen * sin(angle + 0.5).toFloat(),
                                    )
                                    drawLine(swipeColor, endPt, p1, strokeWidth = 6f, cap = StrokeCap.Round)
                                    drawLine(swipeColor, endPt, p2, strokeWidth = 6f, cap = StrokeCap.Round)
                                    prevEnd = endPt
                                } else if (step.actionType.isPointerAction) {
                                    prevEnd = startPt
                                }
                            }

                            lastTapFeedback?.let { (pt, _) ->
                                val p = recRipple.value
                                if (p < 1f) {
                                    drawCircle(
                                        color = Color(0xFFE05252).copy(alpha = 1f - p),
                                        radius = 16f + 60f * p,
                                        center = pt,
                                        style = Stroke(width = 4f),
                                    )
                                }
                            }

                            if (activePulse != null && isRunning) {
                                val p = pulseProgress.value
                                val sPt = Offset(activePulse.startX * w, activePulse.startY * h)
                                val ePt = Offset(activePulse.endX * w, activePulse.endY * h)
                                val pulseColor = when (activePulse.actionType) {
                                    StepActionType.TAP -> goldColor
                                    StepActionType.LONG_PRESS -> longPressColor
                                    StepActionType.SWIPE -> swipeColor
                                    else -> systemColor
                                }
                                if (activePulse.actionType == StepActionType.SWIPE) {
                                    val cur = Offset(
                                        sPt.x + (ePt.x - sPt.x) * p,
                                        sPt.y + (ePt.y - sPt.y) * p,
                                    )
                                    drawLine(
                                        color = pulseColor.copy(alpha = 0.85f),
                                        start = sPt,
                                        end = cur,
                                        strokeWidth = 10f,
                                        cap = StrokeCap.Round,
                                    )
                                    drawCircle(color = pulseColor.copy(alpha = 0.35f), radius = 26f, center = cur)
                                    drawCircle(color = Color.White, radius = 9f, center = cur)
                                } else {
                                    drawCircle(
                                        color = pulseColor.copy(alpha = (1f - p) * 0.9f),
                                        radius = 22f + 68f * p,
                                        center = sPt,
                                        style = Stroke(width = 6f),
                                    )
                                    drawCircle(
                                        color = pulseColor.copy(alpha = (1f - p) * 0.35f),
                                        radius = 16f + 46f * p,
                                        center = sPt,
                                    )
                                }
                            }
                        }
                    }

                    // Draggable Numbered Step Markers inside game frame
                    displayedSteps.forEachIndexed { idx, step ->
                        val markerColor = stepActionColor(step.actionType)
                        val isActive = isRunning && playbackState.currentStepIndex == idx
                        val markerSizeDp = 48.dp
                        val halfPx = with(density) { (markerSizeDp / 2).toPx() }
                        val xPx = (step.startX * canvasWidthPx - halfPx).roundToInt()
                        val yPx = (step.startY * canvasHeightPx - halfPx).roundToInt()

                        Box(
                            modifier = Modifier
                                .offset { IntOffset(xPx, yPx) }
                                .size(markerSizeDp)
                                .pointerInput(idx, isRunning, isRecording, displayedSteps.size, canvasWidthPx, canvasHeightPx) {
                                    if (isRunning || isRecording) return@pointerInput
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val nx = (step.startX + dragAmount.x / canvasWidthPx).coerceIn(0.02f, 0.98f)
                                        val ny = (step.startY + dragAmount.y / canvasHeightPx).coerceIn(0.03f, 0.97f)
                                        val dx = nx - step.startX
                                        val dy = ny - step.startY
                                        onUpdateStep(
                                            idx,
                                            step.copy(
                                                startX = nx,
                                                startY = ny,
                                                endX = (step.endX + dx).coerceIn(0.02f, 0.98f),
                                                endY = (step.endY + dy).coerceIn(0.03f, 0.97f),
                                            ),
                                        )
                                    }
                                }
                                .clickable(enabled = !isRunning && !isRecording) { editingStepIndex = idx },
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isActive) markerColor else markerColor.copy(alpha = 0.9f),
                                border = BorderStroke(if (isActive) 3.dp else 2.dp, Color.White),
                                shadowElevation = if (isActive) 10.dp else 4.dp,
                                modifier = Modifier.size(if (isActive) 36.dp else 30.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFF0E1117),
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }

                        if (step.actionType == StepActionType.SWIPE && !isRunning && !isRecording) {
                            val endSize = 48.dp
                            val endHalf = with(density) { (endSize / 2).toPx() }
                            Box(
                                modifier = Modifier
                                    .offset {
                                        IntOffset(
                                            (step.endX * canvasWidthPx - endHalf).roundToInt(),
                                            (step.endY * canvasHeightPx - endHalf).roundToInt(),
                                        )
                                    }
                                    .size(endSize)
                                    .pointerInput(idx, canvasWidthPx, canvasHeightPx) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            onUpdateStep(
                                                idx,
                                                step.copy(
                                                    endX = (step.endX + dragAmount.x / canvasWidthPx).coerceIn(0.02f, 0.98f),
                                                    endY = (step.endY + dragAmount.y / canvasHeightPx).coerceIn(0.03f, 0.97f),
                                                ),
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = swipeColor.copy(alpha = 0.35f),
                                    border = BorderStroke(2.dp, swipeColor),
                                    modifier = Modifier.size(22.dp),
                                ) {}
                            }
                        }
                    }
                }
            }

            // Bottom Dock: Horizontal Floating Toolbar (fits cleanly on ALL landscape & portrait screens!)
            Surface(
                color = Color(0xF010151F),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    // Draggable-style pill toolbar
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0xFF172030),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .offset { IntOffset(toolbarOffset.roundToInt(), 0) }
                            .testTag("floating_control_bar"),
                    ) {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 28.dp, height = 40.dp)
                                    .pointerInput(Unit) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            toolbarOffset = (toolbarOffset + dragAmount.x).coerceIn(-120f, 120f)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DragIndicator,
                                    contentDescription = null,
                                    tint = Color(0xFF8C9AB0),
                                    modifier = Modifier.size(16.dp),
                                )
                            }

                            IconButton(
                                onClick = {
                                    when {
                                        isRunning -> onTogglePause()
                                        activeCombination != null -> onPlayCombination(activeCombination)
                                        script.steps.isEmpty() -> onNotify("Hãy chạm để ghi hoặc bấm + để thêm điểm")
                                        else -> {
                                            isRecording = false
                                            onPlayScript()
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("toolbar_play_pause"),
                            ) {
                                Icon(
                                    imageVector = if (playbackState.phase == PlaybackPhase.RUNNING) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = stringResource(R.string.cd_play_pause),
                                    tint = accents.running,
                                )
                            }

                            AnimatedVisibility(visible = isRunning) {
                                IconButton(
                                    onClick = onStopPlayback,
                                    modifier = Modifier.testTag("toolbar_stop"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Stop,
                                        contentDescription = stringResource(R.string.cd_stop),
                                        tint = accents.danger,
                                    )
                                }
                            }

                            AnimatedVisibility(visible = toolbarExpanded && activeCombination == null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            if (isRunning) onStopPlayback()
                                            isRecording = !isRecording
                                            lastRecordedTimeMs = 0L
                                            onNotify(if (isRecording) "Đang ghi không giới hạn — chạm lên khung bản đồ" else "Đã tắt chế độ ghi")
                                        },
                                        modifier = Modifier.testTag("toolbar_record"),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(if (isRecording) accents.danger.copy(alpha = 0.25f) else Color.Transparent)
                                                .border(
                                                    width = if (isRecording) 1.5.dp else 0.dp,
                                                    color = if (isRecording) accents.danger else Color.Transparent,
                                                    shape = CircleShape,
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.FiberManualRecord,
                                                contentDescription = stringResource(R.string.cd_record_toggle),
                                                tint = if (isRecording) accents.danger else Color(0xFFFF8F8F),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = {
                                            isRecording = false
                                            val offset = ((script.steps.size % 5) - 2) * 0.05f
                                            onAddStep(
                                                onCreateTapStep(
                                                    (0.50f + offset).coerceIn(0.12f, 0.88f),
                                                    (0.50f + offset).coerceIn(0.15f, 0.85f),
                                                    "Điểm #${script.steps.size + 1}",
                                                )
                                            )
                                        },
                                        modifier = Modifier.testTag("toolbar_add_tap"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AddCircleOutline,
                                            contentDescription = stringResource(R.string.cd_add_tap),
                                            tint = goldColor,
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            isRecording = false
                                            onAddStep(onCreateSwipeStep(0.30f, 0.56f, 0.72f, 0.42f, "Vuốt màn hình"))
                                        },
                                        modifier = Modifier.testTag("toolbar_add_swipe"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Swipe,
                                            contentDescription = stringResource(R.string.cd_add_swipe),
                                            tint = swipeColor,
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            isRecording = false
                                            showSystemPicker = true
                                        },
                                        modifier = Modifier.testTag("toolbar_add_system"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Layers,
                                            contentDescription = stringResource(R.string.cd_add_system),
                                            tint = systemColor,
                                        )
                                    }

                                    IconButton(
                                        onClick = { showSettingsSheet = true },
                                        modifier = Modifier.testTag("toolbar_settings"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Tune,
                                            contentDescription = stringResource(R.string.cd_canvas_settings),
                                            tint = Color.White,
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = { toolbarExpanded = !toolbarExpanded },
                                modifier = Modifier.testTag("toolbar_collapse"),
                            ) {
                                Icon(
                                    imageVector = if (toolbarExpanded) Icons.Default.ChevronLeft else Icons.Default.ChevronRight,
                                    contentDescription = stringResource(R.string.cd_collapse_bar),
                                    tint = Color(0xFFBAC6DA),
                                )
                            }
                        }
                    }

                    // Compact Status Text
                    val loopLabel = if (isRunning) {
                        when (playbackState.stopCondition) {
                            StopCondition.LOOPS -> "Vòng ${playbackState.currentLoop}/${playbackState.totalLoops} · "
                            StopCondition.DURATION -> "Vòng ${playbackState.currentLoop} · "
                            StopCondition.INFINITE -> "Vòng ${playbackState.currentLoop}/∞ · "
                        }
                    } else {
                        ""
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (isRunning && playbackState.activePulse != null) {
                            Icon(
                                imageVector = stepActionIcon(playbackState.activePulse.actionType),
                                contentDescription = null,
                                tint = stepActionColor(playbackState.activePulse.actionType),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = when {
                                isRunning -> "$loopLabel${playbackState.statusNote}"
                                isRecording -> "Đang ghi ${formatClock(recordElapsedMs)} · Chạm/giữ/vuốt trên bản đồ ngang"
                                displayedSteps.isEmpty() -> "Bấm Ghi (●) hoặc Thêm (+) để đặt điểm chuẩn ngang"
                                else -> "Chuẩn ${selectedAspect.label} · ${settings.preferredEdition.shortLabel} (${displayedSteps.size} bước)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCFD8E6),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    editingStepIndex?.let { idx ->
        val step = script.steps.getOrNull(idx)
        if (step != null) {
            StepInspectorSheet(
                stepIndex = idx,
                totalSteps = script.steps.size,
                step = step,
                onDismiss = { editingStepIndex = null },
                onSave = { updated -> onUpdateStep(idx, updated) },
                onMoveUp = {
                    if (idx > 0) {
                        onMoveStep(idx, idx - 1)
                        editingStepIndex = idx - 1
                    }
                },
                onMoveDown = {
                    if (idx < script.steps.lastIndex) {
                        onMoveStep(idx, idx + 1)
                        editingStepIndex = idx + 1
                    }
                },
                onDelete = {
                    onRemoveStep(idx)
                    editingStepIndex = null
                },
            )
        }
    }

    if (showSettingsSheet) {
        ScriptSettingsSheet(
            script = script,
            onDismiss = { showSettingsSheet = false },
            onApply = { updated, shouldSave ->
                onUpdateScript { updated }
                if (shouldSave) onSaveScript()
            },
            onClearSteps = onClearSteps,
        )
    }

    if (showSystemPicker) {
        SystemActionPickerDialog(
            onDismiss = { showSystemPicker = false },
            onPick = { type ->
                onAddStep(
                    MacroStep(
                        actionType = type,
                        startX = 0.5f,
                        startY = 0.5f,
                        endX = 0.5f,
                        endY = 0.5f,
                        delayBeforeMs = 500L,
                        durationMs = if (type == StepActionType.WAIT) 1200L else 120L,
                        repeatCount = 1,
                        label = type.label,
                    )
                )
            },
        )
    }
}
