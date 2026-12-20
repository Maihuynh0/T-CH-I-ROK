package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesomeMosaic
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Launch
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Combination
import com.example.data.MacroScript
import com.example.data.RokEdition
import com.example.data.RunLog
import com.example.data.ScriptMode
import com.example.ui.components.ComplianceInfoCard
import com.example.ui.components.MetricPill
import com.example.ui.components.formatDurationShort
import com.example.ui.theme.RokTheme

@Composable
fun HomeScreen(
    scripts: List<MacroScript>,
    combinations: List<Combination>,
    runLogs: List<RunLog>,
    hasCustomScreenshot: Boolean,
    serviceConnected: Boolean,
    preferredEdition: RokEdition,
    installedEditions: Set<RokEdition>,
    onSelectEdition: (RokEdition) -> Unit,
    onLaunchEdition: (RokEdition) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onLaunchFloatingBar: () -> Unit,
    onStartRecord: () -> Unit,
    onStartManual: () -> Unit,
    onOpenCombinations: () -> Unit,
    onRunScript: (MacroScript) -> Unit,
    onEditScript: (MacroScript) -> Unit,
    onRunCombination: (Combination) -> Unit,
    onPickScreenshot: () -> Unit,
    onSeeAllScripts: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accents = RokTheme.accents
    val presetScripts = scripts.filter { it.mode == ScriptMode.PRESET }.ifEmpty { scripts.take(5) }
    val totalSteps = scripts.sumOf { it.steps.size }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 980.dp)
                .testTag("home_screen"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Brand Header + Hero Banner
            item {
                HeroCommandCard(
                    hasCustomScreenshot = hasCustomScreenshot,
                    serviceConnected = serviceConnected,
                    onStartRecord = onStartRecord,
                    onLaunchFloatingBar = onLaunchFloatingBar,
                    onPickScreenshot = onPickScreenshot,
                )
            }

            // RoK Gamota & RoK International Edition Cards
            item {
                RokEditionsSection(
                    preferredEdition = preferredEdition,
                    installedEditions = installedEditions,
                    onSelectEdition = onSelectEdition,
                    onLaunchEdition = onLaunchEdition,
                )
            }

        // Quick Metrics
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricPill(
                    label = "Kịch bản",
                    value = scripts.size.toString(),
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                MetricPill(
                    label = "Điểm thao tác",
                    value = totalSteps.toString(),
                    accent = accents.swipe,
                    modifier = Modifier.weight(1f),
                )
                MetricPill(
                    label = "Lượt chạy",
                    value = runLogs.size.toString(),
                    accent = accents.running,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 3 Clickmate Modes Section
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Chế độ tự động hóa",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ModeLaunchCard(
                        title = "Ghi trong game",
                        subtitle = "Record · Vô hạn",
                        description = "Ghi trực tiếp trên RoK, không giới hạn thời gian.",
                        icon = Icons.Default.FiberManualRecord,
                        accent = accents.danger,
                        containerColor = accents.dangerContainer.copy(alpha = 0.45f),
                        onClick = onStartRecord,
                        modifier = Modifier.weight(1f),
                        testTag = "home_mode_record_card",
                    )
                    ModeLaunchCard(
                        title = "Đặt thủ công",
                        subtitle = "Manual",
                        description = "Chỉnh từng tọa độ, độ trễ & hành động.",
                        icon = Icons.Default.Tune,
                        accent = accents.swipe,
                        containerColor = accents.swipeContainer.copy(alpha = 0.45f),
                        onClick = onStartManual,
                        modifier = Modifier.weight(1f),
                        testTag = "home_mode_manual_card",
                    )
                }
                WideCombinationCard(
                    comboCount = combinations.size,
                    featuredCombo = combinations.firstOrNull(),
                    onOpenAll = onOpenCombinations,
                    onRunFeatured = { combo -> onRunCombination(combo) },
                )
            }
        }

        // Preset Rise of Kingdoms Macros Carousel
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Kịch bản mẫu Rise of Kingdoms",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Sẵn sàng chỉnh sửa tọa độ theo màn hình của bạn",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(
                        onClick = onSeeAllScripts,
                        modifier = Modifier.testTag("home_see_all_scripts"),
                    ) {
                        Text("Tất cả")
                    }
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp),
                ) {
                    items(presetScripts, key = { it.id }) { script ->
                        PresetQuickCard(
                            script = script,
                            onRun = { onRunScript(script) },
                            onEdit = { onEditScript(script) },
                        )
                    }
                }
            }
        }

        // Real Accessibility Engine Status Card
        item {
            ComplianceInfoCard(
                serviceConnected = serviceConnected,
                onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                onOpenOverlaySettings = onOpenOverlaySettings,
                onLaunchFloatingBar = onLaunchFloatingBar,
            )
        }
    }
    }
}

