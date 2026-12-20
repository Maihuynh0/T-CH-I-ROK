package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MacroScript
import com.example.data.ScriptMode
import com.example.ui.components.ModePill
import com.example.ui.components.formatDurationShort
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.RokTheme

private enum class ScriptFilter(val label: String) {
    ALL("Tất cả"),
    RECORD("Ghi lại"),
    MANUAL("Thủ công"),
    PRESET("RoK Mẫu"),
}

@Composable
fun ScriptsScreen(
    scripts: List<MacroScript>,
    onCreateClick: () -> Unit,
    onImportJsonClick: () -> Unit,
    onRunScript: (MacroScript) -> Unit,
    onEditScript: (MacroScript) -> Unit,
    onDuplicateScript: (MacroScript) -> Unit,
    onShareScript: (MacroScript) -> Unit,
    onDeleteScript: (MacroScript) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(ScriptFilter.ALL) }
    var pendingDelete by remember { mutableStateOf<MacroScript?>(null) }

    val filteredScripts by remember(scripts, query, filter) {
        derivedStateOf {
            scripts.filter { s ->
                val matchesFilter = when (filter) {
                    ScriptFilter.ALL -> true
                    ScriptFilter.RECORD -> s.mode == ScriptMode.RECORD
                    ScriptFilter.MANUAL -> s.mode == ScriptMode.MANUAL
                    ScriptFilter.PRESET -> s.mode == ScriptMode.PRESET
                }
                val q = query.trim().lowercase()
                val matchesQuery = q.isEmpty() ||
                    s.name.lowercase().contains(q) ||
                    s.category.lowercase().contains(q) ||
                    s.description.lowercase().contains(q)
                matchesFilter && matchesQuery
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_create_script"),
            ) {
                Icon(Icons.Default.Add, contentDescription = "Tạo kịch bản mới")
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Thư viện kịch bản",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = "${scripts.size} kịch bản đã lưu trên thiết bị",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onImportJsonClick,
                    modifier = Modifier.testTag("scripts_import_json_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.FileUpload,
                        contentDescription = stringResource(R.string.action_import_json),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            // Search bar
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Tìm kịch bản theo tên hoặc nhóm...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("scripts_search_input"),
            )

            Spacer(Modifier.height(10.dp))

            // Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(ScriptFilter.entries) { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f.label) },
                        modifier = Modifier.testTag("filter_chip_${f.name.lowercase()}"),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (filteredScripts.isEmpty()) {
                EmptyScriptsState(
                    isFiltered = query.isNotBlank() || filter != ScriptFilter.ALL,
                    onCreateClick = onCreateClick,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(filteredScripts, key = { it.id }) { script ->
                        ScriptListCard(
                            script = script,
                            onRun = { onRunScript(script) },
                            onEdit = { onEditScript(script) },
                            onDuplicate = { onDuplicateScript(script) },
                            onShare = { onShareScript(script) },
                            onDelete = { pendingDelete = script },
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
            title = { Text("Xóa kịch bản?") },
            text = { Text("Bạn có chắc muốn xóa \"${target.name}\"? Thao tác này không thể hoàn tác.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteScript(target)
                        pendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_script"),
                ) {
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
private fun ScriptListCard(
    script: MacroScript,
    onRun: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val accents = RokTheme.accents
    Card(
        onClick = onEdit,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("script_card_${script.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ModePill(mode = script.mode)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = script.category,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                }
                Text(
                    text = formatTimestamp(script.updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = script.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (script.description.isNotBlank()) {
                Text(
                    text = script.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${script.steps.size} bước",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Lặp ${script.loopCount}×",
                    style = MaterialTheme.typography.labelSmall,
                    color = accents.swipe,
                )
                Text(
                    text = "Tốc độ ${String.format("%.2g", script.speedMultiplier)}x",
                    style = MaterialTheme.typography.labelSmall,
                    color = accents.running,
                )
                Text(
                    text = formatDurationShort(script.estimatedSingleRunMs),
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
                    enabled = script.steps.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("run_script_${script.id}"),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Chạy thử")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_script_${script.id}")) {
                        Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.action_edit))
                    }
                    IconButton(onClick = onDuplicate) {
                        Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.action_duplicate))
                    }
                    IconButton(onClick = onShare) {
                        Icon(Icons.Default.Share, contentDescription = stringResource(R.string.action_share_json))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyScriptsState(
    isFiltered: Boolean,
    onCreateClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_scripts),
                contentDescription = stringResource(R.string.cd_empty_scripts),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(220.dp)
                    .height(150.dp)
                    .clip(RoundedCornerShape(18.dp)),
            )
            Text(
                text = if (isFiltered) "Không tìm thấy kịch bản phù hợp" else "Chưa có kịch bản nào",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = if (isFiltered) {
                    "Hãy thử từ khóa khác hoặc đặt lại bộ lọc."
                } else {
                    "Bắt đầu bằng cách ghi thao tác trực tiếp hoặc tự đặt từng điểm chạm trên bản đồ."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (!isFiltered) {
                Button(onClick = onCreateClick, modifier = Modifier.height(48.dp)) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Tạo kịch bản đầu tiên")
                }
            }
        }
    }
}
