package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesomeMosaic
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Combination
import com.example.data.CombinationEntry
import com.example.data.MacroScript
import com.example.data.StopCondition
import com.example.ui.components.NumericFloatField
import com.example.ui.components.NumericIntField
import com.example.ui.components.NumericLongField
import com.example.ui.theme.RokTheme
import java.util.Locale

@Composable
fun CombinationsScreen(
    combinations: List<Combination>,
    onCreateCombination: () -> Unit,
    onEditCombination: (Combination) -> Unit,
    onRunCombination: (Combination) -> Unit,
    onDeleteCombination: (Combination) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingDelete by remember { mutableStateOf<Combination?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateCombination,
                containerColor = RokTheme.accents.system,
                contentColor = MaterialTheme.colorScheme.background,
                modifier = Modifier.testTag("fab_create_combination"),
            ) {
                Icon(Icons.Default.Add, contentDescription = "Tạo chuỗi kết hợp")
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = "Chế độ kết hợp (Combination)",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = "Nối nhiều kịch bản liên tiếp với tốc độ, vòng lặp và độ trễ riêng.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (combinations.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            color = RokTheme.accents.systemContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(64.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesomeMosaic,
                                    contentDescription = null,
                                    tint = RokTheme.accents.system,
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                        }
                        Text("Chưa có chuỗi kết hợp", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Hãy kết hợp các kịch bản như Thu hoạch → Trợ giúp liên minh → Huấn luyện lính thành 1 chu trình.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(onClick = onCreateCombination, modifier = Modifier.height(48.dp)) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Tạo chuỗi mới")
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(combinations, key = { it.id }) { combo ->
                        CombinationCard(
                            combination = combo,
                            onRun = { onRunCombination(combo) },
                            onEdit = { onEditCombination(combo) },
                            onDelete = { pendingDelete = combo },
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Xóa chuỗi kết hợp?") },
            text = { Text("Xóa \"${target.name}\"? Các kịch bản gốc vẫn được giữ nguyên.") },
            confirmButton = {
                Button(onClick = {
                    onDeleteCombination(target)
                    pendingDelete = null
                }) {
                    Text("Xóa")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Hủy")
                }
            },
        )
    }
}

@Composable
private fun CombinationCard(
    combination: Combination,
    onRun: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val accents = RokTheme.accents
    Card(
        onClick = onEdit,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, accents.system.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("combo_card_${combination.id}"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = combination.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    color = accents.systemContainer,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = "${combination.entries.size} kịch bản",
                        style = MaterialTheme.typography.labelMedium,
                        color = accents.onSystemContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            if (combination.description.isNotBlank()) {
                Text(
                    text = combination.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // Chain preview pills
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                combination.entries.take(4).forEachIndexed { idx, entry ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .background(accents.system.copy(alpha = 0.18f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = accents.system,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = entry.scriptName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${entry.repeatCount}× · ${String.format(Locale.getDefault(), "%.2gx", entry.speedMultiplier)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (combination.entries.size > 4) {
                    Text(
                        text = "+ ${combination.entries.size - 4} kịch bản khác...",
                        style = MaterialTheme.typography.labelSmall,
                        color = accents.system,
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when (combination.stopCondition) {
                        StopCondition.INFINITE -> "Lặp vô hạn"
                        StopCondition.LOOPS -> "Lặp ${combination.loopCount} vòng"
                        StopCondition.DURATION -> "Chạy ${combination.stopDurationMinutes} phút"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Tốc độ ${String.format(Locale.getDefault(), "%.2gx", combination.globalSpeed)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accents.running,
                )
                Text(
                    text = "±${combination.jitterMs}ms",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onRun,
                    enabled = combination.entries.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("run_combo_${combination.id}"),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Chạy chuỗi")
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_combo_${combination.id}")) {
                        Icon(Icons.Default.Edit, contentDescription = "Chỉnh sửa chuỗi")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Xóa chuỗi",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CombinationEditorScreen(
    initialCombination: Combination,
    availableScripts: List<MacroScript>,
    onBack: () -> Unit,
    onSave: (Combination) -> Unit,
) {
    BackHandler { onBack() }

    var draft by remember(initialCombination) { mutableStateOf(initialCombination) }
    var showPickScriptDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("combo_editor_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                    }
                },
                title = {
                    Text(
                        text = if (draft.id == 0L) "Tạo chuỗi kết hợp" else "Chỉnh sửa chuỗi",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    Button(
                        onClick = { onSave(draft) },
                        enabled = draft.name.isNotBlank(),
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .height(48.dp)
                            .testTag("combo_editor_save"),
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Lưu")
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { draft = draft.copy(name = it) },
                    label = { Text("Tên chuỗi kết hợp") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("combo_name_input"),
                )
            }
            item {
                OutlinedTextField(
                    value = draft.description,
                    onValueChange = { draft = draft.copy(description = it) },
                    label = { Text("Mô tả ngắn") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 2,
                )
            }
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Điều khiển chuỗi nâng cao", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            NumericFloatField(
                                label = "Tốc độ",
                                value = draft.globalSpeed,
                                onValueChange = { draft = draft.copy(globalSpeed = it) },
                                suffix = "x",
                                minValue = 0.25f,
                                maxValue = 10f,
                                modifier = Modifier.weight(1f),
                                testTag = "combo_global_speed_input",
                            )
                            NumericLongField(
                                label = "Lệch thời gian",
                                value = draft.jitterMs,
                                onValueChange = { draft = draft.copy(jitterMs = it) },
                                suffix = "ms",
                                minValue = 0L,
                                maxValue = 5_000L,
                                modifier = Modifier.weight(1f),
                                testTag = "combo_jitter_ms_input",
                            )
                            NumericIntField(
                                label = "Lệch px",
                                value = draft.jitterPx,
                                onValueChange = { draft = draft.copy(jitterPx = it) },
                                suffix = "px",
                                minValue = 0,
                                maxValue = 100,
                                modifier = Modifier.weight(1f),
                                testTag = "combo_jitter_px_input",
                            )
                        }
                        Text("Điều kiện dừng", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StopCondition.entries.forEach { sc ->
                                FilterChip(
                                    selected = draft.stopCondition == sc,
                                    onClick = { draft = draft.copy(stopCondition = sc) },
                                    label = { Text(sc.label, maxLines = 1) },
                                )
                            }
                        }
                        if (draft.stopCondition == StopCondition.LOOPS) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                NumericIntField(
                                    label = "Số vòng lặp toàn chuỗi",
                                    value = draft.loopCount,
                                    onValueChange = { draft = draft.copy(loopCount = it) },
                                    suffix = "vòng",
                                    minValue = 1,
                                    maxValue = 99999,
                                    modifier = Modifier.weight(1f),
                                    testTag = "combo_loop_count_input",
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = {
                                        draft = draft.copy(loopCount = (draft.loopCount - 1).coerceAtLeast(1))
                                    }) {
                                        Icon(Icons.Default.Remove, contentDescription = "Giảm vòng")
                                    }
                                    IconButton(onClick = {
                                        draft = draft.copy(loopCount = (draft.loopCount + 1).coerceAtMost(99999))
                                    }) {
                                        Icon(Icons.Default.Add, contentDescription = "Tăng vòng")
                                    }
                                }
                            }
                        } else if (draft.stopCondition == StopCondition.DURATION) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                NumericIntField(
                                    label = "Thời gian chạy",
                                    value = draft.stopDurationMinutes,
                                    onValueChange = { draft = draft.copy(stopDurationMinutes = it) },
                                    suffix = "phút",
                                    minValue = 1,
                                    maxValue = 1440,
                                    modifier = Modifier.weight(1f),
                                    testTag = "combo_duration_minutes_input",
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = {
                                        draft = draft.copy(stopDurationMinutes = (draft.stopDurationMinutes - 5).coerceAtLeast(1))
                                    }) {
                                        Icon(Icons.Default.Remove, contentDescription = "Giảm phút")
                                    }
                                    IconButton(onClick = {
                                        draft = draft.copy(stopDurationMinutes = (draft.stopDurationMinutes + 5).coerceAtMost(1440))
                                    }) {
                                        Icon(Icons.Default.Add, contentDescription = "Tăng phút")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Thứ tự kịch bản (${draft.entries.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    OutlinedButton(
                        onClick = { showPickScriptDialog = true },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("combo_add_script_button"),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Thêm kịch bản")
                    }
                }
            }
            itemsIndexed(draft.entries, key = { idx, e -> "${e.scriptId}_$idx" }) { index, entry ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .background(RokTheme.accents.systemContainer, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "${index + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = RokTheme.accents.onSystemContainer,
                                )
                            }
                            Text(
                                text = entry.scriptName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                enabled = index > 0,
                                onClick = {
                                    val list = draft.entries.toMutableList()
                                    val item = list.removeAt(index)
                                    list.add(index - 1, item)
                                    draft = draft.copy(entries = list.mapIndexed { i, e -> e.copy(orderIndex = i) })
                                },
                            ) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "Di chuyển lên")
                            }
                            IconButton(
                                enabled = index < draft.entries.lastIndex,
                                onClick = {
                                    val list = draft.entries.toMutableList()
                                    val item = list.removeAt(index)
                                    list.add(index + 1, item)
                                    draft = draft.copy(entries = list.mapIndexed { i, e -> e.copy(orderIndex = i) })
                                },
                            ) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "Di chuyển xuống")
                            }
                            IconButton(onClick = {
                                val list = draft.entries.toMutableList().apply { removeAt(index) }
                                draft = draft.copy(entries = list.mapIndexed { i, e -> e.copy(orderIndex = i) })
                            }) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "Gỡ kịch bản",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            NumericIntField(
                                label = "Lặp",
                                value = entry.repeatCount,
                                onValueChange = { v ->
                                    val list = draft.entries.toMutableList()
                                    list[index] = entry.copy(repeatCount = v)
                                    draft = draft.copy(entries = list)
                                },
                                suffix = "×",
                                minValue = 1,
                                maxValue = 999,
                                modifier = Modifier.weight(1f),
                            )
                            NumericLongField(
                                label = "Nghỉ sau",
                                value = entry.delayAfterMs,
                                onValueChange = { v ->
                                    val list = draft.entries.toMutableList()
                                    list[index] = entry.copy(delayAfterMs = v)
                                    draft = draft.copy(entries = list)
                                },
                                suffix = "ms",
                                minValue = 0L,
                                maxValue = 3_600_000L,
                                modifier = Modifier.weight(1.3f),
                            )
                            NumericFloatField(
                                label = "Tốc độ",
                                value = entry.speedMultiplier,
                                onValueChange = { v ->
                                    val list = draft.entries.toMutableList()
                                    list[index] = entry.copy(speedMultiplier = v)
                                    draft = draft.copy(entries = list)
                                },
                                suffix = "x",
                                minValue = 0.25f,
                                maxValue = 10f,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showPickScriptDialog) {
        AlertDialog(
            onDismissRequest = { showPickScriptDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Chọn kịch bản để nối") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(availableScripts, key = { it.id }) { s ->
                        Surface(
                            onClick = {
                                val next = CombinationEntry(
                                    scriptId = s.id,
                                    scriptName = s.name,
                                    orderIndex = draft.entries.size,
                                    repeatCount = 1,
                                    delayAfterMs = 800L,
                                    speedMultiplier = 1.0f,
                                )
                                draft = draft.copy(entries = draft.entries + next)
                                showPickScriptDialog = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(s.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${s.steps.size} bước · ${s.category}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPickScriptDialog = false }) { Text("Đóng") }
            },
        )
    }
}
