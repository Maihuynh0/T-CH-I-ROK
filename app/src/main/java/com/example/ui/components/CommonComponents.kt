package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ScriptMode
import com.example.data.StepActionType
import com.example.ui.theme.MonoCoordStyle
import com.example.ui.theme.RokTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatDurationShort(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return when {
        min > 0 -> "${min}p ${sec}s"
        ms < 1000L -> "${ms}ms"
        else -> String.format(Locale.getDefault(), "%.1fs", ms / 1000f)
    }
}

fun formatClock(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val min = (totalSec % 3600L) / 60L
    val sec = totalSec % 60L
    return if (hrs > 0L) {
        String.format(Locale.getDefault(), "%d:%02d:%02d", hrs, min, sec)
    } else {
        String.format(Locale.getDefault(), "%02d:%02d", min, sec)
    }
}

fun formatTimestamp(timestamp: Long): String {
    val sdf = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

@Composable
fun stepActionColor(type: StepActionType): Color {
    val accents = RokTheme.accents
    return when (type) {
        StepActionType.TAP -> MaterialTheme.colorScheme.primary
        StepActionType.LONG_PRESS -> accents.longPress
        StepActionType.SWIPE -> accents.swipe
        StepActionType.BACK, StepActionType.HOME, StepActionType.RECENTS, StepActionType.SCREENSHOT -> accents.system
        StepActionType.WAIT -> accents.running
    }
}

fun stepActionIcon(type: StepActionType): ImageVector = when (type) {
    StepActionType.TAP -> Icons.Default.TouchApp
    StepActionType.LONG_PRESS -> Icons.Default.PanTool
    StepActionType.SWIPE -> Icons.Default.Swipe
    StepActionType.BACK -> Icons.AutoMirrored.Filled.ArrowBack
    StepActionType.HOME -> Icons.Default.Home
    StepActionType.RECENTS -> Icons.Default.Layers
    StepActionType.SCREENSHOT -> Icons.Default.CameraAlt
    StepActionType.WAIT -> Icons.Default.HourglassTop
}

@Composable
fun modeBadgeColors(mode: ScriptMode): Pair<Color, Color> {
    val accents = RokTheme.accents
    return when (mode) {
        ScriptMode.RECORD -> accents.dangerContainer to accents.danger
        ScriptMode.MANUAL -> accents.swipeContainer to accents.swipe
        ScriptMode.PRESET -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
    }
}

fun modeIcon(mode: ScriptMode): ImageVector = when (mode) {
    ScriptMode.RECORD -> Icons.Default.FiberManualRecord
    ScriptMode.MANUAL -> Icons.Default.Tune
    ScriptMode.PRESET -> Icons.Default.Verified
}

@Composable
fun ModePill(mode: ScriptMode, modifier: Modifier = Modifier) {
    val (bg, fg) = modeBadgeColors(mode)
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = modeIcon(mode),
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = mode.label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun MetricPill(
    label: String,
    value: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun ComplianceInfoCard(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    serviceConnected: Boolean = false,
    onOpenAccessibilitySettings: (() -> Unit)? = null,
    onOpenOverlaySettings: (() -> Unit)? = null,
    onLaunchFloatingBar: (() -> Unit)? = null,
) {
    val accents = RokTheme.accents
    val tint = if (serviceConnected) accents.running else MaterialTheme.colorScheme.primary
    val bg = if (serviceConnected) accents.runningContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = bg),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.4f)),
    ) {
        Column(
            modifier = Modifier.padding(if (compact) 12.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Surface(
                    color = tint.copy(alpha = 0.2f),
                    shape = CircleShape,
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = if (serviceConnected) {
                            "Dịch vụ chạm thật: ĐÃ BẬT · Ghi vô hạn"
                        } else {
                            "Chưa bật Dịch vụ Trợ năng (chạm thật)"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (serviceConnected) {
                            "Thanh điều khiển nổi sẵn sàng chạy trực tiếp trên Rise of Kingdoms. Thời gian ghi thao tác là không giới hạn."
                        } else {
                            "Bật \"RoK Macro Tự động chạm\" trong Cài đặt Trợ năng để chạm/vuốt thật trên màn hình game và ghi không giới hạn thời gian."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (onOpenAccessibilitySettings != null || onLaunchFloatingBar != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (serviceConnected && onLaunchFloatingBar != null) {
                        Button(
                            onClick = onLaunchFloatingBar,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("launch_floating_overlay_button"),
                        ) {
                            Text("Bật thanh nổi trên game")
                        }
                    } else if (onOpenAccessibilitySettings != null) {
                        Button(
                            onClick = onOpenAccessibilitySettings,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_accessibility_settings_button"),
                        ) {
                            Text("Bật Trợ năng")
                        }
                    }
                    if (onOpenOverlaySettings != null) {
                        OutlinedButton(
                            onClick = onOpenOverlaySettings,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("open_overlay_settings_button"),
                        ) {
                            Text("Quyền nổi")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreateScriptModeDialog(
    onDismiss: () -> Unit,
    onSelectMode: (ScriptMode) -> Unit,
    onImportJson: () -> Unit,
) {
    val accents = RokTheme.accents
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Text(
                text = "Tạo kịch bản mới",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DialogModeOptionCard(
                    title = "Ghi trực tiếp trong game",
                    subtitle = "Mở thanh điều khiển nổi trên RoK để ghi thao tác thật, không giới hạn thời gian.",
                    icon = Icons.Default.FiberManualRecord,
                    tint = accents.danger,
                    onClick = { onSelectMode(ScriptMode.RECORD) },
                    testTag = "create_mode_record",
                )
                DialogModeOptionCard(
                    title = "Đặt thủ công (Manual Mode)",
                    subtitle = "Chủ động thêm từng điểm chạm, mũi tên vuốt hoặc hành động hệ thống và kéo chỉnh tọa độ.",
                    icon = Icons.Default.Tune,
                    tint = accents.swipe,
                    onClick = { onSelectMode(ScriptMode.MANUAL) },
                    testTag = "create_mode_manual",
                )
                OutlinedButton(
                    onClick = onImportJson,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("create_mode_import_json"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Nhập từ mã JSON")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Đóng")
            }
        },
    )
}

@Composable
private fun DialogModeOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = tint.copy(alpha = 0.16f),
                shape = CircleShape,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun ImportJsonDialog(
    onDismiss: () -> Unit,
    onImport: (String) -> Boolean,
) {
    var jsonText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text("Nhập kịch bản JSON", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Dán nội dung JSON đã xuất từ RoK Macro để khôi phục nhanh kịch bản.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = jsonText,
                    onValueChange = {
                        jsonText = it
                        errorMsg = null
                    },
                    placeholder = { Text("{ \"name\": \"...\", \"steps\": [...] }", style = MonoCoordStyle) },
                    textStyle = MonoCoordStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .testTag("import_json_input"),
                    isError = errorMsg != null,
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ok = onImport(jsonText)
                    if (ok) {
                        onDismiss()
                    } else {
                        errorMsg = "Cú pháp JSON không hợp lệ."
                    }
                },
                enabled = jsonText.isNotBlank(),
                modifier = Modifier.testTag("confirm_import_json_button"),
            ) {
                Text("Nhập kịch bản")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        },
    )
}

@Composable
fun NumericLongField(
    label: String,
    value: Long,
    onValueChange: (Long) -> Unit,
    suffix: String = "ms",
    minValue: Long = 0L,
    maxValue: Long = Long.MAX_VALUE,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    var text by remember { mutableStateOf(value.toString()) }
    LaunchedEffect(value) {
        if (text.toLongOrNull() != value) {
            text = value.toString()
        }
    }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            val filtered = raw.filter { it.isDigit() }
            text = filtered
            filtered.toLongOrNull()?.let { parsed ->
                onValueChange(parsed.coerceIn(minValue, maxValue))
            }
        },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        suffix = if (suffix.isNotEmpty()) { { Text(suffix, style = MonoCoordStyle) } } else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = MonoCoordStyle.copy(
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        ),
        modifier = if (testTag != null) modifier.testTag(testTag) else modifier,
    )
}

@Composable
fun NumericIntField(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    suffix: String = "",
    minValue: Int = 0,
    maxValue: Int = Int.MAX_VALUE,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    var text by remember { mutableStateOf(value.toString()) }
    LaunchedEffect(value) {
        if (text.toIntOrNull() != value) {
            text = value.toString()
        }
    }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            val filtered = raw.filter { it.isDigit() }
            text = filtered
            filtered.toIntOrNull()?.let { parsed ->
                onValueChange(parsed.coerceIn(minValue, maxValue))
            }
        },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        suffix = if (suffix.isNotEmpty()) { { Text(suffix, style = MonoCoordStyle) } } else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = MonoCoordStyle.copy(
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        ),
        modifier = if (testTag != null) modifier.testTag(testTag) else modifier,
    )
}

@Composable
fun NumericFloatField(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    suffix: String = "x",
    minValue: Float = 0.1f,
    maxValue: Float = 10f,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    var text by remember { mutableStateOf(String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')) }
    LaunchedEffect(value) {
        val current = text.replace(',', '.').toFloatOrNull()
        if (current == null || kotlin.math.abs(current - value) > 0.005f) {
            text = String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        }
    }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            val cleaned = raw.filter { it.isDigit() || it == '.' || it == ',' }
            text = cleaned
            cleaned.replace(',', '.').toFloatOrNull()?.let { parsed ->
                onValueChange(parsed.coerceIn(minValue, maxValue))
            }
        },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        suffix = if (suffix.isNotEmpty()) { { Text(suffix, style = MonoCoordStyle) } } else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        textStyle = MonoCoordStyle.copy(
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        ),
        modifier = if (testTag != null) modifier.testTag(testTag) else modifier,
    )
}

suspend fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int = 1440): Bitmap? =
    withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        }.getOrNull()
    }
