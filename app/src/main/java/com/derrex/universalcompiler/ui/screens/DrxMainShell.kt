package com.derrex.universalcompiler.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.derrex.universalcompiler.R
import com.derrex.universalcompiler.data.model.DrxThemeMode
import com.derrex.universalcompiler.data.model.LogSeverity
import com.derrex.universalcompiler.ui.components.AiAssistantContent
import com.derrex.universalcompiler.ui.components.BuildStatusBadge
import com.derrex.universalcompiler.ui.navigation.DrxSection
import com.derrex.universalcompiler.ui.theme.DrxUniversalTheme
import com.derrex.universalcompiler.ui.theme.JetBrainsMonoFontFamily
import com.derrex.universalcompiler.ui.theme.LocalDrxColors
import com.derrex.universalcompiler.ui.viewmodel.DrxWorkspaceViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrxWorkstationRoot(viewModel: DrxWorkspaceViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()

    DrxUniversalTheme(
        themeMode = settings.themeMode,
        customAccentColor = androidx.compose.ui.graphics.Color(settings.customAccentHex)
    ) {
        val c = LocalDrxColors.current
        val context = LocalContext.current
        var currentSection by remember { mutableStateOf(DrxSection.DASHBOARD) }
        var showCreateProjectOnProjects by remember { mutableStateOf(false) }
        var showCommandPalette by remember { mutableStateOf(false) }
        var showAiSheet by remember { mutableStateOf(false) }
        var showProjectSwitcher by remember { mutableStateOf(false) }
        var showNotificationsMenu by remember { mutableStateOf(false) }
        var showAccountMenu by remember { mutableStateOf(false) }

        val drawerState = rememberDrawerState(DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        val snackbarHostState = remember { SnackbarHostState() }

        LaunchedEffect(uiState.toastMessage) {
            val msg = uiState.toastMessage
            if (msg != null) {
                snackbarHostState.showSnackbar(msg)
                viewModel.clearToast()
            }
        }

        LaunchedEffect(uiState.pendingNavigationRoute) {
            val targetRoute = uiState.pendingNavigationRoute
            if (targetRoute != null) {
                DrxSection.entries.firstOrNull { it.route == targetRoute }?.let { currentSection = it }
                viewModel.consumePendingNavigation()
            }
        }

        if (currentSection != DrxSection.DASHBOARD) {
            BackHandler {
                currentSection = DrxSection.DASHBOARD
            }
        }

        val alerts = remember(uiState.diagnostics, uiState.backendConnected, uiState.storageStats) {
            buildList {
                if (!uiState.backendConnected) add("Build Worker disconnected — local analysis & AI ready")
                if (uiState.diagnostics.isNotEmpty()) add("${uiState.diagnostics.size} code diagnostic(s) in active project")
                if (uiState.storageStats?.isSafActive != true) add("SAF external link optional — using app storage")
            }
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = c.bgSurface,
                    drawerContentColor = c.textPrimary
                ) {
                    Column(
                        modifier = Modifier
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_drx_foreground_1796784618887),
                                contentDescription = "DRX Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("DRX UNIVERSAL", color = c.accent, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text("v2.0.0 • DerreX", color = c.textSecondary, fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            items(DrxSection.entries) { sec ->
                                NavigationDrawerItem(
                                    icon = { Icon(sec.icon, contentDescription = sec.title) },
                                    label = { Text(sec.title, fontSize = 13.sp) },
                                    selected = currentSection == sec,
                                    onClick = {
                                        currentSection = sec
                                        scope.launch { drawerState.close() }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(c.bgDeep)
                    .onPreviewKeyEvent { evt ->
                        if (evt.type == KeyEventType.KeyDown && evt.isCtrlPressed && evt.isShiftPressed && evt.key == Key.P) {
                            showCommandPalette = true
                            true
                        } else false
                    }
            ) {
                val isWide = maxWidth >= 720.dp

                Scaffold(
                    containerColor = c.bgDeep,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(c.bgSurface)
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .border(1.dp, c.borderSubtle)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("topbar_menu_btn")
                                ) {
                                    Icon(Icons.Filled.Menu, contentDescription = "Open Workstation Drawer", tint = c.textPrimary)
                                }
                                Image(
                                    painter = painterResource(id = R.drawable.ic_drx_foreground_1796784618887),
                                    contentDescription = "DRX Workstation",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .clickable { currentSection = DrxSection.DASHBOARD }
                                )
                                Spacer(Modifier.width(8.dp))
                                Box {
                                    Column(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { showProjectSwitcher = true }
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = currentSection.title,
                                            color = c.textPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = uiState.activeProject?.name ?: "Select Project",
                                                color = c.accent,
                                                fontSize = 11.sp,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Switch Project", tint = c.accent, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = showProjectSwitcher,
                                        onDismissRequest = { showProjectSwitcher = false }
                                    ) {
                                        uiState.projects.forEach { proj ->
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text(proj.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                                        Text(proj.type.displayName, fontSize = 11.sp, color = c.textSecondary)
                                                    }
                                                },
                                                onClick = {
                                                    showProjectSwitcher = false
                                                    viewModel.openProject(proj)
                                                }
                                            )
                                        }
                                        HorizontalDivider()
                                        DropdownMenuItem(
                                            text = { Text("+ Create New Project", color = c.accent, fontWeight = FontWeight.Bold) },
                                            onClick = {
                                                showProjectSwitcher = false
                                                showCreateProjectOnProjects = true
                                                currentSection = DrxSection.PROJECTS
                                            }
                                        )
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (isWide) {
                                    BuildStatusBadge(uiState.activeBuildStatus)
                                    Spacer(Modifier.width(4.dp))
                                }
                                IconButton(
                                    onClick = { showCommandPalette = true },
                                    modifier = Modifier.testTag("topbar_command_palette_btn")
                                ) {
                                    Icon(Icons.Filled.Search, contentDescription = "Command Palette", tint = c.textPrimary)
                                }
                                IconButton(
                                    onClick = { showAiSheet = true },
                                    modifier = Modifier.testTag("topbar_ai_btn")
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = "AI Build Assistant", tint = c.accent)
                                }
                                Box {
                                    IconButton(
                                        onClick = { showNotificationsMenu = true },
                                        modifier = Modifier.testTag("topbar_notifications_btn")
                                    ) {
                                        BadgedBox(
                                            badge = {
                                                if (alerts.isNotEmpty()) {
                                                    Badge { Text("${alerts.size}") }
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Filled.Notifications, contentDescription = "Notifications", tint = c.textPrimary)
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = showNotificationsMenu,
                                        onDismissRequest = { showNotificationsMenu = false }
                                    ) {
                                        if (alerts.isEmpty()) {
                                            DropdownMenuItem(
                                                text = { Text("All systems nominal", fontSize = 12.sp) },
                                                onClick = { showNotificationsMenu = false }
                                            )
                                        } else {
                                            alerts.forEach { msg ->
                                                DropdownMenuItem(
                                                    text = { Text(msg, fontSize = 12.sp) },
                                                    onClick = {
                                                        showNotificationsMenu = false
                                                        currentSection = if (msg.contains("Worker")) DrxSection.BACKEND_DIAGNOSTICS else DrxSection.BUILD_CENTER
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                                Box {
                                    IconButton(
                                        onClick = { showAccountMenu = true },
                                        modifier = Modifier.testTag("topbar_account_btn")
                                    ) {
                                        Icon(Icons.Filled.AccountCircle, contentDescription = "Developer Profile & Themes", tint = c.textSecondary)
                                    }
                                    DropdownMenu(
                                        expanded = showAccountMenu,
                                        onDismissRequest = { showAccountMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(uiState.signedInName.ifBlank { "DerreX" }, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                    Text(uiState.signedInEmail.ifBlank { "DRX Cloud v3.0.0" }, fontSize = 11.sp, color = c.textSecondary)
                                                }
                                            },
                                            onClick = { showAccountMenu = false }
                                        )
                                        HorizontalDivider()
                                        DrxThemeMode.entries.forEach { mode ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = if (settings.themeMode == mode) "✓ ${mode.label}" else mode.label,
                                                        fontSize = 12.sp
                                                    )
                                                },
                                                onClick = {
                                                    viewModel.setThemeMode(mode)
                                                    showAccountMenu = false
                                                }
                                            )
                                        }
                                        HorizontalDivider()
                                        DropdownMenuItem(
                                            text = { Text("Backend Diagnostics", color = c.info, fontSize = 12.sp) },
                                            onClick = {
                                                showAccountMenu = false
                                                currentSection = DrxSection.BACKEND_DIAGNOSTICS
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Open Settings", color = c.accent, fontSize = 12.sp) },
                                            onClick = {
                                                showAccountMenu = false
                                                currentSection = DrxSection.SETTINGS
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Sign Out", color = c.error, fontSize = 12.sp) },
                                            onClick = {
                                                showAccountMenu = false
                                                scope.launch { signOutDrxAccount(context) }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    },
                    bottomBar = {
                        if (!isWide) {
                            NavigationBar(
                                containerColor = c.bgSurface,
                                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                            ) {
                                DrxSection.entries.filter { it.showInBottomBar }.forEach { sec ->
                                    NavigationBarItem(
                                        selected = currentSection == sec,
                                        onClick = { currentSection = sec },
                                        icon = { Icon(sec.icon, contentDescription = sec.shortTitle) },
                                        label = { Text(sec.shortTitle, fontSize = 10.sp, maxLines = 1) }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (isWide) {
                            NavigationRail(
                                containerColor = c.bgSurface,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                DrxSection.entries.filter { it.showInBottomBar || it == DrxSection.ARDUINO_STUDIO || it == DrxSection.WEBSITE_STUDIO || it == DrxSection.STORAGE_MANAGER }.forEach { sec ->
                                    NavigationRailItem(
                                        selected = currentSection == sec,
                                        onClick = { currentSection = sec },
                                        icon = { Icon(sec.icon, contentDescription = sec.shortTitle) },
                                        label = { Text(sec.shortTitle, fontSize = 10.sp) }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            Crossfade(targetState = currentSection, label = "section_transition") { sec ->
                                when (sec) {
                                    DrxSection.DASHBOARD -> DashboardScreen(
                                        uiState = uiState,
                                        onNavigate = { currentSection = it },
                                        onOpenProject = { viewModel.openProject(it) },
                                        onNewProjectClick = {
                                            showCreateProjectOnProjects = true
                                            currentSection = DrxSection.PROJECTS
                                        },
                                        onQuickCreatePreset = { name, type ->
                                            viewModel.createNewProject(name, type, "com.derrex.app")
                                        },
                                        onOpenAiAssistant = { showAiSheet = true }
                                    )

                                    DrxSection.PROJECTS -> ProjectsScreen(
                                        uiState = uiState,
                                        showCreateDialogInitially = showCreateProjectOnProjects,
                                        onDismissInitialDialog = { showCreateProjectOnProjects = false },
                                        onCreateProject = { n, t, p -> viewModel.createNewProject(n, t, p) },
                                        onOpenProject = {
                                            viewModel.openProject(it)
                                            currentSection = DrxSection.CODE_EDITOR
                                        },
                                        onRenameProject = { p, n -> viewModel.renameProject(p, n) },
                                        onDuplicateProject = { viewModel.duplicateProject(it) },
                                        onDeleteProject = { viewModel.deleteProject(it) },
                                        onImportZip = { u, n, t -> viewModel.importZipProject(u, n, t) },
                                        onExportZipToUri = { _, u -> viewModel.exportActiveProjectToUri(u) },
                                        onExportToExportsDir = { viewModel.exportActiveProjectToExportsDir() },
                                        onGitCommit = { viewModel.commitGitSnapshot(it) },
                                        onGitSwitchBranch = { viewModel.switchGitBranch(it) }
                                    )

                                    DrxSection.CODE_EDITOR -> CodeEditorScreen(
                                        uiState = uiState,
                                        editorFontSizeSp = settings.editorFontSizeSp,
                                        wordWrap = settings.wordWrap,
                                        showMinimap = settings.showMinimap,
                                        onSelectTab = { viewModel.selectTab(it) },
                                        onCloseTab = { viewModel.closeTab(it) },
                                        onOpenFile = { path, line -> viewModel.openFileInEditor(path, line) },
                                        onUpdateContent = { viewModel.updateActiveTabContent(it) },
                                        onSaveFile = { viewModel.saveActiveFile() },
                                        onCreateFile = { viewModel.createNewFileInActiveProject(it) },
                                        onDeleteFile = { viewModel.deleteFileInActiveProject(it) },
                                        onImportFile = { u, n -> viewModel.importFileIntoActiveProject(u, n) },
                                        onSearchProject = { q -> viewModel.searchActiveProjectFiles(q) },
                                        onExecuteCommand = { viewModel.executeConsoleCommand(it) },
                                        onToggleWordWrap = { viewModel.setWordWrap(!settings.wordWrap) },
                                        onChangeFontSize = { viewModel.setEditorFontSize(it) },
                                        onTriggerBuild = {
                                            viewModel.triggerRealBuild()
                                            currentSection = DrxSection.BUILD_CENTER
                                        },
                                        onAskAiFix = {
                                            showAiSheet = true
                                            viewModel.askAiToAnalyzeActiveContext()
                                        },
                                        onConsumeLineJump = { viewModel.consumeLineJump() }
                                    )

                                    DrxSection.ARDUINO_STUDIO -> {
                                        val activeSketchBytes = uiState.openTabs
                                            .firstOrNull { it.relativePath.endsWith(".ino") }?.content?.length ?: 640
                                        ArduinoStudioScreen(
                                            sim = uiState.arduinoSim,
                                            activeSketchBytes = activeSketchBytes,
                                            onSelectBoard = { viewModel.selectArduinoBoard(it) },
                                            onSetBaud = { viewModel.setArduinoBaud(it) },
                                            onToggleSimulation = { viewModel.toggleArduinoSimulation() },
                                            onSetPotentiometer = { viewModel.setSimPotentiometer(it) },
                                            onSetButtonPressed = { viewModel.setSimButtonPressed(it) },
                                            onSetDhtSensor = { t, h -> viewModel.setSimDhtSensor(t, h) },
                                            onSendSerial = { viewModel.sendSerialInput(it) },
                                            onClearSerial = { viewModel.clearArduinoSerial() },
                                            onSaveSerialLog = { viewModel.saveArduinoSerialLog() },
                                            onTogglePlotterPaused = { viewModel.toggleArduinoPlotterPaused() },
                                            onClearPlotter = { viewModel.clearArduinoPlotter() },
                                            onInstallLibrary = { viewModel.installArduinoLibrary(it) },
                                            onVerifyCompile = { fqbn ->
                                                viewModel.triggerRealBuild(compilerOverride = "arduino-cli", fqbn = fqbn)
                                                currentSection = DrxSection.BUILD_CENTER
                                            }
                                        )
                                    }

                                    DrxSection.WEBSITE_STUDIO -> WebsiteStudioScreen(
                                        uiState = uiState,
                                        combinedHtml = viewModel.buildCombinedWebsiteHtml(),
                                        onAddBlock = { viewModel.addWebBlock(it) },
                                        onUpdateBlock = { viewModel.updateWebBlock(it) },
                                        onDuplicateBlock = { viewModel.duplicateWebBlock(it) },
                                        onRemoveBlock = { viewModel.removeWebBlock(it) },
                                        onMoveBlock = { id, d -> viewModel.moveWebBlock(id, d) },
                                        onApplyTemplate = { viewModel.applyWebsiteTemplate(it) },
                                        onSetViewport = { viewModel.setWebViewport(it) },
                                        onRefreshPreview = { viewModel.refreshWebPreview() },
                                        onWebConsoleMessage = { viewModel.recordWebConsoleMessage(it) },
                                        onClearWebConsole = { viewModel.clearWebConsoleLogs() },
                                        onExportSingleHtml = { viewModel.exportWebsiteSingleHtml() },
                                        onExportProject = { viewModel.exportActiveProjectToExportsDir() },
                                        onDeployBundle = { viewModel.deployWebsiteToEndpoint(it) },
                                        onOpenCodeEditor = { currentSection = DrxSection.CODE_EDITOR }
                                    )

                                    DrxSection.BUILD_CENTER,
                                    DrxSection.NATIVE_COMPILER,
                                    DrxSection.PAWN_COMPILER,
                                    DrxSection.ANDROID_BUILDER -> CompilerCenterScreen(
                                        section = sec,
                                        uiState = uiState,
                                        onUpdateBuildConfig = { viewModel.updateActiveBuildConfig(it) },
                                        onStartBuild = { comp, fmt -> viewModel.triggerRealBuild(comp, fmt) },
                                        onCancelBuild = { viewModel.cancelActiveBuild() },
                                        onDownloadBuildRecord = { viewModel.downloadBuildRecordArtifact(it) },
                                        onRenameArtifact = { f, name -> viewModel.renameBuildArtifact(f, name) },
                                        onDeleteArtifact = { viewModel.deleteBuildArtifact(it) },
                                        onShowToast = { viewModel.showToast(it) },
                                        onNavigateToToolchains = { currentSection = DrxSection.BACKEND_DIAGNOSTICS },
                                        onOpenFileAtLine = { path, line ->
                                            viewModel.openFileInEditor(path, line)
                                            currentSection = DrxSection.CODE_EDITOR
                                        },
                                        onAskAiAnalyze = {
                                            showAiSheet = true
                                            viewModel.askAiToAnalyzeActiveContext()
                                        }
                                    )

                                    DrxSection.CONSOLE -> ConsoleScreen(
                                        uiState = uiState,
                                        onExecuteCommand = { viewModel.executeConsoleCommand(it) },
                                        onClearConsole = { viewModel.clearConsoleLogs() },
                                        onExportLogs = { viewModel.exportConsoleLogsToStorage() },
                                        onJumpToFileLine = { path, line ->
                                            viewModel.openFileInEditor(path, line)
                                            currentSection = DrxSection.CODE_EDITOR
                                        },
                                        onShowToast = { viewModel.showToast(it) }
                                    )

                                    DrxSection.STORAGE_MANAGER -> StorageManagerScreen(
                                        uiState = uiState,
                                        onLinkSafUri = { viewModel.linkSafDirectory(it) },
                                        onRefreshStats = { viewModel.refreshStorageStats() },
                                        onCreateBackup = { viewModel.createBackup() },
                                        onRestoreBackup = { viewModel.restoreBackup(it) },
                                        onClearCache = { viewModel.clearCacheOnly() }
                                    )

                                    DrxSection.TOOLCHAINS -> ToolchainManagerScreen(
                                        uiState = uiState,
                                        backendUrl = settings.backendUrl,
                                        onSaveBackendUrl = { viewModel.setBackendUrl(it) },
                                        onRefreshToolchains = { viewModel.refreshToolchains() },
                                        onExportWorkerKit = { viewModel.exportBuildWorkerKit() }
                                    )

                                    DrxSection.BACKEND_DIAGNOSTICS -> BackendDiagnosticsScreen(
                                        uiState = uiState,
                                        backendUrl = settings.backendUrl,
                                        onSaveBackendUrl = { viewModel.setBackendUrl(it) },
                                        onRunDiagnostics = { viewModel.runBackendDiagnostics(it) },
                                        onExportWorkerKit = { viewModel.exportBuildWorkerKit() }
                                    )

                                    DrxSection.EXTENSIONS -> ExtensionsScreen(
                                        extensions = viewModel.catalogExtensions(settings),
                                        onInstallOrRemove = { id, inst -> viewModel.toggleExtensionInstalled(id, inst) },
                                        onToggleEnabled = { id, en -> viewModel.toggleExtensionEnabled(id, en) }
                                    )

                                    DrxSection.SETTINGS -> SettingsScreen(
                                        settings = settings,
                                        onSetThemeMode = { viewModel.setThemeMode(it) },
                                        onSetCustomAccent = { viewModel.setCustomAccent(it) },
                                        onSetBackendUrl = { viewModel.setBackendUrl(it) },
                                        onSetWordWrap = { viewModel.setWordWrap(it) },
                                        onSetShowMinimap = { viewModel.setShowMinimap(it) },
                                        onSetGitAuthor = { viewModel.setGitAuthor(it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Global Command Palette (Ctrl + Shift + P or Top Bar Search icon)
        if (showCommandPalette) {
            CommandPaletteDialog(
                onDismiss = { showCommandPalette = false },
                onAction = { action ->
                    showCommandPalette = false
                    when (action) {
                        "New Project" -> {
                            showCreateProjectOnProjects = true
                            currentSection = DrxSection.PROJECTS
                        }
                        "Build Active Project" -> {
                            viewModel.triggerRealBuild()
                            currentSection = DrxSection.BUILD_CENTER
                        }
                        "Open AI Build Assistant" -> showAiSheet = true
                        "Probe Toolchains" -> {
                            viewModel.refreshToolchains()
                            currentSection = DrxSection.TOOLCHAINS
                        }
                        "Run Backend Diagnostics" -> {
                            viewModel.runBackendDiagnostics("all")
                            currentSection = DrxSection.BACKEND_DIAGNOSTICS
                        }
                        else -> {
                            DrxSection.entries.firstOrNull { it.title == action }?.let { currentSection = it }
                        }
                    }
                }
            )
        }

        // Gemini AI Build Assistant Sheet
        if (showAiSheet) {
            ModalBottomSheet(
                onDismissRequest = { showAiSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = c.bgDeep
            ) {
                AiAssistantContent(
                    messages = uiState.aiMessages,
                    streamingText = uiState.aiStreamingText,
                    isBusy = uiState.aiBusy,
                    highThinking = uiState.aiHighThinking,
                    onToggleHighThinking = { viewModel.toggleAiHighThinking(it) },
                    onSendMessage = { viewModel.sendAiMessage(it) },
                    onAnalyzeActive = { viewModel.askAiToAnalyzeActiveContext() },
                    onClearChat = { viewModel.clearAiConversation() },
                    onClose = { showAiSheet = false }
                )
            }
        }
    }
}

@Composable
private fun CommandPaletteDialog(
    onDismiss: () -> Unit,
    onAction: (String) -> Unit
) {
    val c = LocalDrxColors.current
    var query by remember { mutableStateOf("") }
    val allActions = remember {
        listOf(
            "New Project",
            "Build Active Project",
            "Open AI Build Assistant",
            "Probe Toolchains",
            "Run Backend Diagnostics"
        ) + DrxSection.entries.map { it.title }
    }
    val matches = remember(query) {
        if (query.isBlank()) allActions
        else allActions.filter { it.contains(query, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Command Palette (Ctrl+Shift+P)", fontSize = 15.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Type command or module...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("command_palette_input")
                )
                LazyColumn(modifier = Modifier.height(240.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(matches) { item ->
                        Text(
                            text = item,
                            color = c.textPrimary,
                            fontSize = 13.sp,
                            fontFamily = JetBrainsMonoFontFamily,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onAction(item) }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