@Composable
private fun RokEditionsSection(
    preferredEdition: RokEdition,
    installedEditions: Set<RokEdition>,
    onSelectEdition: (RokEdition) -> Unit,
    onLaunchEdition: (RokEdition) -> Unit,
) {
    val accents = RokTheme.accents
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Phiên bản Rise of Kingdoms",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = "Chuẩn ngang",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            RokEdition.entries.forEach { edition ->
                val isSelected = preferredEdition == edition
                val isInstalled = edition in installedEditions
                val accent = if (edition == RokEdition.GAMOTA) MaterialTheme.colorScheme.primary else accents.swipe
                Card(
                    onClick = { onSelectEdition(edition) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("edition_card_${edition.name.lowercase()}"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) {
                            accent.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                    ),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                color = accent.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = edition.regionTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                            Text(
                                text = if (isInstalled) "Đã cài" else "Chưa cài",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isInstalled) accents.running else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = edition.shortLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        Text(
                            text = edition.packageName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        FilledTonalButton(
                            onClick = {
                                onSelectEdition(edition)
                                onLaunchEdition(edition)
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("launch_edition_${edition.name.lowercase()}"),
                        ) {
                            Icon(
                                imageVector = if (isInstalled) Icons.Default.Launch else Icons.Default.Public,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (isInstalled) "Mở game" else "Google Play", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroCommandCard(
    hasCustomScreenshot: Boolean,
    serviceConnected: Boolean,
    onStartRecord: () -> Unit,
    onLaunchFloatingBar: () -> Unit,
    onPickScreenshot: () -> Unit,
) {
    val accents = RokTheme.accents
    Card(
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_rok_hero),
                contentDescription = stringResource(R.string.cd_hero_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            // Rich atmospheric scrim for razor-sharp text legibility
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xCC0D1119),
                                Color(0x990D1119),
                                Color(0xEE0D1119),
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = Color(0xB3101622),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(
                            1.dp,
                            if (serviceConnected) accents.running.copy(alpha = 0.65f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = if (serviceConnected) accents.running else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = if (serviceConnected) "Chạm thật · Ghi vô hạn" else "Cần bật Trợ năng",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFE9FBF1),
                            )
                        }
                    }
                    Surface(
                        color = Color(0xB33B2F12),
                        shape = CircleShape,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "RoK Macro",
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                    )
                    Text(
                        text = "Ghi trực tiếp trong game, thu gọn thanh nổi, mở kho bản lưu và chỉnh thời gian bằng số.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFD6DEEC),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = if (serviceConnected) onLaunchFloatingBar else onStartRecord,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("hero_record_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.FiberManualRecord,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (serviceConnected) "Mở thanh nổi" else "Bắt đầu ghi", fontWeight = FontWeight.Bold)
                        }
                        FilledTonalButton(
                            onClick = onPickScreenshot,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xCC222B3B),
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("hero_pick_screenshot_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (hasCustomScreenshot) "Đổi ảnh" else "Ảnh game")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeLaunchCard(
    title: String,
    subtitle: String,
    description: String,
    icon: ImageVector,
    accent: Color,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String,
) {
    Card(
        onClick = onClick,
        modifier = modifier
            .height(148.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(containerColor, Color.Transparent),
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = accent.copy(alpha = 0.2f),
                    shape = CircleShape,
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun WideCombinationCard(
    comboCount: Int,
    featuredCombo: Combination?,
    onOpenAll: () -> Unit,
    onRunFeatured: (Combination) -> Unit,
) {
    val accents = RokTheme.accents
    Card(
        onClick = onOpenAll,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_mode_combination_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, accents.system.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(accents.systemContainer.copy(alpha = 0.5f), Color.Transparent),
                    )
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                color = accents.system.copy(alpha = 0.2f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(46.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesomeMosaic,
                        contentDescription = null,
                        tint = accents.system,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Chế độ kết hợp",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Surface(
                        color = accents.systemContainer,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = "$comboCount chuỗi",
                            style = MaterialTheme.typography.labelSmall,
                            color = accents.onSystemContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = featuredCombo?.name
                        ?: "Ghép nối nhiều kịch bản thành chu trình tự động hoàn chỉnh.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (featuredCombo != null && featuredCombo.entries.isNotEmpty()) {
                FilledTonalButton(
                    onClick = { onRunFeatured(featuredCombo) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("home_run_featured_combo"),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(2.dp))
                    Text("Chạy")
                }
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = accents.system,
                )
            }
        }
    }
}

@Composable
private fun PresetQuickCard(
    script: MacroScript,
    onRun: () -> Unit,
    onEdit: () -> Unit,
) {
    Card(
        onClick = onEdit,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .width(244.dp)
            .testTag("preset_card_${script.id}"),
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
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = script.category,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Text(
                    text = "${script.steps.size} bước · ${formatDurationShort(script.estimatedSingleRunMs)}",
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
            Text(
                text = script.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.height(32.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onRun,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("preset_run_${script.id}"),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Chạy thử")
                }
                FilledTonalButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.Default.Tune, contentDescription = "Chỉnh sửa", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
