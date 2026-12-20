package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.IntegrationInstructions
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CanvasAspect
import com.example.data.MacroScript
import com.example.data.MacroSettings
import com.example.data.RokEdition
import com.example.data.RunLog
import com.example.data.StopCondition
import com.example.data.ThemeOption
import com.example.ui.components.ComplianceInfoCard
import com.example.ui.components.NumericFloatField
import com.example.ui.components.NumericIntField
import com.example.ui.components.NumericLongField
import com.example.ui.components.formatDurationShort
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.MonoCoordStyle
import com.example.ui.theme.RokTheme
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: MacroSettings,
    runLogs: List<RunLog>,
    scripts: List<MacroScript>,
    serviceConnected: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onLaunchFloatingBar: () -> Unit,
    onUpdateSettings: (MacroSettings) -> Unit,
    onClearLogs: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val sampleScriptId = scripts.firstOrNull()?.id ?: 1L
    val taskerAction = "com.aistudio.rokmacro.ACTION_RUN_MACRO"
    val taskerSnippet = """
Action: $taskerAction
Package: com.aistudio.rokmacro.vxtqnp
Extra: script_id:$sampleScriptId
Target: Activity
    """.trimIndent()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text("Cài đặt & Tích hợp", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Tham số mặc định, điều kiện dừng, Tasker Intent và lịch sử chạy thử.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Real Accessibility Engine status card
        item {
            ComplianceInfoCard(
                serviceConnected = serviceConnected,
                onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                onOpenOverlaySettings = onOpenOverlaySettings,
                onLaunchFloatingBar = onLaunchFloatingBar,
            )
        }

        // Default timing & jitter
        item {
            SettingsCard(title = "Thông số chạm & chống lặp mặc định", icon = Icons.Default.Speed) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NumericLongField(
                        label = "Trễ chạm",
                        value = settings.defaultTapDelayMs,
                        onValueChange = { onUpdateSettings(settings.copy(defaultTapDelayMs = it)) },
                        suffix = "ms",
                        minValue = 0L,
                        maxValue = 86_400_000L,
                        modifier = Modifier.weight(1f),
                        testTag = "settings_tap_delay_input",
                    )
                    NumericLongField(
                        label = "Nhấn giữ",
                        value = settings.defaultHoldDurationMs,
                        onValueChange = { onUpdateSettings(settings.copy(defaultHoldDurationMs = it)) },
                        suffix = "ms",
                        minValue = 50L,
                        maxValue = 60_000L,
                        modifier = Modifier.weight(1f),
                        testTag = "settings_hold_duration_input",
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NumericLongField(
                        label = "Thời gian vuốt",
                        value = settings.defaultSwipeDurationMs,
                        onValueChange = { onUpdateSettings(settings.copy(defaultSwipeDurationMs = it)) },
                        suffix = "ms",
                        minValue = 50L,
                        maxValue = 60_000L,
                        modifier = Modifier.weight(1f),
                        testTag = "settings_swipe_duration_input",
                    )
                    NumericFloatField(
                        label = "Tốc độ mặc định",
                        value = settings.defaultSpeed,
                        onValueChange = { onUpdateSettings(settings.copy(defaultSpeed = it)) },
                        suffix = "x",
                        minValue = 0.25f,
                        maxValue = 10f,
                        modifier = Modifier.weight(1f),
                        testTag = "settings_speed_input",
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NumericLongField(
                        label = "Lệch thời gian",
                        value = settings.defaultJitterMs,
                        onValueChange = { onUpdateSettings(settings.copy(defaultJitterMs = it)) },
                        suffix = "ms",
                        minValue = 0L,
                        maxValue = 5_000L,
                        modifier = Modifier.weight(1f),
                        testTag = "settings_jitter_ms_input",
                    )
                    NumericIntField(
                        label = "Lệch tọa độ",
                        value = settings.defaultJitterPx,
                        onValueChange = { onUpdateSettings(settings.copy(defaultJitterPx = it)) },
                        suffix = "px",
                        minValue = 0,
                        maxValue = 100,
                        modifier = Modifier.weight(1f),
                        testTag = "settings_jitter_px_input",
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NumericIntField(
                        label = "Số vòng mặc định",
                        value = settings.defaultLoopCount,
                        onValueChange = { onUpdateSettings(settings.copy(defaultLoopCount = it)) },
                        suffix = "vòng",
                        minValue = 1,
                        maxValue = 99999,
                        modifier = Modifier.weight(1f),
                        testTag = "settings_loop_count_input",
                    )
                    NumericIntField(
                        label = "Dừng sau",
                        value = settings.defaultStopMinutes,
                        onValueChange = { onUpdateSettings(settings.copy(defaultStopMinutes = it)) },
                        suffix = "phút",
                        minValue = 1,
                        maxValue = 1440,
                        modifier = Modifier.weight(1f),
                        testTag = "settings_stop_minutes_input",
                    )
                }
                Text("Điều kiện dừng mặc định", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StopCondition.entries.forEach { sc ->
                        FilterChip(
                            selected = settings.defaultStopCondition == sc,
                            onClick = { onUpdateSettings(settings.copy(defaultStopCondition = sc)) },
                            label = { Text(sc.label, maxLines = 1) },
                        )
                    }
                }
            }
        }

        // RoK Client & Landscape Aspect Options
        item {
            SettingsCard(title = "Phiên bản RoK & Màn hình", icon = Icons.Default.SportsEsports) {
                Text("Phiên bản ưu tiên", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    RokEdition.entries.forEach { edition ->
                        FilterChip(
                            selected = settings.preferredEdition == edition,
                            onClick = { onUpdateSettings(settings.copy(preferredEdition = edition)) },
                            label = { Text("${edition.shortLabel} (${edition.regionTag})") },
                            modifier = Modifier.testTag("settings_edition_${edition.name.lowercase()}"),
                        )
                    }
                }
                Text("Khung tỷ lệ Canvas mặc định", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CanvasAspect.entries.forEach { aspect ->
                        FilterChip(
                            selected = settings.preferredAspect == aspect,
                            onClick = { onUpdateSettings(settings.copy(preferredAspect = aspect)) },
                            label = { Text(aspect.label, maxLines = 1) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tự mở game khi bật thanh nổi", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Tự chuyển sang ${settings.preferredEdition.shortLabel} ngay sau khi bật thanh điều khiển.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.autoLaunchGame,
                        onCheckedChange = { onUpdateSettings(settings.copy(autoLaunchGame = it)) },
                    )
                }
            }
        }

        // Theme & Canvas Options
        item {
            SettingsCard(title = "Giao diện & Canvas", icon = Icons.Default.Palette) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeOption.entries.forEach { option ->
                        FilterChip(
                            selected = settings.themeOption == option,
                            onClick = { onUpdateSettings(settings.copy(themeOption = option)) },
                            label = { Text(option.label) },
                            modifier = Modifier.testTag("theme_chip_${option.name.lowercase()}"),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Hiển thị lưới tọa độ", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Hiện vạch chia % trên Canvas khi đặt điểm.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.showGridOverlay,
                        onCheckedChange = { onUpdateSettings(settings.copy(showGridOverlay = it)) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Rung phản hồi (Haptic)", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Rung nhẹ khi chạm điểm hoặc bắt đầu ghi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.hapticFeedback,
                        onCheckedChange = { onUpdateSettings(settings.copy(hapticFeedback = it)) },
                    )
                }
            }
        }

        // Tasker / MacroDroid Integration
        item {
            SettingsCard(title = "Tích hợp Tasker / MacroDroid", icon = Icons.Default.IntegrationInstructions) {
                Text(
                    "Gọi trực tiếp kịch bản RoK Macro từ Tasker hoặc MacroDroid bằng Intent chuẩn (không cần quyền đặc biệt).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = taskerSnippet,
                        style = MonoCoordStyle,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(12.dp),
                    )
                }
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("RoK Macro Intent", taskerSnippet))
                        onMessage("Đã sao chép cấu hình Tasker Intent")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("copy_tasker_intent_button"),
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sao chép lệnh Intent")
                }
            }
        }

        // Run History header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Lịch sử chạy thử (${runLogs.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (runLogs.isNotEmpty()) {
                    IconButton(onClick = onClearLogs, modifier = Modifier.testTag("clear_logs_button")) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Xóa lịch sử",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }

        if (runLogs.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Chưa có lượt chạy nào được ghi nhận.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else {
            items(runLogs.take(15), key = { it.id }) { log ->
                val statusColor = if (log.status == "Hoàn thành") RokTheme.accents.running else MaterialTheme.colorScheme.primary
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = log.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${log.sourceType} · ${log.loopsCompleted} vòng · ${log.stepsExecuted} bước · ${formatDurationShort(log.durationMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = log.status,
                                style = MaterialTheme.typography.labelMedium,
                                color = statusColor,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = formatTimestamp(log.timestamp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}
