package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MacroScript
import com.example.data.MacroStep
import com.example.data.StepActionType
import com.example.data.StopCondition
import com.example.ui.theme.MonoCoordStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StepInspectorSheet(
    stepIndex: Int,
    totalSteps: Int,
    step: MacroStep,
    onDismiss: () -> Unit,
    onSave: (MacroStep) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
) {
    var draft by remember(step) { mutableStateOf(step) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Chỉnh sửa bước #${stepIndex + 1}",
                    style = MaterialTheme.typography.titleLarge,
                )
                Row {
                    IconButton(onClick = onMoveUp, enabled = stepIndex > 0) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Đưa lên trước")
                    }
                    IconButton(onClick = onMoveDown, enabled = stepIndex < totalSteps - 1) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = "Đưa xuống sau")
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_step_button")) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Xóa bước",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = draft.label,
                onValueChange = { draft = draft.copy(label = it) },
                label = { Text("Ghi chú (VD: Ruộng lúa, Nút trợ giúp...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Loại thao tác", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                StepActionType.entries.forEach { type ->
                    FilterChip(
                        selected = draft.actionType == type,
                        onClick = { draft = draft.copy(actionType = type) },
                        label = { Text(type.label) },
                        leadingIcon = {
                            Icon(
                                imageVector = stepActionIcon(type),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
            }

            if (draft.actionType.isPointerAction) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Tọa độ bắt đầu: X ${(draft.startX * 100).toInt()}% · Y ${(draft.startY * 100).toInt()}%",
                            style = MonoCoordStyle,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (draft.actionType == StepActionType.SWIPE) {
                            Text(
                                text = "Tọa độ kết thúc: X ${(draft.endX * 100).toInt()}% · Y ${(draft.endY * 100).toInt()}%",
                                style = MonoCoordStyle,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
                }
            }

            Text("Độ trễ trước khi chạy: ${draft.delayBeforeMs}ms", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = draft.delayBeforeMs.toFloat(),
                onValueChange = { draft = draft.copy(delayBeforeMs = it.toLong()) },
                valueRange = 50f..5000f,
            )

            Text(
                text = if (draft.actionType == StepActionType.SWIPE) {
                    "Thời gian vuốt: ${draft.durationMs}ms"
                } else {
                    "Thời lượng nhấn giữ: ${draft.durationMs}ms"
                },
                style = MaterialTheme.typography.bodySmall,
            )
            Slider(
                value = draft.durationMs.toFloat(),
                onValueChange = { draft = draft.copy(durationMs = it.toLong()) },
                valueRange = 50f..2500f,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Lặp lại bước này", style = MaterialTheme.typography.bodyMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { draft = draft.copy(repeatCount = (draft.repeatCount - 1).coerceAtLeast(1)) }) {
                        Icon(Icons.Default.Remove, contentDescription = "Giảm số lần")
                    }
                    Text("${draft.repeatCount}×", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { draft = draft.copy(repeatCount = (draft.repeatCount + 1).coerceAtMost(50)) }) {
                        Icon(Icons.Default.Add, contentDescription = "Tăng số lần")
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Text("Đóng")
                }
                Button(
                    onClick = {
                        onSave(draft)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_step_button"),
                ) {
                    Text("Cập nhật")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScriptSettingsSheet(
    script: MacroScript,
    onDismiss: () -> Unit,
    onApply: (MacroScript, Boolean) -> Unit,
    onClearSteps: () -> Unit,
) {
    var draft by remember(script) { mutableStateOf(script) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Cấu hình kịch bản", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = draft.name,
                onValueChange = { draft = draft.copy(name = it) },
                label = { Text("Tên kịch bản") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("canvas_script_name_input"),
            )
            OutlinedTextField(
                value = draft.category,
                onValueChange = { draft = draft.copy(category = it) },
                label = { Text("Nhóm (VD: Tài nguyên, Liên minh, Quân đội...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "Tốc độ phát: ${String.format(Locale.getDefault(), "%.2fx", draft.speedMultiplier)}",
                style = MaterialTheme.typography.bodySmall,
            )
            Slider(
                value = draft.speedMultiplier,
                onValueChange = { draft = draft.copy(speedMultiplier = it) },
                valueRange = 0.5f..4.0f,
                steps = 13,
            )
            Text(
                text = "Chống lặp ngẫu nhiên: ±${draft.jitterMs}ms · ±${draft.jitterPx}px",
                style = MaterialTheme.typography.bodySmall,
            )
            Slider(
                value = draft.jitterMs.toFloat(),
                onValueChange = { draft = draft.copy(jitterMs = it.toLong()) },
                valueRange = 0f..300f,
            )

            Text("Điều kiện dừng", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StopCondition.entries.forEach { sc ->
                    FilterChip(
                        selected = draft.stopCondition == sc,
                        onClick = { draft = draft.copy(stopCondition = sc) },
                        label = { Text(sc.label) },
                    )
                }
            }
            if (draft.stopCondition == StopCondition.LOOPS) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Số vòng lặp", style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { draft = draft.copy(loopCount = (draft.loopCount - 1).coerceAtLeast(1)) }) {
                            Icon(Icons.Default.Remove, contentDescription = "Giảm vòng")
                        }
                        Text("${draft.loopCount}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { draft = draft.copy(loopCount = (draft.loopCount + 1).coerceAtMost(999)) }) {
                            Icon(Icons.Default.Add, contentDescription = "Tăng vòng")
                        }
                    }
                }
            } else if (draft.stopCondition == StopCondition.DURATION) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Dừng sau (phút)", style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { draft = draft.copy(stopDurationMinutes = (draft.stopDurationMinutes - 5).coerceAtLeast(1)) }) {
                            Icon(Icons.Default.Remove, contentDescription = "Giảm phút")
                        }
                        Text("${draft.stopDurationMinutes}p", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { draft = draft.copy(stopDurationMinutes = (draft.stopDurationMinutes + 5).coerceAtMost(240)) }) {
                            Icon(Icons.Default.Add, contentDescription = "Tăng phút")
                        }
                    }
                }
            }

            if (draft.steps.isNotEmpty()) {
                OutlinedButton(
                    onClick = {
                        onClearSteps()
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(6.dp))
                    Text("Xóa tất cả điểm thao tác", color = MaterialTheme.colorScheme.error)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        onApply(draft, false)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Text("Áp dụng")
                }
                Button(
                    onClick = {
                        onApply(draft, true)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_script_sheet_button"),
                ) {
                    Text("Lưu kịch bản")
                }
            }
        }
    }
}

@Composable
fun SystemActionPickerDialog(
    onDismiss: () -> Unit,
    onPick: (StepActionType) -> Unit,
) {
    val actions = listOf(
        StepActionType.BACK to "Mô phỏng nút Quay lại (Back)",
        StepActionType.HOME to "Mô phỏng nút Trang chủ (Home)",
        StepActionType.RECENTS to "Mô phỏng mở Đa nhiệm (Recents)",
        StepActionType.SCREENSHOT to "Mô phỏng Chụp màn hình",
        StepActionType.WAIT to "Chờ / Tạm dừng giữa các bước",
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text("Thêm hành động hệ thống") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                actions.forEach { (type, desc) ->
                    Surface(
                        onClick = {
                            onPick(type)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, stepActionColor(type).copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = stepActionIcon(type),
                                contentDescription = null,
                                tint = stepActionColor(type),
                            )
                            Column {
                                Text(type.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Đóng") }
        },
    )
}
