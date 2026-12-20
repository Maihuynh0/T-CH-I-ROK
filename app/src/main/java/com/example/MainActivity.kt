package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesomeMosaic
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ListAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.net.Uri
import android.provider.Settings
import com.example.data.RokEdition
import com.example.data.ScriptMode
import com.example.service.OverlayStateHolder
import com.example.ui.AppScreen
import com.example.ui.MacroViewModel
import com.example.ui.MainTab
import com.example.ui.components.CreateScriptModeDialog
import com.example.ui.components.ImportJsonDialog
import com.example.ui.screens.CombinationEditorScreen
import com.example.ui.screens.CombinationsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MacroCanvasScreen
import com.example.ui.screens.ScriptsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.RokMacroTheme

private data class NavTabItem(
    val tab: MainTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val mainNavItems = listOf(
    NavTabItem(MainTab.HOME, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    NavTabItem(MainTab.SCRIPTS, R.string.nav_scripts, Icons.Filled.ListAlt, Icons.Outlined.ListAlt, "nav_scripts"),
    NavTabItem(
        MainTab.COMBINATIONS,
        R.string.nav_combinations,
        Icons.Filled.AutoAwesomeMosaic,
        Icons.Outlined.AutoAwesomeMosaic,
        "nav_combinations",
    ),
    NavTabItem(MainTab.SETTINGS, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings"),
)

class MainActivity : ComponentActivity() {

    private val viewModel: MacroViewModel by viewModels {
        MacroViewModel.Factory((application as RokMacroApp).repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)
        setContent {
            RokMacroRoot(viewModel = viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == "com.aistudio.rokmacro.ACTION_RUN_MACRO") {
            val id = intent.getLongExtra("script_id", intent.getStringExtra("script_id")?.toLongOrNull() ?: 1L)
            viewModel.handleExternalRunIntent(id)
        }
    }
}

@Composable
fun RokMacroRoot(viewModel: MacroViewModel) {
    val context = LocalContext.current
    val scripts by viewModel.scripts.collectAsStateWithLifecycle()
    val combinations by viewModel.combinations.collectAsStateWithLifecycle()
    val runLogs by viewModel.runLogs.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val editingScript by viewModel.editingScript.collectAsStateWithLifecycle()
    val screenshotUri by viewModel.screenshotUri.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val overlayStatus by OverlayStateHolder.status.collectAsStateWithLifecycle()

    val installedEditions = remember(context) {
        RokEdition.entries.filter { edition ->
            context.packageManager.getLaunchIntentForPackage(edition.packageName) != null
        }.toSet()
    }

    val launchRokEdition: (RokEdition) -> Unit = { edition ->
        val launchIntent = context.packageManager.getLaunchIntentForPackage(edition.packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
        } else {
            val playIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=${edition.packageName}"),
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            runCatching { context.startActivity(playIntent) }
            viewModel.emitMessage("Chưa cài ${edition.shortLabel}, đang mở Google Play...")
        }
    }

    val openAccessibilitySettings: () -> Unit = {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }

    val openOverlaySettings: () -> Unit = {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}"),
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            )
        }
    }

    val launchFloatingBarForScript: (com.example.data.MacroScript, Boolean) -> Unit = { script, autoPlay ->
        val shown = OverlayStateHolder.showOverlayWithScript(script, autoPlay = autoPlay)
        if (shown) {
            viewModel.emitMessage("Đã bật thanh nổi cho ${settings.preferredEdition.shortLabel}!")
            if (settings.autoLaunchGame && settings.preferredEdition in installedEditions) {
                launchRokEdition(settings.preferredEdition)
            }
        } else {
            viewModel.emitMessage("Vui lòng bật Dịch vụ Trợ năng \"RoK Macro Tự động chạm\" trước.")
            openAccessibilitySettings()
        }
    }

    val launchFloatingBarForCombo: (com.example.data.Combination) -> Unit = { combo ->
        val shown = OverlayStateHolder.showOverlayWithCombination(
            combination = combo,
            allScripts = scripts.associateBy { it.id },
            autoPlay = true,
        )
        if (shown) {
            viewModel.emitMessage("Đang chạy chuỗi trên ${settings.preferredEdition.shortLabel}!")
            if (settings.autoLaunchGame && settings.preferredEdition in installedEditions) {
                launchRokEdition(settings.preferredEdition)
            }
        } else {
            viewModel.emitMessage("Vui lòng bật Dịch vụ Trợ năng \"RoK Macro Tự động chạm\" trước.")
            openAccessibilitySettings()
        }
    }

    val launchFloatingBarForRecord: () -> Unit = {
        val shown = OverlayStateHolder.showFloatingBarForRecording()
        if (shown) {
            viewModel.emitMessage("Đã mở thanh nổi ghi không giới hạn! Bấm ● trên game để ghi.")
            if (settings.autoLaunchGame && settings.preferredEdition in installedEditions) {
                launchRokEdition(settings.preferredEdition)
            }
        } else {
            viewModel.emitMessage("Vui lòng bật Dịch vụ Trợ năng \"RoK Macro Tự động chạm\" trước.")
            openAccessibilitySettings()
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showNeedAccessibilityDialog by remember { mutableStateOf(false) }

    val triggerDirectInGameRecord: () -> Unit = {
        if (overlayStatus.isServiceConnected) {
            launchFloatingBarForRecord()
        } else {
            showNeedAccessibilityDialog = true
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.setScreenshotUri(uri)
        }
    }

    val launchPhotoPicker = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    LaunchedEffect(Unit) {
        viewModel.snackbar.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    RokMacroTheme(themeOption = settings.themeOption) {
        when (val screen = currentScreen) {
            is AppScreen.MacroCanvas -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    MacroCanvasScreen(
                        script = editingScript,
                        activeCombination = screen.activeCombination,
                        playbackState = playbackState,
                        settings = settings,
                        screenshotUri = screenshotUri,
                        startInRecordMode = screen.startInRecordMode,
                        autoPlayOnEnter = screen.autoPlayOnEnter,
                        onBack = { viewModel.navigateBack() },
                        onPickScreenshot = launchPhotoPicker,
                        onResetScreenshot = { viewModel.setScreenshotUri(null) },
                        onAddStep = { viewModel.addStepToEditingScript(it) },
                        onUpdateStep = { idx, step -> viewModel.updateStepInEditingScript(idx, step) },
                        onRemoveStep = { viewModel.removeStepFromEditingScript(it) },
                        onMoveStep = { from, to -> viewModel.moveStepInEditingScript(from, to) },
                        onClearSteps = { viewModel.clearEditingSteps() },
                        onUpdateScript = { viewModel.updateEditingScript(it) },
                        onSaveScript = { viewModel.saveEditingScript() },
                        onPlayScript = { viewModel.playbackEngine.playScript(editingScript) },
                        onPlayCombination = { combo ->
                            viewModel.playbackEngine.playCombination(combo, scripts.associateBy { it.id })
                        },
                        onTogglePause = { viewModel.playbackEngine.togglePause() },
                        onStopPlayback = { viewModel.playbackEngine.stop() },
                        onCreateTapStep = { x, y, label -> viewModel.defaultTapStep(x, y, label) },
                        onCreateSwipeStep = { x1, y1, x2, y2, label ->
                            viewModel.defaultSwipeStep(x1, y1, x2, y2, label)
                        },
                        onLaunchOverlay = { launchFloatingBarForScript(editingScript, false) },
                        onNotify = { viewModel.emitMessage(it) },
                    )
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .padding(bottom = 64.dp),
                    )
                }
            }

            is AppScreen.CombinationEditor -> {
                CombinationEditorScreen(
                    initialCombination = screen.combination,
                    availableScripts = scripts,
                    onBack = { viewModel.navigateBack() },
                    onSave = { viewModel.saveCombination(it) },
                )
            }

            AppScreen.MainTabs -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        bottomBar = {
                            if (!useRail) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                ) {
                                    mainNavItems.forEach { item ->
                                        val selected = currentTab == item.tab
                                        val label = stringResource(item.labelRes)
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { viewModel.selectTab(item.tab) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                    contentDescription = label,
                                                )
                                            },
                                            label = { Text(label, maxLines = 1) },
                                            modifier = Modifier.testTag(item.testTag),
                                        )
                                    }
                                }
                            }
                        },
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                        ) {
                            if (useRail) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxHeight(),
                                ) {
                                    mainNavItems.forEach { item ->
                                        val selected = currentTab == item.tab
                                        val label = stringResource(item.labelRes)
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { viewModel.selectTab(item.tab) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                    contentDescription = label,
                                                )
                                            },
                                            label = { Text(label, maxLines = 1) },
                                            modifier = Modifier.testTag(item.testTag),
                                        )
                                    }
                                }
                            }
                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                when (currentTab) {
                                    MainTab.HOME -> HomeScreen(
                                        scripts = scripts,
                                        combinations = combinations,
                                        runLogs = runLogs,
                                        hasCustomScreenshot = screenshotUri != null,
                                        serviceConnected = overlayStatus.isServiceConnected,
                                        preferredEdition = settings.preferredEdition,
                                        installedEditions = installedEditions,
                                        onSelectEdition = { edition ->
                                            viewModel.updateSettings(settings.copy(preferredEdition = edition))
                                        },
                                        onLaunchEdition = { edition ->
                                            if (overlayStatus.isServiceConnected && edition in installedEditions) {
                                                OverlayStateHolder.showFloatingBarForRecording()
                                            }
                                            launchRokEdition(edition)
                                        },
                                        onOpenAccessibilitySettings = openAccessibilitySettings,
                                        onOpenOverlaySettings = openOverlaySettings,
                                        onLaunchFloatingBar = triggerDirectInGameRecord,
                                        onStartRecord = triggerDirectInGameRecord,
                                        onStartManual = { viewModel.openNewScriptCanvas(ScriptMode.MANUAL) },
                                        onOpenCombinations = { viewModel.selectTab(MainTab.COMBINATIONS) },
                                        onRunScript = {
                                            if (overlayStatus.isServiceConnected) {
                                                launchFloatingBarForScript(it, true)
                                            } else {
                                                viewModel.openScriptCanvas(it, autoPlay = true)
                                            }
                                        },
                                        onEditScript = { viewModel.openScriptCanvas(it, autoPlay = false) },
                                        onRunCombination = {
                                            if (overlayStatus.isServiceConnected) {
                                                launchFloatingBarForCombo(it)
                                            } else {
                                                viewModel.openCombinationPlayback(it)
                                            }
                                        },
                                        onPickScreenshot = launchPhotoPicker,
                                        onSeeAllScripts = { viewModel.selectTab(MainTab.SCRIPTS) },
                                    )

                                    MainTab.SCRIPTS -> ScriptsScreen(
                                        scripts = scripts,
                                        onCreateClick = { showCreateDialog = true },
                                        onImportJsonClick = { showImportDialog = true },
                                        onRunScript = {
                                            if (overlayStatus.isServiceConnected) {
                                                launchFloatingBarForScript(it, true)
                                            } else {
                                                viewModel.openScriptCanvas(it, autoPlay = true)
                                            }
                                        },
                                        onEditScript = { viewModel.openScriptCanvas(it, autoPlay = false) },
                                        onDuplicateScript = { viewModel.duplicateScript(it) },
                                        onShareScript = { script ->
                                            val json = viewModel.exportScriptJson(script)
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, "RoK Macro - ${script.name}")
                                                putExtra(Intent.EXTRA_TEXT, json)
                                            }
                                            context.startActivity(Intent.createChooser(sendIntent, "Chia sẻ kịch bản JSON"))
                                        },
                                        onDeleteScript = { viewModel.deleteScript(it) },
                                    )

                                    MainTab.COMBINATIONS -> CombinationsScreen(
                                        combinations = combinations,
                                        onCreateCombination = { viewModel.openNewCombinationEditor() },
                                        onEditCombination = { viewModel.openCombinationEditor(it) },
                                        onRunCombination = {
                                            if (overlayStatus.isServiceConnected) {
                                                launchFloatingBarForCombo(it)
                                            } else {
                                                viewModel.openCombinationPlayback(it)
                                            }
                                        },
                                        onDeleteCombination = { viewModel.deleteCombination(it) },
                                    )

                                    MainTab.SETTINGS -> SettingsScreen(
                                        settings = settings,
                                        runLogs = runLogs,
                                        scripts = scripts,
                                        serviceConnected = overlayStatus.isServiceConnected,
                                        onOpenAccessibilitySettings = openAccessibilitySettings,
                                        onOpenOverlaySettings = openOverlaySettings,
                                        onLaunchFloatingBar = triggerDirectInGameRecord,
                                        onUpdateSettings = { viewModel.updateSettings(it) },
                                        onClearLogs = { viewModel.clearRunLogs() },
                                        onMessage = { viewModel.emitMessage(it) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showCreateDialog) {
            CreateScriptModeDialog(
                onDismiss = { showCreateDialog = false },
                onSelectMode = { mode ->
                    showCreateDialog = false
                    if (mode == ScriptMode.RECORD) {
                        triggerDirectInGameRecord()
                    } else {
                        viewModel.openNewScriptCanvas(mode)
                    }
                },
                onImportJson = {
                    showCreateDialog = false
                    showImportDialog = true
                },
            )
        }

        if (showImportDialog) {
            ImportJsonDialog(
                onDismiss = { showImportDialog = false },
                onImport = { viewModel.importScriptJson(it) },
            )
        }

        if (showNeedAccessibilityDialog) {
            AlertDialog(
                onDismissRequest = { showNeedAccessibilityDialog = false },
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                title = { Text("Bật Trợ năng để ghi trong game") },
                text = {
                    Text(
                        "Để ghi và chạm trực tiếp trên Rise of Kingdoms (không qua màn hình mô phỏng), " +
                            "hãy bật dịch vụ \"RoK Macro Tự động chạm\" trong Cài đặt Trợ năng. " +
                            "Sau khi bật xong, quay lại và bấm Bắt đầu ghi để mở thanh điều khiển nổi."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showNeedAccessibilityDialog = false
                            openAccessibilitySettings()
                        },
                        modifier = Modifier.testTag("dialog_open_accessibility_button"),
                    ) {
                        Text("Mở Trợ năng")
                    }
                },
                dismissButton = {
                    Row {
                        OutlinedButton(
                            onClick = {
                                showNeedAccessibilityDialog = false
                                openOverlaySettings()
                            },
                            modifier = Modifier.padding(end = 6.dp),
                        ) {
                            Text("Quyền nổi")
                        }
                        TextButton(onClick = { showNeedAccessibilityDialog = false }) {
                            Text("Đóng")
                        }
                    }
                },
            )
        }
    }
}
