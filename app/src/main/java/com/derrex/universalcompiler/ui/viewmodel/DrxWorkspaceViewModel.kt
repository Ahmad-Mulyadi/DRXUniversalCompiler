package com.derrex.universalcompiler.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.derrex.universalcompiler.data.ai.FirebaseAiService
import com.derrex.universalcompiler.data.firebase.DrxFirestoreRepository
import com.derrex.universalcompiler.data.model.AiChatMessage
import com.derrex.universalcompiler.data.model.ArduinoBoardProfile
import com.derrex.universalcompiler.data.model.BackendDiagnosticsReport
import com.derrex.universalcompiler.data.model.BuildPipelineStage
import com.derrex.universalcompiler.data.model.BuildRecord
import com.derrex.universalcompiler.data.model.BuildStatus
import com.derrex.universalcompiler.data.model.ServiceHealthItem
import com.derrex.universalcompiler.data.model.BuildType
import com.derrex.universalcompiler.data.model.ConsoleLogEntry
import com.derrex.universalcompiler.data.model.DiagnosticIssue
import com.derrex.universalcompiler.data.model.DrxProject
import com.derrex.universalcompiler.data.model.DrxThemeMode
import com.derrex.universalcompiler.data.model.ExtensionPlugin
import com.derrex.universalcompiler.data.model.GitCommitEntry
import com.derrex.universalcompiler.data.model.LanguageProfile
import com.derrex.universalcompiler.data.model.LogSeverity
import com.derrex.universalcompiler.data.model.OutputFormat
import com.derrex.universalcompiler.data.model.ProjectBuildConfig
import com.derrex.universalcompiler.data.model.ProjectFileNode
import com.derrex.universalcompiler.data.model.ProjectType
import com.derrex.universalcompiler.data.model.StorageStats
import com.derrex.universalcompiler.data.model.TargetArchitecture
import com.derrex.universalcompiler.data.model.ToolchainInfo
import com.derrex.universalcompiler.data.model.WebBlockElement
import com.derrex.universalcompiler.data.model.WebBlockType
import com.derrex.universalcompiler.data.network.BuildBackendClient
import com.derrex.universalcompiler.data.preferences.UserPreferencesRepository
import com.derrex.universalcompiler.data.preferences.UserSettings
import com.derrex.universalcompiler.data.storage.DrxStorageManager
import com.google.firebase.Firebase
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class EditorTab(
    val relativePath: String,
    val fileName: String,
    val content: String,
    val originalContent: String,
    val language: LanguageProfile
) {
    val isModified: Boolean get() = content != originalContent
}

data class ArduinoSimState(
    val selectedBoard: ArduinoBoardProfile = ArduinoBoardProfile.UNO,
    val baudRate: Int = 115200,
    val selectedPort: String = "SIM-USB0 (Virtual)",
    val simulationRunning: Boolean = false,
    val led13On: Boolean = false,
    val buttonPressed: Boolean = false,
    val potentiometerValue: Int = 512,
    val servoAngle: Int = 90,
    val buzzerActive: Boolean = false,
    val dhtTempC: Float = 26.4f,
    val dhtHumidityPct: Int = 58,
    val plotterPaused: Boolean = false,
    val installedLibraries: List<String> = listOf("Servo (1.2.1)", "LiquidCrystal_I2C (1.1.4)", "DHT_Sensor (1.4.6)", "WiFi (2.0.0)"),
    val lcdLine1: String = "DRX ARDUINO SIM",
    val lcdLine2: String = "SIMULATION MODE",
    val serialLines: List<String> = listOf("[SIMULATION MODE] Virtual serial monitor ready at 115200 baud."),
    val plotterSeriesA: List<Float> = listOf(0.2f, 0.45f, 0.7f, 0.5f, 0.3f, 0.65f, 0.8f),
    val plotterSeriesB: List<Float> = listOf(0.5f, 0.4f, 0.35f, 0.6f, 0.75f, 0.5f, 0.4f)
)

data class DrxWorkspaceUiState(
    val isLoading: Boolean = true,
    val projects: List<DrxProject> = emptyList(),
    val activeProject: DrxProject? = null,
    val projectFiles: List<ProjectFileNode> = emptyList(),
    val openTabs: List<EditorTab> = emptyList(),
    val activeTabPath: String? = null,
    val diagnostics: List<DiagnosticIssue> = emptyList(),
    val toolchains: List<ToolchainInfo> = emptyList(),
    val backendConnected: Boolean = false,
    val firestoreSynced: Boolean = false,
    val signedInName: String = "Developer",
    val signedInEmail: String = "",
    val diagnosticsBusy: Boolean = false,
    val diagnosticsReport: BackendDiagnosticsReport = BackendDiagnosticsReport(),
    val cloudBuildHistory: List<BuildRecord> = emptyList(),
    val activeBuildStatus: BuildStatus = BuildStatus.IDLE,
    val activeBuildStage: BuildPipelineStage = BuildPipelineStage.CHECKING_PROJECT,
    val activeBuildJobId: String? = null,
    val activeBuildDurationMs: Long = 0L,
    val buildArtifacts: List<File> = emptyList(),
    val backups: List<File> = emptyList(),
    val storageStats: StorageStats? = null,
    val consoleLogs: List<ConsoleLogEntry> = emptyList(),
    val commandHistory: List<String> = emptyList(),
    val arduinoSim: ArduinoSimState = ArduinoSimState(),
    val webBlocks: List<WebBlockElement> = defaultWebBlocks(),
    val webViewport: String = "Mobile",
    val webRefreshCounter: Int = 0,
    val webConsoleLogs: List<String> = emptyList(),
    val webDeployStatus: String = "Not deployed (Local preview only)",
    val aiMessages: List<AiChatMessage> = listOf(
        AiChatMessage(
            isUser = false,
            text = "DRX AI Build Assistant ready. I can analyze compiler errors, review C++/JNI/Pawn/Kotlin/Arduino code, or help configure your Linux/Docker DRX Build Worker. Toggle High Thinking for deep reasoning with Gemini 4 Carbon.",
            modelUsed = "DRX System"
        )
    ),
    val aiStreamingText: String = "",
    val aiBusy: Boolean = false,
    val aiHighThinking: Boolean = false,
    val toastMessage: String? = null,
    val pendingEditorLineJump: Int? = null,
    val pendingNavigationRoute: String? = null
)

private fun defaultWebBlocks(): List<WebBlockElement> = listOf(
    WebBlockElement(type = WebBlockType.NAVBAR, text = "DRX Studio", subText = "Features | Docs | Deploy", backgroundColorHex = "#151324", textColorHex = "#8B5CF6"),
    WebBlockElement(type = WebBlockType.HEADING, text = "Build Faster with DRX", fontSizePx = 28, backgroundColorHex = "#09080F"),
    WebBlockElement(type = WebBlockType.PARAGRAPH, text = "Crafted in DRX Website Studio with synchronized visual blocks and live HTML/CSS/JS preview.", backgroundColorHex = "#09080F", textColorHex = "#A7A4BE"),
    WebBlockElement(type = WebBlockType.BUTTON, text = "Run Action", backgroundColorHex = "#8B5CF6", textColorHex = "#FFFFFF", borderRadiusPx = 10)
)

class DrxWorkspaceViewModel(
    application: Application,
    private val firestoreRepo: DrxFirestoreRepository,
    private val currentUserId: String
) : AndroidViewModel(application) {

    val storageManager = DrxStorageManager(application)
    private val prefsRepo = UserPreferencesRepository(application)
    private val backendClient = BuildBackendClient()
    private val aiService = FirebaseAiService()

    val userSettings: StateFlow<UserSettings> = prefsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    private val _uiState = MutableStateFlow(
        DrxWorkspaceUiState(
            toolchains = backendClient.defaultOfflineToolchains(),
            signedInName = Firebase.auth.currentUser?.displayName ?: "DerreX",
            signedInEmail = Firebase.auth.currentUser?.email ?: ""
        )
    )
    val uiState: StateFlow<DrxWorkspaceUiState> = _uiState.asStateFlow()

    private val aiHistory = mutableListOf<Content>()
    private var simTickerJob: Job? = null
    private var buildPollingJob: Job? = null
    private var activeLogSocket: okhttp3.WebSocket? = null

    init {
        initializeWorkspace()
        observeCloudSync()
    }

    private suspend fun getFirebaseIdToken(): String? = runCatching {
        Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
    }.getOrNull()

    private fun observeCloudSync() {
        viewModelScope.launch {
            try {
                firestoreRepo.observeBuildHistory(currentUserId).collect { docs ->
                    val records = docs.map { DrxFirestoreRepository.toBuildRecord(it) }
                    _uiState.update { state ->
                        val updatedProjects = state.projects.map { proj ->
                            val cloudForProj = records.filter { it.projectId == proj.id }
                            if (cloudForProj.isEmpty()) proj
                            else {
                                val merged = (cloudForProj + proj.buildHistory)
                                    .distinctBy { it.id }
                                    .sortedByDescending { it.buildDate }
                                    .take(50)
                                proj.copy(
                                    buildHistory = merged,
                                    lastBuildStatus = merged.firstOrNull()?.status ?: proj.lastBuildStatus
                                )
                            }
                        }
                        val updatedActive = state.activeProject?.let { act ->
                            updatedProjects.firstOrNull { it.id == act.id } ?: act
                        }
                        state.copy(
                            firestoreSynced = true,
                            cloudBuildHistory = records,
                            projects = updatedProjects,
                            activeProject = updatedActive
                        )
                    }
                }
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                val fsErr = (e as? FirebaseFirestoreException) ?: (e.cause as? FirebaseFirestoreException)
                appendConsole("DRX-FIRESTORE", LogSeverity.ERROR, "Cloud build history sync error (${fsErr?.code ?: "ERR"}): ${e.message}")
            }
        }

        viewModelScope.launch {
            try {
                firestoreRepo.observeProjects(currentUserId).collect { cloudProjects ->
                    _uiState.update { it.copy(firestoreSynced = true) }
                    val localIds = _uiState.value.projects.map { it.id }.toSet()
                    val remoteOnly = cloudProjects.filter { it.id !in localIds }
                    if (remoteOnly.isNotEmpty()) {
                        appendConsole("DRX-FIRESTORE", LogSeverity.INFO, "Synced ${cloudProjects.size} project metadata record(s) from Firestore.")
                    }
                }
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                val fsErr = (e as? FirebaseFirestoreException) ?: (e.cause as? FirebaseFirestoreException)
                appendConsole("DRX-FIRESTORE", LogSeverity.ERROR, "Cloud project sync error (${fsErr?.code ?: "ERR"}): ${e.message}")
            }
        }

        viewModelScope.launch {
            try {
                firestoreRepo.observePreferences(currentUserId).collect { remotePrefs ->
                    if (remotePrefs != null && remotePrefs.backendUrl.isNotBlank() && userSettings.value.backendUrl.isBlank()) {
                        prefsRepo.setBackendUrl(remotePrefs.backendUrl)
                        refreshToolchains(remotePrefs.backendUrl)
                    }
                }
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                Log.w("DrxWorkspaceVM", "Preferences sync listener ended: ${e.message}")
            }
        }
    }

    private fun nowTime(): String = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())

    fun appendConsole(tag: String, severity: LogSeverity, message: String, fileRef: String? = null, line: Int? = null) {
        val entry = ConsoleLogEntry(
            timestamp = nowTime(),
            tag = tag,
            severity = severity,
            message = message,
            fileRef = fileRef,
            lineNumber = line
        )
        _uiState.update { state ->
            state.copy(consoleLogs = (state.consoleLogs + entry).takeLast(400))
        }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
    }

    private fun initializeWorkspace() {
        viewModelScope.launch {
            val settings = prefsRepo.settingsFlow.first()
            appendConsole("DRX-SYSTEM", LogSeverity.INFO, "Initializing DRX UNIVERSAL COMPILER v3.0.0 workspace for ${Firebase.auth.currentUser?.email ?: currentUserId}...")
            val safUri = settings.safTreeUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
            val verified = storageManager.ensureInitialized(safUri)
            appendConsole(
                "DRX-STORAGE",
                if (verified) LogSeverity.SUCCESS else LogSeverity.WARN,
                "DRXUniversal filesystem initialized at ${storageManager.appRootDir.absolutePath}"
            )
            val projects = storageManager.seedStarterProjectsIfEmpty()
            projects.forEach { proj ->
                firestoreRepo.upsertProject(proj)
            }
            val firstProject = projects.firstOrNull()
            val stats = storageManager.computeStorageStats(settings.safTreeUri)
            val artifacts = storageManager.listBuildArtifacts()
            val backups = storageManager.listBackups()

            _uiState.update {
                it.copy(
                    isLoading = false,
                    projects = projects,
                    storageStats = stats,
                    buildArtifacts = artifacts,
                    backups = backups,
                    aiHighThinking = settings.highThinkingDefault
                )
            }

            if (firstProject != null) {
                openProject(firstProject)
            }
            runBackendDiagnostics("all")
        }
    }

    fun openProject(project: DrxProject) {
        viewModelScope.launch {
            val files = storageManager.listProjectFiles(project)
            val firstSource = files.firstOrNull { !it.isDirectory && !it.language.isBinaryArtifact }
            val tabs = if (firstSource != null) {
                val text = storageManager.readProjectFile(project, firstSource.relativePath)
                listOf(
                    EditorTab(
                        relativePath = firstSource.relativePath,
                        fileName = firstSource.name,
                        content = text,
                        originalContent = text,
                        language = firstSource.language
                    )
                )
            } else emptyList()

            val diags = tabs.flatMap { backendClient.runStaticDiagnostics(it.relativePath, it.content) }
            _uiState.update {
                it.copy(
                    activeProject = project,
                    projectFiles = files,
                    openTabs = tabs,
                    activeTabPath = firstSource?.relativePath,
                    diagnostics = diags
                )
            }
            appendConsole("DRX-PROJECT", LogSeverity.INFO, "Opened project '${project.name}' (${project.type.displayName}) with ${files.size} entries.")
        }
    }

    fun createNewProject(name: String, type: ProjectType, packageName: String) {
        if (name.isBlank()) {
            showToast("Project name cannot be empty")
            return
        }
        viewModelScope.launch {
            val created = storageManager.createProject(name, type, packageName.ifBlank { "com.derrex.app" })
            firestoreRepo.upsertProject(created)
            val all = storageManager.loadAllProjects()
            val stats = storageManager.computeStorageStats(userSettings.value.safTreeUri)
            _uiState.update { it.copy(projects = all, storageStats = stats) }
            openProject(created)
            appendConsole("DRX-PROJECT", LogSeverity.SUCCESS, "Created ${type.displayName} project '${created.name}' & synced to Firestore.")
            showToast("Created ${created.name}")
        }
    }

    fun renameProject(project: DrxProject, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            val updated = storageManager.renameProject(project, newName)
            firestoreRepo.upsertProject(updated)
            val all = storageManager.loadAllProjects()
            _uiState.update {
                it.copy(
                    projects = all,
                    activeProject = if (it.activeProject?.id == project.id) updated else it.activeProject
                )
            }
            appendConsole("DRX-PROJECT", LogSeverity.INFO, "Renamed '${project.name}' to '${updated.name}'.")
        }
    }

    fun duplicateProject(project: DrxProject) {
        viewModelScope.launch {
            val dup = storageManager.duplicateProject(project)
            firestoreRepo.upsertProject(dup)
            val all = storageManager.loadAllProjects()
            val stats = storageManager.computeStorageStats(userSettings.value.safTreeUri)
            _uiState.update { it.copy(projects = all, storageStats = stats) }
            appendConsole("DRX-PROJECT", LogSeverity.SUCCESS, "Duplicated '${project.name}' -> '${dup.name}'.")
            showToast("Duplicated as ${dup.name}")
        }
    }

    fun deleteProject(project: DrxProject) {
        viewModelScope.launch {
            storageManager.deleteProject(project)
            firestoreRepo.deleteProject(project.id)
            val all = storageManager.loadAllProjects()
            val stats = storageManager.computeStorageStats(userSettings.value.safTreeUri)
            val nextActive = if (_uiState.value.activeProject?.id == project.id) all.firstOrNull() else _uiState.value.activeProject
            _uiState.update { it.copy(projects = all, storageStats = stats) }
            if (nextActive != null && nextActive.id != _uiState.value.activeProject?.id) {
                openProject(nextActive)
            } else if (all.isEmpty()) {
                _uiState.update { it.copy(activeProject = null, projectFiles = emptyList(), openTabs = emptyList(), activeTabPath = null) }
            }
            appendConsole("DRX-PROJECT", LogSeverity.WARN, "Deleted project '${project.name}'.")
        }
    }

    fun importZipProject(zipUri: Uri, projectName: String, type: ProjectType) {
        viewModelScope.launch {
            try {
                val imported = storageManager.importZipIntoNewProject(zipUri, projectName, type)
                if (imported != null) {
                    val all = storageManager.loadAllProjects()
                    val stats = storageManager.computeStorageStats(userSettings.value.safTreeUri)
                    _uiState.update { it.copy(projects = all, storageStats = stats) }
                    openProject(imported)
                    appendConsole("DRX-IMPORT", LogSeverity.SUCCESS, "Imported ZIP safely into '${imported.name}'.")
                    showToast("Imported ${imported.name}")
                } else {
                    showToast("ZIP contained no importable files.")
                }
            } catch (e: SecurityException) {
                appendConsole("DRX-SECURITY", LogSeverity.ERROR, "Blocked unsafe ZIP entry: ${e.message}")
                showToast("Security blocked unsafe ZIP archive.")
            } catch (e: Exception) {
                appendConsole("DRX-IMPORT", LogSeverity.ERROR, "ZIP import failed: ${e.message}")
                showToast("Import failed: ${e.message}")
            }
        }
    }

    fun importFileIntoActiveProject(uri: Uri, fileName: String) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            val ok = storageManager.importSingleFileToProject(project, uri, fileName)
            if (ok) {
                val files = storageManager.listProjectFiles(project)
                _uiState.update { it.copy(projectFiles = files) }
                appendConsole("DRX-IMPORT", LogSeverity.SUCCESS, "Imported '$fileName' into ${project.name}.")
                showToast("Imported $fileName")
            }
        }
    }

    fun exportActiveProjectToUri(targetUri: Uri) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            val ok = storageManager.exportProjectZipToUri(project, targetUri)
            if (ok) {
                appendConsole("DRX-EXPORT", LogSeverity.SUCCESS, "Exported '${project.name}' ZIP archive.")
                showToast("Exported ${project.name}.zip")
            } else {
                showToast("Export failed.")
            }
        }
    }

    fun exportActiveProjectToExportsDir() {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            val out = storageManager.exportProjectToExportsDir(project)
            val stats = storageManager.computeStorageStats(userSettings.value.safTreeUri)
            _uiState.update { it.copy(storageStats = stats) }
            appendConsole("DRX-EXPORT", LogSeverity.SUCCESS, "Exported project to ${out.absolutePath}")
            showToast("Saved ${out.name} in DRXUniversal/Exports")
        }
    }

    fun openFileInEditor(relativePath: String, jumpToLine: Int? = null) {
        val project = _uiState.value.activeProject ?: return
        val existing = _uiState.value.openTabs.firstOrNull { it.relativePath == relativePath }
        if (existing != null) {
            _uiState.update { it.copy(activeTabPath = relativePath, pendingEditorLineJump = jumpToLine) }
            return
        }
        viewModelScope.launch {
            val lang = LanguageProfile.fromFileName(relativePath)
            val content = if (lang.isBinaryArtifact) {
                "// Binary artifact (${lang.displayName}): $relativePath\n// Cannot edit binary bytes directly."
            } else {
                storageManager.readProjectFile(project, relativePath)
            }
            val tab = EditorTab(
                relativePath = relativePath,
                fileName = relativePath.substringAfterLast('/'),
                content = content,
                originalContent = content,
                language = lang
            )
            val diags = backendClient.runStaticDiagnostics(relativePath, content)
            _uiState.update { state ->
                val mergedDiags = state.diagnostics.filterNot { it.filePath == relativePath } + diags
                state.copy(
                    openTabs = state.openTabs + tab,
                    activeTabPath = relativePath,
                    diagnostics = mergedDiags,
                    pendingEditorLineJump = jumpToLine
                )
            }
        }
    }

    fun consumeLineJump() {
        _uiState.update { it.copy(pendingEditorLineJump = null) }
    }

    fun selectTab(relativePath: String) {
        _uiState.update { it.copy(activeTabPath = relativePath) }
    }

    fun closeTab(relativePath: String) {
        _uiState.update { state ->
            val remaining = state.openTabs.filterNot { it.relativePath == relativePath }
            val nextActive = if (state.activeTabPath == relativePath) remaining.lastOrNull()?.relativePath else state.activeTabPath
            state.copy(openTabs = remaining, activeTabPath = nextActive)
        }
    }

    fun updateActiveTabContent(newContent: String) {
        val path = _uiState.value.activeTabPath ?: return
        _uiState.update { state ->
            val updatedTabs = state.openTabs.map {
                if (it.relativePath == path) it.copy(content = newContent) else it
            }
            val diags = backendClient.runStaticDiagnostics(path, newContent)
            val mergedDiags = state.diagnostics.filterNot { it.filePath == path } + diags
            state.copy(openTabs = updatedTabs, diagnostics = mergedDiags)
        }
    }

    fun saveActiveFile() {
        val project = _uiState.value.activeProject ?: return
        val activePath = _uiState.value.activeTabPath ?: return
        val tab = _uiState.value.openTabs.firstOrNull { it.relativePath == activePath } ?: return
        if (tab.language.isBinaryArtifact) return
        viewModelScope.launch {
            storageManager.writeProjectFile(project, tab.relativePath, tab.content)
            val updatedProj = project.copy(lastModified = System.currentTimeMillis())
            storageManager.saveProjectMetadata(updatedProj)
            val files = storageManager.listProjectFiles(updatedProj)
            _uiState.update { state ->
                state.copy(
                    activeProject = updatedProj,
                    projectFiles = files,
                    openTabs = state.openTabs.map {
                        if (it.relativePath == activePath) it.copy(originalContent = it.content) else it
                    }
                )
            }
            appendConsole("DRX-EDITOR", LogSeverity.SUCCESS, "Saved ${tab.relativePath}")
            showToast("Saved ${tab.fileName}")
        }
    }

    fun createNewFileInActiveProject(relativePath: String) {
        val project = _uiState.value.activeProject ?: return
        if (relativePath.isBlank()) return
        viewModelScope.launch {
            storageManager.writeProjectFile(project, relativePath.trim(), "")
            val files = storageManager.listProjectFiles(project)
            _uiState.update { it.copy(projectFiles = files) }
            openFileInEditor(relativePath.trim())
        }
    }

    fun deleteFileInActiveProject(relativePath: String) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            storageManager.deleteProjectFile(project, relativePath)
            closeTab(relativePath)
            val files = storageManager.listProjectFiles(project)
            _uiState.update { it.copy(projectFiles = files) }
            appendConsole("DRX-PROJECT", LogSeverity.WARN, "Removed file $relativePath")
        }
    }

    fun updateActiveBuildConfig(transform: (ProjectBuildConfig) -> ProjectBuildConfig) {
        val project = _uiState.value.activeProject ?: return
        val updated = project.copy(
            buildConfig = transform(project.buildConfig),
            lastModified = System.currentTimeMillis()
        )
        viewModelScope.launch {
            storageManager.saveProjectMetadata(updated)
            firestoreRepo.upsertProject(updated)
            val all = storageManager.loadAllProjects()
            _uiState.update { it.copy(activeProject = updated, projects = all) }
        }
    }

    fun commitGitSnapshot(message: String) {
        val project = _uiState.value.activeProject ?: return
        if (message.isBlank()) return
        viewModelScope.launch {
            val author = userSettings.value.gitAuthorName
            val commit = GitCommitEntry(
                hash = UUID.randomUUID().toString().take(7),
                message = message.trim(),
                author = author,
                timestamp = System.currentTimeMillis(),
                changedFilesCount = _uiState.value.openTabs.count { it.isModified }.coerceAtLeast(1)
            )
            val updated = project.copy(
                gitCommits = listOf(commit) + project.gitCommits,
                lastModified = System.currentTimeMillis()
            )
            storageManager.saveProjectMetadata(updated)
            val all = storageManager.loadAllProjects()
            _uiState.update { it.copy(activeProject = updated, projects = all) }
            appendConsole("DRX-GIT", LogSeverity.SUCCESS, "[${updated.gitBranch} ${commit.hash}] ${commit.message}")
            showToast("Committed ${commit.hash}")
        }
    }

    fun switchGitBranch(branch: String) {
        val project = _uiState.value.activeProject ?: return
        if (branch.isBlank()) return
        viewModelScope.launch {
            val updated = project.copy(gitBranch = branch.trim())
            storageManager.saveProjectMetadata(updated)
            val all = storageManager.loadAllProjects()
            _uiState.update { it.copy(activeProject = updated, projects = all) }
            appendConsole("DRX-GIT", LogSeverity.INFO, "Switched branch to '${updated.gitBranch}'")
        }
    }

    fun refreshToolchains(urlOverride: String? = null) {
        val url = (urlOverride ?: userSettings.value.backendUrl).trim().trimEnd('/')
        if (url.isBlank()) {
            activeLogSocket?.close(1000, "Disconnected")
            activeLogSocket = null
            _uiState.update {
                it.copy(
                    backendConnected = false,
                    toolchains = backendClient.defaultOfflineToolchains()
                )
            }
            return
        }
        viewModelScope.launch {
            val token = getFirebaseIdToken()
            appendConsole("DRX-BACKEND", LogSeverity.INFO, "Probing DRX Cloud Build Worker at $url/api/toolchains ...")
            val res = backendClient.fetchToolchains(url, token)
            res.onSuccess { list ->
                _uiState.update { it.copy(backendConnected = true, toolchains = list) }
                appendConsole("DRX-TOOLCHAIN", LogSeverity.SUCCESS, "Connected to DRX Cloud Backend. Detected ${list.size} toolchain probes.")
                connectToBackendLogStream(url, token)
            }.onFailure { err ->
                activeLogSocket?.close(1000, "Probe failed")
                activeLogSocket = null
                _uiState.update {
                    it.copy(
                        backendConnected = false,
                        toolchains = backendClient.defaultOfflineToolchains()
                    )
                }
                appendConsole("DRX-BACKEND", LogSeverity.ERROR, "Cloud Backend unreachable ($url): ${err.message}")
            }
        }
    }

    fun runBackendDiagnostics(target: String = "all") {
        val url = userSettings.value.backendUrl.trim().trimEnd('/')
        viewModelScope.launch {
            _uiState.update { it.copy(diagnosticsBusy = true) }
            val fsRes = firestoreRepo.probeHealth()
            val fsItem = if (fsRes.isSuccess) {
                ServiceHealthItem(
                    id = "firestore",
                    title = "Firebase Firestore",
                    category = "Cloud Sync DB",
                    ok = true,
                    statusLabel = "CONNECTED",
                    latencyMs = fsRes.getOrDefault(0L),
                    details = "Named DB synced for UID ${currentUserId.take(8)}..."
                )
            } else {
                ServiceHealthItem(
                    id = "firestore",
                    title = "Firebase Firestore",
                    category = "Cloud Sync DB",
                    ok = false,
                    statusLabel = "ERROR",
                    details = fsRes.exceptionOrNull()?.message ?: "Firestore probe failed"
                )
            }

            if (url.isBlank()) {
                val offline = BackendDiagnosticsReport(
                    checkedAtMs = System.currentTimeMillis(),
                    backendApi = ServiceHealthItem(
                        id = "backend_api",
                        title = "Cloud Run Backend API",
                        category = "Core API",
                        ok = false,
                        statusLabel = "NOT CONFIGURED",
                        details = "Enter your Cloud Run service URL (e.g. https://drx-compiler-xxxx.a.run.app) and tap Save & Probe."
                    ),
                    cloudBuild = ServiceHealthItem("cloud_build", "Google Cloud Build", "Build Runner", false, "BACKEND REQUIRED", details = "Requires Cloud Run backend endpoint."),
                    cloudStorage = ServiceHealthItem("cloud_storage", "Google Cloud Storage", "Artifact Bucket", false, "BACKEND REQUIRED", details = "Requires Cloud Run backend endpoint."),
                    firestore = fsItem
                )
                _uiState.update { it.copy(diagnosticsBusy = false, diagnosticsReport = offline, backendConnected = false) }
                appendConsole("DRX-BACKEND", LogSeverity.WARN, "Diagnostics: Cloud Run Backend URL not configured; Firestore status=${fsItem.statusLabel}.")
                return@launch
            }

            val token = getFirebaseIdToken()
            val healthRes = backendClient.fetchHealth(url)
            val statusRes = if (target == "all") {
                backendClient.fetchBackendStatus(url, token)
            } else {
                backendClient.postCompilerDiagnostics(url, token, target)
            }

            statusRes.onSuccess { report ->
                val mergedReport = report.copy(firestore = fsItem)
                _uiState.update {
                    it.copy(
                        diagnosticsBusy = false,
                        backendConnected = mergedReport.backendApi.ok,
                        diagnosticsReport = mergedReport
                    )
                }
                appendConsole("DRX-CLOUD", LogSeverity.SUCCESS, "Backend Diagnostics ($target): API=${mergedReport.backendApi.statusLabel}, CloudBuild=${mergedReport.cloudBuild.statusLabel}, GCS=${mergedReport.cloudStorage.statusLabel}, Firestore=${fsItem.statusLabel}")
                refreshToolchains(url)
            }.onFailure { err ->
                val apiItem = healthRes.getOrElse {
                    ServiceHealthItem(
                        id = "backend_api",
                        title = "Cloud Run Backend API",
                        category = "Core API",
                        ok = false,
                        statusLabel = "UNREACHABLE",
                        details = err.message ?: "Connection failed"
                    )
                }
                _uiState.update {
                    it.copy(
                        diagnosticsBusy = false,
                        backendConnected = false,
                        diagnosticsReport = BackendDiagnosticsReport(
                            checkedAtMs = System.currentTimeMillis(),
                            backendApi = apiItem,
                            cloudBuild = ServiceHealthItem("cloud_build", "Google Cloud Build", "Build Runner", false, "UNAVAILABLE", details = err.message ?: ""),
                            cloudStorage = ServiceHealthItem("cloud_storage", "Google Cloud Storage", "Artifact Bucket", false, "UNAVAILABLE", details = err.message ?: ""),
                            firestore = fsItem
                        )
                    )
                }
                appendConsole("DRX-BACKEND", LogSeverity.ERROR, "Backend Diagnostics failed: ${err.message}")
            }
        }
    }

    private fun connectToBackendLogStream(baseUrl: String, idToken: String?) {
        activeLogSocket?.close(1000, "Reconnecting")
        activeLogSocket = backendClient.connectWebSocketLogs(
            baseUrl = baseUrl,
            idToken = idToken,
            onLine = { line ->
                val sev = when {
                    line.contains("error", ignoreCase = true) || line.contains("exit 127", ignoreCase = true) -> LogSeverity.ERROR
                    line.contains("warn", ignoreCase = true) -> LogSeverity.WARN
                    else -> LogSeverity.INFO
                }
                appendConsole("DRX-CLOUD", sev, line)
            },
            onClosed = { reason ->
                appendConsole("DRX-WS", LogSeverity.WARN, "Live log stream closed: $reason")
            }
        )
    }

    fun exportBuildWorkerKit() {
        viewModelScope.launch {
            val file = storageManager.exportBuildWorkerKit()
            val stats = storageManager.computeStorageStats(userSettings.value.safTreeUri)
            _uiState.update { it.copy(storageStats = stats) }
            appendConsole("DRX-TOOLCHAIN", LogSeverity.SUCCESS, "Exported real Cloud Run + Cloud Build DRX Worker Kit to ${file.absolutePath}")
            showToast("Exported ${file.name} to DRXUniversal/Exports")
        }
    }

    fun triggerRealBuild(
        compilerOverride: String? = null,
        outputFormatOverride: OutputFormat? = null,
        fqbn: String? = null
    ) {
        val project = _uiState.value.activeProject ?: run {
            showToast("Select or create a project first.")
            return
        }
        buildPollingJob?.cancel()
        buildPollingJob = viewModelScope.launch {
            val startMs = System.currentTimeMillis()
            val cfg = project.buildConfig
            val format = outputFormatOverride ?: cfg.outputFormat
            val compiler = compilerOverride ?: when (project.type) {
                ProjectType.PAWN_SAMP -> "pawncc"
                ProjectType.NATIVE_SO_LIBRARY, ProjectType.CLEO_AML_PLUGIN -> "clang"
                ProjectType.ARDUINO_SKETCH -> "arduino-cli"
                else -> "gradle"
            }

            _uiState.update {
                it.copy(
                    activeBuildStatus = BuildStatus.QUEUED,
                    activeBuildStage = BuildPipelineStage.CHECKING_PROJECT
                )
            }
            appendConsole("DRX-BUILD", LogSeverity.COMMAND, "drx-build --project=${project.name} --compiler=$compiler --arch=${cfg.architecture.abi} --type=${cfg.buildType.label} --out=${format.extension}")

            // Stage 1-3: Real local file & static validation
            val files = storageManager.listProjectFiles(project)
            _uiState.update { it.copy(activeBuildStatus = BuildStatus.PREPARING, activeBuildStage = BuildPipelineStage.DETECTING_SOURCES) }
            val sourceFiles = files.filter { !it.isDirectory && it.language.isCompilableSource }
            val binaryFiles = files.filter { !it.isDirectory && it.language.isBinaryArtifact }
            appendConsole("DRX-BUILD", LogSeverity.INFO, "Detected ${sourceFiles.size} source file(s), ${binaryFiles.size} prebuilt binary library(s).")

            _uiState.update { it.copy(activeBuildStage = BuildPipelineStage.CHECKING_DEPENDENCIES) }
            val allIssues = mutableListOf<DiagnosticIssue>()
            for (sf in sourceFiles) {
                val content = storageManager.readProjectFile(project, sf.relativePath)
                allIssues.addAll(backendClient.runStaticDiagnostics(sf.relativePath, content))
            }
            _uiState.update { it.copy(diagnostics = allIssues) }
            val fatalSyntax = allIssues.filter { it.severity == LogSeverity.ERROR }
            if (fatalSyntax.isNotEmpty()) {
                fatalSyntax.forEach { err ->
                    appendConsole("DRX-ANALYZER", LogSeverity.ERROR, "${err.filePath}:${err.line}: ${err.message}", err.filePath, err.line)
                }
                recordBuildOutcome(
                    project = project,
                    compiler = compiler,
                    format = format,
                    status = BuildStatus.FAILED,
                    startMs = startMs,
                    exitCode = 2,
                    outputPath = "",
                    errorSummary = fatalSyntax.first().message
                )
                return@launch
            }

            // Stage 4: Check real Cloud Run + Cloud Build backend connection (NEVER fake binaries)
            _uiState.update { it.copy(activeBuildStage = BuildPipelineStage.CHECKING_COMPILER) }
            val backendUrl = userSettings.value.backendUrl.trim().trimEnd('/')
            if (backendUrl.isBlank()) {
                val msg = "Toolchain '$compiler' requires a connected DRX Cloud Run Backend + Cloud Build worker. Open Backend Diagnostics to configure your service URL. No fake artifact was produced."
                appendConsole("DRX-BACKEND", LogSeverity.ERROR, msg)
                recordBuildOutcome(
                    project = project,
                    compiler = compiler,
                    format = format,
                    status = BuildStatus.BACKEND_REQUIRED,
                    startMs = startMs,
                    exitCode = 127,
                    outputPath = "",
                    missingBinary = compiler,
                    errorSummary = msg
                )
                showToast("Connect DRX Cloud Backend in Diagnostics/Toolchains.")
                return@launch
            }

            val idToken = getFirebaseIdToken()
            if (idToken.isNullOrBlank()) {
                appendConsole("DRX-AUTH", LogSeverity.ERROR, "Unable to acquire Firebase ID token for Cloud Run authorization.")
                recordBuildOutcome(
                    project = project,
                    compiler = compiler,
                    format = format,
                    status = BuildStatus.FAILED,
                    startMs = startMs,
                    exitCode = 1,
                    outputPath = "",
                    errorSummary = "Firebase ID token missing"
                )
                return@launch
            }

            // Stage 5: Upload project archive to GCS via Cloud Run API
            _uiState.update { it.copy(activeBuildStatus = BuildStatus.CONFIGURING, activeBuildStage = BuildPipelineStage.CONFIGURING_ENV) }
            val zipBytes = storageManager.zipProjectToBytes(project)
            val uploadRes = backendClient.uploadProjectArchive(
                baseUrl = backendUrl,
                idToken = idToken,
                projectId = project.id,
                projectName = project.name,
                projectType = project.type,
                zipBytes = zipBytes
            )
            if (uploadRes.isFailure) {
                val msg = uploadRes.exceptionOrNull()?.message ?: "Upload error"
                appendConsole("DRX-BACKEND", LogSeverity.ERROR, "Failed to upload source archive to Cloud Storage: $msg")
                recordBuildOutcome(project, compiler, format, BuildStatus.FAILED, startMs, 1, "", errorSummary = msg)
                return@launch
            }
            appendConsole("DRX-CLOUD", LogSeverity.INFO, "Source archive uploaded -> ${uploadRes.getOrNull()}")

            // Stage 6: Dispatch Cloud Build job via target-specific API endpoint
            _uiState.update { it.copy(activeBuildStatus = BuildStatus.COMPILING, activeBuildStage = BuildPipelineStage.COMPILING) }
            val startRes = backendClient.startBuild(
                baseUrl = backendUrl,
                idToken = idToken,
                projectId = project.id,
                projectName = project.name,
                projectType = project.type,
                compiler = compiler,
                architecture = cfg.architecture.abi,
                buildType = cfg.buildType.label,
                outputFormat = format.extension,
                cppStandard = cfg.cppStandard,
                optimizationLevel = cfg.optimizationLevel,
                sampPreset = cfg.sampPreset,
                fqbn = fqbn
            )
            if (startRes.isFailure) {
                val msg = startRes.exceptionOrNull()?.message ?: "Start error"
                appendConsole("DRX-CLOUD", LogSeverity.ERROR, "Cloud Run rejected build job: $msg")
                recordBuildOutcome(project, compiler, format, BuildStatus.FAILED, startMs, 1, "", errorSummary = msg)
                return@launch
            }

            val startInfo = startRes.getOrThrow()
            val jobId = startInfo.jobId
            _uiState.update { it.copy(activeBuildJobId = jobId, activeBuildStatus = startInfo.status) }
            appendConsole(
                "DRX-CLOUD",
                LogSeverity.INFO,
                "Dispatched Cloud Build job=$jobId via ${startInfo.endpointUsed} (cloudBuildId=${startInfo.cloudBuildId.ifBlank { "pending" }})"
            )

            var lastLogCount = 0
            var finalStatus = startInfo.status
            var finalExitCode = -1
            var finalArtifactUrl = ""
            var finalMissingBin = ""
            var finalErrorSummary = ""
            var sseReceivedAny = false

            val sseStreamJob = launch {
                backendClient.streamBuildLogsSse(backendUrl, idToken, jobId) { st, stageNum, lines ->
                    sseReceivedAny = true
                    lines.forEach { line ->
                        val sev = if (line.contains("error", ignoreCase = true) || line.contains("exit 127", ignoreCase = true)) {
                            LogSeverity.ERROR
                        } else LogSeverity.INFO
                        appendConsole("DRX-CLOUD", sev, line)
                    }
                    lastLogCount += lines.size
                    val stageEnum = BuildPipelineStage.entries.firstOrNull { it.stepNumber == stageNum }
                        ?: _uiState.value.activeBuildStage
                    _uiState.update { it.copy(activeBuildStatus = st, activeBuildStage = stageEnum) }
                }
            }

            try {
                while (finalStatus.isInProgress) {
                    delay(1500L)
                    val statusRes = backendClient.getBuildStatus(backendUrl, idToken, jobId)
                    if (!sseReceivedAny) {
                        val logsRes = backendClient.getBuildLogs(backendUrl, idToken, jobId)
                        logsRes.getOrNull()?.let { lines ->
                            if (lines.size > lastLogCount) {
                                lines.drop(lastLogCount).forEach { line ->
                                    val sev = if (line.contains("error", ignoreCase = true) || line.contains("exit 127", ignoreCase = true)) {
                                        LogSeverity.ERROR
                                    } else LogSeverity.INFO
                                    appendConsole("DRX-CLOUD", sev, line)
                                }
                                lastLogCount = lines.size
                            }
                        }
                    }
                    statusRes.onSuccess { st ->
                        val stageEnum = BuildPipelineStage.entries.firstOrNull { it.stepNumber == st.stage }
                            ?: when (st.status) {
                                BuildStatus.LINKING -> BuildPipelineStage.LINKING
                                BuildStatus.PACKAGING -> BuildPipelineStage.PACKAGING
                                BuildStatus.SIGNING -> BuildPipelineStage.SIGNING
                                BuildStatus.VALIDATING -> BuildPipelineStage.VALIDATING
                                BuildStatus.UPLOADING_ARTIFACTS, BuildStatus.SUCCESS -> BuildPipelineStage.COMPLETED
                                else -> BuildPipelineStage.COMPILING
                            }
                        _uiState.update { it.copy(activeBuildStatus = st.status, activeBuildStage = stageEnum) }
                        finalStatus = st.status
                        finalExitCode = st.exitCode ?: if (st.status == BuildStatus.SUCCESS) 0 else -1
                        finalArtifactUrl = st.artifactUrl
                        finalMissingBin = st.missingBinary
                        finalErrorSummary = st.errorSummary
                    }.onFailure { err ->
                        appendConsole("DRX-BACKEND", LogSeverity.ERROR, "Lost connection to Cloud Run build worker: ${err.message}")
                        finalStatus = BuildStatus.FAILED
                        finalErrorSummary = err.message ?: "Polling error"
                    }
                }
            } finally {
                sseStreamJob.cancel()
            }

            if (finalExitCode == 127 || finalMissingBin.isNotBlank()) {
                appendConsole(
                    "DRX-TOOLCHAIN",
                    LogSeverity.ERROR,
                    "Exit 127: missing binary '${finalMissingBin.ifBlank { compiler }}' on worker PATH. Verify build-worker/Dockerfile installation."
                )
            }

            if (finalStatus == BuildStatus.SUCCESS) {
                _uiState.update { it.copy(activeBuildStage = BuildPipelineStage.VALIDATING) }
                val dl = backendClient.downloadArtifact(backendUrl, idToken, jobId)
                dl.onSuccess { bytes ->
                    val savedFile = storageManager.saveBuildArtifact(project, format, cfg.buildType, cfg.architecture, bytes)
                    _uiState.update { it.copy(activeBuildStage = BuildPipelineStage.COMPLETED) }
                    appendConsole("DRX-BUILD", LogSeverity.SUCCESS, "Validated & saved ${savedFile.name} (${bytes.size} bytes) to DRXUniversal/Builds.")
                    recordBuildOutcome(
                        project = project,
                        compiler = compiler,
                        format = format,
                        status = BuildStatus.SUCCESS,
                        startMs = startMs,
                        exitCode = finalExitCode,
                        outputPath = savedFile.absolutePath,
                        buildId = jobId,
                        artifactUrl = finalArtifactUrl
                    )
                }.onFailure { err ->
                    appendConsole("DRX-BUILD", LogSeverity.WARN, "Cloud Build succeeded, but artifact download failed: ${err.message}")
                    recordBuildOutcome(
                        project = project,
                        compiler = compiler,
                        format = format,
                        status = BuildStatus.FAILED,
                        startMs = startMs,
                        exitCode = finalExitCode,
                        outputPath = "",
                        buildId = jobId,
                        artifactUrl = finalArtifactUrl,
                        errorSummary = err.message ?: "Artifact download failed"
                    )
                }
            } else {
                recordBuildOutcome(
                    project = project,
                    compiler = compiler,
                    format = format,
                    status = finalStatus,
                    startMs = startMs,
                    exitCode = finalExitCode,
                    outputPath = "",
                    buildId = jobId,
                    artifactUrl = finalArtifactUrl,
                    missingBinary = finalMissingBin,
                    errorSummary = finalErrorSummary
                )
            }
        }
    }

    fun downloadBuildRecordArtifact(record: BuildRecord) {
        val backendUrl = userSettings.value.backendUrl.trim().trimEnd('/')
        if (backendUrl.isBlank()) {
            showToast("Configure Cloud Run Backend URL first.")
            return
        }
        val project = _uiState.value.projects.firstOrNull { it.id == record.projectId } ?: _uiState.value.activeProject ?: return
        val format = OutputFormat.entries.firstOrNull { it.extension.equals(record.outputFormat, true) } ?: project.buildConfig.outputFormat
        viewModelScope.launch {
            val token = getFirebaseIdToken()
            val dl = backendClient.downloadArtifact(backendUrl, token, record.id)
            dl.onSuccess { bytes ->
                val saved = storageManager.saveBuildArtifact(project, format, project.buildConfig.buildType, project.buildConfig.architecture, bytes)
                refreshStorageStats()
                appendConsole("DRX-BUILD", LogSeverity.SUCCESS, "Downloaded ${saved.name} (${bytes.size} bytes) from Cloud Storage.")
                showToast("Downloaded ${saved.name}")
            }.onFailure { err ->
                appendConsole("DRX-BUILD", LogSeverity.ERROR, "Download failed for job ${record.id}: ${err.message}")
                showToast("Download failed: ${err.message}")
            }
        }
    }

    fun cancelActiveBuild() {
        val jobId = _uiState.value.activeBuildJobId
        val url = userSettings.value.backendUrl
        buildPollingJob?.cancel()
        viewModelScope.launch {
            if (jobId != null && url.isNotBlank()) {
                backendClient.cancelBuild(url, getFirebaseIdToken(), jobId)
            }
            _uiState.update { it.copy(activeBuildStatus = BuildStatus.CANCELLED, activeBuildJobId = null) }
            appendConsole("DRX-BUILD", LogSeverity.WARN, "Build cancelled by user.")
        }
    }

    private suspend fun recordBuildOutcome(
        project: DrxProject,
        compiler: String,
        format: OutputFormat,
        status: BuildStatus,
        startMs: Long,
        exitCode: Int,
        outputPath: String,
        buildId: String = UUID.randomUUID().toString(),
        artifactUrl: String = "",
        missingBinary: String = "",
        errorSummary: String = ""
    ) {
        val duration = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
        val outputName = if (outputPath.isNotBlank()) File(outputPath).name
        else storageManager.formatBuildOutputName(project.name, project.version, project.buildConfig.buildType, project.buildConfig.architecture, format)
        val record = BuildRecord(
            id = buildId,
            projectId = project.id,
            projectName = project.name,
            version = project.version,
            buildDate = System.currentTimeMillis(),
            compilerVersion = compiler,
            architecture = project.buildConfig.architecture.abi,
            outputFormat = format.extension,
            outputFileName = outputName,
            outputPath = outputPath,
            status = status,
            durationMs = duration,
            exitCode = exitCode,
            artifactUrl = artifactUrl,
            missingBinary = missingBinary,
            errorSummary = errorSummary
        )
        val updated = project.copy(
            buildHistory = (listOf(record) + project.buildHistory).distinctBy { it.id }.take(50),
            lastBuildStatus = status,
            lastModified = System.currentTimeMillis()
        )
        storageManager.saveProjectMetadata(updated)
        firestoreRepo.upsertProject(updated)
        firestoreRepo.upsertBuildRecord(
            record = record,
            stageNumber = _uiState.value.activeBuildStage.stepNumber,
            artifactUrl = artifactUrl,
            missingBinary = missingBinary,
            errorSummary = errorSummary
        )
        val logText = _uiState.value.consoleLogs.takeLast(80).joinToString("\n") { "[${it.timestamp}] [${it.tag}] ${it.message}" }
        storageManager.writeLogFile(if (status == BuildStatus.SUCCESS) "BuildLogs" else "ErrorLogs", project.name, logText)
        val all = storageManager.loadAllProjects()
        val artifacts = storageManager.listBuildArtifacts()
        val stats = storageManager.computeStorageStats(userSettings.value.safTreeUri)
        _uiState.update {
            it.copy(
                projects = all,
                activeProject = updated,
                activeBuildStatus = status,
                activeBuildDurationMs = duration,
                activeBuildJobId = null,
                buildArtifacts = artifacts,
                storageStats = stats
            )
        }
    }

    // --- Arduino Studio & SIMULATION MODE ---
    fun selectArduinoBoard(board: ArduinoBoardProfile) {
        _uiState.update { it.copy(arduinoSim = it.arduinoSim.copy(selectedBoard = board)) }
        appendConsole("DRX-ARDUINO", LogSeverity.INFO, "Selected board ${board.displayName} (${board.fqbn})")
    }

    fun setArduinoBaud(baud: Int) {
        _uiState.update {
            val sim = it.arduinoSim
            it.copy(
                arduinoSim = sim.copy(
                    baudRate = baud,
                    serialLines = (sim.serialLines + "[SIMULATION MODE] Baud rate set to $baud").takeLast(120)
                )
            )
        }
    }

    fun toggleArduinoSimulation() {
        val currentlyRunning = _uiState.value.arduinoSim.simulationRunning
        if (currentlyRunning) {
            simTickerJob?.cancel()
            _uiState.update {
                it.copy(
                    arduinoSim = it.arduinoSim.copy(
                        simulationRunning = false,
                        led13On = false,
                        buzzerActive = false,
                        serialLines = (it.arduinoSim.serialLines + "[SIMULATION MODE] Virtual MCU halted.").takeLast(120)
                    )
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    arduinoSim = it.arduinoSim.copy(
                        simulationRunning = true,
                        serialLines = (it.arduinoSim.serialLines + "[SIMULATION MODE] Booted virtual ${it.arduinoSim.selectedBoard.mcu} (Not physical hardware)").takeLast(120)
                    )
                )
            }
            simTickerJob = viewModelScope.launch {
                var tick = 0
                while (true) {
                    delay(700L)
                    tick++
                    _uiState.update { state ->
                        val sim = state.arduinoSim
                        val potNorm = sim.potentiometerValue / 1023f
                        val servoDeg = ((sim.potentiometerValue / 1023f) * 180f).toInt()
                        val blink = sim.buttonPressed || (tick % 2 == 0)
                        val wave = (0.5f + 0.45f * kotlin.math.sin(tick * 0.65f)).coerceIn(0f, 1f)
                        val line = "[SIMULATION] POT=${sim.potentiometerValue} ANGLE=${servoDeg}° TEMP=${sim.dhtTempC}C HUM=${sim.dhtHumidityPct}%"
                        state.copy(
                            arduinoSim = sim.copy(
                                led13On = blink,
                                servoAngle = servoDeg,
                                buzzerActive = sim.buttonPressed,
                                lcdLine1 = "BOARD:${sim.selectedBoard.id.uppercase()} ${sim.dhtTempC}C",
                                lcdLine2 = "POT:${sim.potentiometerValue} SRV:${servoDeg}d",
                                serialLines = (sim.serialLines + line).takeLast(120),
                                plotterSeriesA = if (sim.plotterPaused) sim.plotterSeriesA else (sim.plotterSeriesA + potNorm).takeLast(32),
                                plotterSeriesB = if (sim.plotterPaused) sim.plotterSeriesB else (sim.plotterSeriesB + wave).takeLast(32)
                            )
                        )
                    }
                }
            }
        }
    }

    fun setSimPotentiometer(value: Int) {
        _uiState.update { it.copy(arduinoSim = it.arduinoSim.copy(potentiometerValue = value.coerceIn(0, 1023))) }
    }

    fun setSimButtonPressed(pressed: Boolean) {
        _uiState.update { it.copy(arduinoSim = it.arduinoSim.copy(buttonPressed = pressed)) }
    }

    fun setSimDhtSensor(tempC: Float, humidity: Int) {
        _uiState.update {
            it.copy(arduinoSim = it.arduinoSim.copy(dhtTempC = tempC, dhtHumidityPct = humidity.coerceIn(0, 100)))
        }
    }

    fun toggleArduinoPlotterPaused() {
        _uiState.update { it.copy(arduinoSim = it.arduinoSim.copy(plotterPaused = !it.arduinoSim.plotterPaused)) }
    }

    fun clearArduinoPlotter() {
        _uiState.update {
            it.copy(arduinoSim = it.arduinoSim.copy(plotterSeriesA = emptyList(), plotterSeriesB = emptyList()))
        }
    }

    fun clearArduinoSerial() {
        _uiState.update { it.copy(arduinoSim = it.arduinoSim.copy(serialLines = emptyList())) }
    }

    fun saveArduinoSerialLog() {
        val text = _uiState.value.arduinoSim.serialLines.joinToString("\n")
        viewModelScope.launch {
            val saved = storageManager.writeLogFile("SystemLogs", "arduino_serial", text)
            showToast("Saved serial log: ${saved.name}")
        }
    }

    fun installArduinoLibrary(libName: String) {
        if (libName.isBlank()) return
        val clean = libName.trim()
        _uiState.update { state ->
            val libs = (state.arduinoSim.installedLibraries + clean).distinct()
            state.copy(arduinoSim = state.arduinoSim.copy(installedLibraries = libs))
        }
        viewModelScope.launch {
            val libDir = File(storageManager.appRootDir, "Libraries/Arduino/${clean.replace(" ", "_")}").apply { mkdirs() }
            File(libDir, "library.properties").writeText("name=$clean\nversion=1.0.0\nauthor=DRX\n")
            refreshStorageStats()
            showToast("Registered library $clean in DRXUniversal/Libraries/Arduino")
        }
    }

    fun sendSerialInput(input: String) {
        if (input.isBlank()) return
        _uiState.update { state ->
            val sim = state.arduinoSim
            state.copy(
                arduinoSim = sim.copy(
                    serialLines = (sim.serialLines + "> $input" + "[SIMULATION RX] Echo: $input").takeLast(120)
                )
            )
        }
    }

    // --- Website Studio (Bidirectional Sync) ---
    fun addWebBlock(type: WebBlockType) {
        val defaultText = when (type) {
            WebBlockType.NAVBAR -> "DRX Navigation"
            WebBlockType.HEADING -> "Section Headline"
            WebBlockType.PARAGRAPH -> "Clean responsive content block generated in DRX Website Studio."
            WebBlockType.BUTTON -> "Primary Action"
            WebBlockType.CARD -> "Feature Card"
            WebBlockType.FOOTER -> "© 2026 DerreX • Built with DRX Website Studio"
            else -> "${type.label} Component"
        }
        val block = WebBlockElement(type = type, text = defaultText)
        _uiState.update { it.copy(webBlocks = it.webBlocks + block) }
        syncWebBlocksToActiveWebsiteFiles()
    }

    fun updateWebBlock(updated: WebBlockElement) {
        _uiState.update { state ->
            state.copy(webBlocks = state.webBlocks.map { if (it.id == updated.id) updated else it })
        }
        syncWebBlocksToActiveWebsiteFiles()
    }

    fun duplicateWebBlock(id: String) {
        _uiState.update { state ->
            val idx = state.webBlocks.indexOfFirst { it.id == id }
            if (idx < 0) state else {
                val copy = state.webBlocks[idx].copy(id = UUID.randomUUID().toString())
                val list = state.webBlocks.toMutableList()
                list.add(idx + 1, copy)
                state.copy(webBlocks = list)
            }
        }
        syncWebBlocksToActiveWebsiteFiles()
    }

    fun removeWebBlock(id: String) {
        _uiState.update { state ->
            state.copy(webBlocks = state.webBlocks.filterNot { it.id == id })
        }
        syncWebBlocksToActiveWebsiteFiles()
    }

    fun moveWebBlock(id: String, delta: Int) {
        _uiState.update { state ->
            val list = state.webBlocks.toMutableList()
            val idx = list.indexOfFirst { it.id == id }
            val target = idx + delta
            if (idx >= 0 && target in list.indices) {
                val item = list.removeAt(idx)
                list.add(target, item)
            }
            state.copy(webBlocks = list)
        }
        syncWebBlocksToActiveWebsiteFiles()
    }

    fun applyWebsiteTemplate(templateName: String) {
        val blocks = when (templateName) {
            "Portfolio", "Developer Portfolio" -> listOf(
                WebBlockElement(type = WebBlockType.NAVBAR, text = "DerreX.dev", subText = "Work | Stack | Contact", backgroundColorHex = "#12101F", textColorHex = "#A78BFA"),
                WebBlockElement(type = WebBlockType.HEADING, text = "Systems & Android Engineer", fontSizePx = 28, backgroundColorHex = "#09080F"),
                WebBlockElement(type = WebBlockType.CARD, text = "DRX Universal Compiler", subText = "Multi-language build workstation & NDK toolkit.", backgroundColorHex = "#171429"),
                WebBlockElement(type = WebBlockType.BUTTON, text = "Explore Projects", backgroundColorHex = "#8B5CF6"),
                WebBlockElement(type = WebBlockType.FOOTER, text = "Built with DRX Website Studio", backgroundColorHex = "#0E0C18", textColorHex = "#8F8AA8")
            )
            "Business Landing Page" -> listOf(
                WebBlockElement(type = WebBlockType.NAVBAR, text = "ApexCloud", subText = "Platform | Pricing | Enterprise", backgroundColorHex = "#111827", textColorHex = "#38BDF8"),
                WebBlockElement(type = WebBlockType.HEADING, text = "Scale Your Build Pipelines", fontSizePx = 28, backgroundColorHex = "#09080F"),
                WebBlockElement(type = WebBlockType.PARAGRAPH, text = "Automated Linux runners for mobile, native C++, and embedded firmware teams.", backgroundColorHex = "#09080F"),
                WebBlockElement(type = WebBlockType.BUTTON, text = "Request Demo", backgroundColorHex = "#0EA5E9")
            )
            "Personal Website" -> listOf(
                WebBlockElement(type = WebBlockType.NAVBAR, text = "Personal Space", subText = "About | Notes | Links", backgroundColorHex = "#181529"),
                WebBlockElement(type = WebBlockType.HEADING, text = "Hello, I build tools & apps.", fontSizePx = 26, backgroundColorHex = "#09080F"),
                WebBlockElement(type = WebBlockType.CARD, text = "Currently Crafting", subText = "Android NDK modules and Pawn SA-MP plugins.", backgroundColorHex = "#171429")
            )
            "Dashboard" -> listOf(
                WebBlockElement(type = WebBlockType.NAVBAR, text = "DRX Telemetry", subText = "Overview | Nodes | Logs", backgroundColorHex = "#0F172A", textColorHex = "#22C55E"),
                WebBlockElement(type = WebBlockType.GRID, text = "CPU: 18%  |  RAM: 2.4 GB  |  Active Workers: 3", backgroundColorHex = "#161B2E"),
                WebBlockElement(type = WebBlockType.CARD, text = "Build Queue Healthy", subText = "0 pending jobs • Avg build 14.2s", backgroundColorHex = "#151324")
            )
            "Blog" -> listOf(
                WebBlockElement(type = WebBlockType.NAVBAR, text = "Dev Journal", subText = "Posts | Tags | RSS", backgroundColorHex = "#151324"),
                WebBlockElement(type = WebBlockType.HEADING, text = "Inside Android NDK & JNI Optimization", fontSizePx = 24, backgroundColorHex = "#09080F"),
                WebBlockElement(type = WebBlockType.PARAGRAPH, text = "How ABI splits and LTO reduce .so binary footprints across arm64-v8a targets.", backgroundColorHex = "#09080F")
            )
            "Documentation" -> listOf(
                WebBlockElement(type = WebBlockType.NAVBAR, text = "DRX Docs v2.0", subText = "Guide | API | CLI", backgroundColorHex = "#131122"),
                WebBlockElement(type = WebBlockType.HEADING, text = "Getting Started with Build Worker API", fontSizePx = 24, backgroundColorHex = "#09080F"),
                WebBlockElement(type = WebBlockType.CARD, text = "POST /api/build/start", subText = "Dispatches isolated Docker compilation for Gradle, CMake, or PawnCC.", backgroundColorHex = "#171429")
            )
            "Product Showcase" -> listOf(
                WebBlockElement(type = WebBlockType.NAVBAR, text = "DRX Studio Pro", subText = "Specs | Gallery | Order", backgroundColorHex = "#141225"),
                WebBlockElement(type = WebBlockType.HEADING, text = "All-In-One Mobile IDE", fontSizePx = 28, backgroundColorHex = "#09080F"),
                WebBlockElement(type = WebBlockType.BUTTON, text = "Download Spec Sheet", backgroundColorHex = "#8B5CF6")
            )
            "Game Community" -> listOf(
                WebBlockElement(type = WebBlockType.NAVBAR, text = "SA-MP ARENA", subText = "Servers | Rules | Discord", backgroundColorHex = "#1A0E2E", textColorHex = "#C084FC"),
                WebBlockElement(type = WebBlockType.HEADING, text = "Roleplay Season 4 Live", fontSizePx = 28, backgroundColorHex = "#09080F"),
                WebBlockElement(type = WebBlockType.CARD, text = "Server IP: play.drx-samp.net:7777", subText = "240/500 Players Online • Custom AML Client", backgroundColorHex = "#1D1333"),
                WebBlockElement(type = WebBlockType.BUTTON, text = "Join Server", backgroundColorHex = "#7C3AED")
            )
            "Coming Soon Page" -> listOf(
                WebBlockElement(type = WebBlockType.HEADING, text = "Launching Soon", fontSizePx = 30, alignment = "center", backgroundColorHex = "#09080F"),
                WebBlockElement(type = WebBlockType.PARAGRAPH, text = "Next-gen native developer workstation under construction.", alignment = "center", backgroundColorHex = "#09080F"),
                WebBlockElement(type = WebBlockType.INPUT, text = "Enter your email for early access..."),
                WebBlockElement(type = WebBlockType.BUTTON, text = "Notify Me", alignment = "center", backgroundColorHex = "#8B5CF6")
            )
            else -> defaultWebBlocks()
        }
        _uiState.update { it.copy(webBlocks = blocks) }
        syncWebBlocksToActiveWebsiteFiles()
        showToast("Applied '$templateName' template")
    }

    fun recordWebConsoleMessage(msg: String) {
        _uiState.update { it.copy(webConsoleLogs = (it.webConsoleLogs + msg).takeLast(50)) }
    }

    fun clearWebConsoleLogs() {
        _uiState.update { it.copy(webConsoleLogs = emptyList()) }
    }

    fun exportWebsiteSingleHtml() {
        val html = buildCombinedWebsiteHtml()
        viewModelScope.launch {
            val exportsDir = File(storageManager.appRootDir, "Exports").apply { mkdirs() }
            val name = _uiState.value.activeProject?.name?.replace(Regex("[^A-Za-z0-9_-]"), "_") ?: "DRXWebsite"
            val out = File(exportsDir, "${name}_index.html")
            out.writeText(html, Charsets.UTF_8)
            refreshStorageStats()
            appendConsole("DRX-WEBSITE", LogSeverity.SUCCESS, "Exported HTML to ${out.absolutePath}")
            showToast("Saved ${out.name} in DRXUniversal/Exports")
        }
    }

    fun deployWebsiteToEndpoint(deployUrl: String) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(webDeployStatus = "Deploying...") }
            val zipBytes = storageManager.zipProjectToBytes(project)
            val res = backendClient.deployWebsiteBundle(deployUrl.trim(), getFirebaseIdToken(), project.name, zipBytes)
            res.onSuccess { liveUrl ->
                _uiState.update { it.copy(webDeployStatus = "Deployed: $liveUrl") }
                appendConsole("DRX-DEPLOY", LogSeverity.SUCCESS, "Website deployed -> $liveUrl")
                showToast("Deployed to $liveUrl")
            }.onFailure { err ->
                _uiState.update { it.copy(webDeployStatus = "Deploy failed: ${err.message}") }
                appendConsole("DRX-DEPLOY", LogSeverity.ERROR, "Website deploy failed: ${err.message}")
                showToast("Deploy failed: ${err.message}")
            }
        }
    }

    fun setWebViewport(vp: String) {
        _uiState.update { it.copy(webViewport = vp) }
    }

    fun refreshWebPreview() {
        _uiState.update { it.copy(webRefreshCounter = it.webRefreshCounter + 1) }
    }

    fun buildCombinedWebsiteHtml(): String {
        val activeProject = _uiState.value.activeProject
        val htmlTab = _uiState.value.openTabs.firstOrNull { it.relativePath.endsWith("index.html") }?.content
        val cssTab = _uiState.value.openTabs.firstOrNull { it.relativePath.endsWith("styles.css") }?.content
        val jsTab = _uiState.value.openTabs.firstOrNull { it.relativePath.endsWith("app.js") }?.content

        if (activeProject?.type == ProjectType.WEBSITE_PROJECT && htmlTab != null) {
            return buildString {
                append(htmlTab)
                if (!cssTab.isNullOrBlank()) append("\n<style>\n$cssTab\n</style>")
                if (!jsTab.isNullOrBlank()) append("\n<script>\n$jsTab\n</script>")
            }
        }
        return generateHtmlFromBlocks(_uiState.value.webBlocks)
    }

    private fun generateHtmlFromBlocks(blocks: List<WebBlockElement>): String {
        val bodyHtml = blocks.joinToString("\n") { b ->
            val style = "background:${b.backgroundColorHex};color:${b.textColorHex};padding:${b.paddingPx}px;border-radius:${b.borderRadiusPx}px;text-align:${b.alignment};margin-bottom:12px;"
            when (b.type) {
                WebBlockType.NAVBAR -> "<header style=\"$style display:flex;justify-content:space-between;align-items:center;border:1px solid #2b2646;\"><strong>${b.text}</strong><span style=\"font-size:12px;opacity:.8\">${b.subText}</span></header>"
                WebBlockType.HEADING -> "<h1 style=\"$style font-size:${b.fontSizePx}px;font-weight:700;\">${b.text}</h1>"
                WebBlockType.PARAGRAPH -> "<p style=\"$style font-size:${b.fontSizePx}px;line-height:1.6;\">${b.text}</p>"
                WebBlockType.BUTTON -> "<div style=\"text-align:${b.alignment};margin-bottom:12px;\"><button onclick=\"alert('${b.text} clicked')\" style=\"background:${b.backgroundColorHex};color:${b.textColorHex};border:none;padding:12px 22px;border-radius:${b.borderRadiusPx}px;font-weight:600;cursor:pointer;\">${b.text}</button></div>"
                WebBlockType.CARD -> "<div style=\"$style border:1px solid #2b2646;\"><h3 style=\"margin-bottom:6px;\">${b.text}</h3><p style=\"opacity:.8;font-size:14px;\">${b.subText}</p></div>"
                WebBlockType.DIVIDER -> "<hr style=\"border:none;border-top:1px solid #2d2848;margin:16px 0;\" />"
                WebBlockType.INPUT -> "<input placeholder=\"${b.text}\" style=\"width:100%;padding:12px;border-radius:8px;border:1px solid #322c52;background:#12101f;color:#fff;margin-bottom:12px;\" />"
                WebBlockType.FOOTER -> "<footer style=\"$style font-size:12px;opacity:.75;border-top:1px solid #27223d;\">${b.text}</footer>"
                else -> "<section style=\"$style border:1px solid #27223d;\">${b.text}</section>"
            }
        }
        return """
            <!DOCTYPE html>
            <html>
            <head><meta name="viewport" content="width=device-width,initial-scale=1"/></head>
            <body style="margin:0;padding:18px;background:#09080f;color:#f4f4f8;font-family:system-ui,sans-serif;">
            $bodyHtml
            </body>
            </html>
        """.trimIndent()
    }

    private fun syncWebBlocksToActiveWebsiteFiles() {
        val project = _uiState.value.activeProject ?: return
        if (project.type != ProjectType.WEBSITE_PROJECT) return
        val html = generateHtmlFromBlocks(_uiState.value.webBlocks)
        viewModelScope.launch {
            storageManager.writeProjectFile(project, "index.html", html)
            _uiState.update { state ->
                val updatedTabs = state.openTabs.map {
                    if (it.relativePath == "index.html") it.copy(content = html, originalContent = html) else it
                }
                state.copy(openTabs = updatedTabs, webRefreshCounter = state.webRefreshCounter + 1)
            }
        }
    }

    // --- System Console Command Runner ---
    fun executeConsoleCommand(rawCmd: String) {
        val cmd = rawCmd.trim()
        if (cmd.isEmpty()) return
        appendConsole("DRX-PROMPT", LogSeverity.COMMAND, "<DRX-${nowTime()}> $cmd")
        _uiState.update { it.copy(commandHistory = (it.commandHistory + cmd).takeLast(40)) }

        val parts = cmd.split(Regex("\\s+"))
        when (parts.first().lowercase()) {
            "help" -> appendConsole(
                "DRX-HELP",
                LogSeverity.INFO,
                "Commands: help, clear, version, system, toolchains, projects, build, compile, history, diagnostics, storage, arduino, website, editor, settings, ai <question>"
            )
            "clear" -> clearConsoleLogs()
            "version" -> appendConsole("DRX-SYS", LogSeverity.INFO, "DRX UNIVERSAL COMPILER v2.0.0 | Developer: DerreX | Package: com.derrex.universalcompiler")
            "system" -> appendConsole("DRX-SYS", LogSeverity.INFO, "Storage: ${storageManager.appRootDir.absolutePath} | Backend: ${userSettings.value.backendUrl.ifBlank { "DISCONNECTED" }}")
            "toolchains" -> {
                refreshToolchains()
                _uiState.value.toolchains.forEach { tc ->
                    appendConsole("DRX-TOOLCHAIN", if (tc.status.name == "INSTALLED") LogSeverity.SUCCESS else LogSeverity.WARN, "${tc.name}: ${tc.status.label} (${tc.version})")
                }
            }
            "projects" -> {
                _uiState.value.projects.forEach { p ->
                    appendConsole("DRX-PROJECT", LogSeverity.INFO, "${p.name} [${p.type.displayName}] v${p.version} (${p.lastBuildStatus.label})")
                }
            }
            "build", "compile" -> triggerRealBuild()
            "arduino" -> _uiState.update { it.copy(pendingNavigationRoute = "arduino") }
            "website" -> _uiState.update { it.copy(pendingNavigationRoute = "website_studio") }
            "editor" -> _uiState.update { it.copy(pendingNavigationRoute = "editor") }
            "settings" -> _uiState.update { it.copy(pendingNavigationRoute = "settings") }
            "history" -> {
                val hist = _uiState.value.projects.flatMap { it.buildHistory }.sortedByDescending { it.buildDate }.take(10)
                if (hist.isEmpty()) appendConsole("DRX-HISTORY", LogSeverity.INFO, "No build records yet.")
                else hist.forEach { h ->
                    appendConsole("DRX-HISTORY", if (h.status == BuildStatus.SUCCESS) LogSeverity.SUCCESS else LogSeverity.WARN, "${h.outputFileName} -> ${h.status.label} (exit=${h.exitCode}, ${h.durationMs}ms)")
                }
            }
            "diagnostics" -> {
                val diags = _uiState.value.diagnostics
                if (diags.isEmpty()) appendConsole("DRX-ANALYZER", LogSeverity.SUCCESS, "0 syntax issues detected in open files.")
                else diags.forEach { d -> appendConsole("DRX-ANALYZER", d.severity, "${d.filePath}:${d.line} - ${d.message}", d.filePath, d.line) }
            }
            "storage" -> refreshStorageStats()
            "ai" -> {
                val query = cmd.removePrefix("ai").trim()
                if (query.isNotEmpty()) sendAiMessage(query, highThinkingOverride = null)
                else appendConsole("DRX-AI", LogSeverity.WARN, "Usage: ai <your build or coding question>")
            }
            else -> appendConsole("DRX-SHELL", LogSeverity.WARN, "Unknown command '$cmd'. Type 'help' for available commands.")
        }
    }

    fun clearConsoleLogs() {
        _uiState.update { it.copy(consoleLogs = emptyList()) }
    }

    fun consumePendingNavigation() {
        _uiState.update { it.copy(pendingNavigationRoute = null) }
    }

    // --- AI Build Assistant (Firebase AI Logic + Gemini 4 Carbon High Thinking) ---
    fun toggleAiHighThinking(enabled: Boolean) {
        _uiState.update { it.copy(aiHighThinking = enabled) }
        viewModelScope.launch { prefsRepo.setHighThinkingDefault(enabled) }
    }

    fun clearAiConversation() {
        aiHistory.clear()
        _uiState.update {
            it.copy(
                aiMessages = listOf(
                    AiChatMessage(
                        isUser = false,
                        text = "Conversation cleared. Ask any compiler, NDK, Pawn, Arduino, Gradle, or code architecture question.",
                        modelUsed = "DRX System"
                    )
                ),
                aiStreamingText = ""
            )
        }
    }

    fun askAiToAnalyzeActiveContext(extraPrompt: String? = null) {
        val project = _uiState.value.activeProject
        val activeTab = _uiState.value.openTabs.firstOrNull { it.relativePath == _uiState.value.activeTabPath }
        val recentErrors = _uiState.value.consoleLogs.filter { it.severity == LogSeverity.ERROR }.takeLast(6)
            .joinToString("\n") { "[${it.tag}] ${it.message}" }
        val diags = _uiState.value.diagnostics.joinToString("\n") { "${it.filePath}:${it.line}: ${it.message}" }

        val prompt = buildString {
            appendLine(extraPrompt ?: "Analyze my active project, diagnostics, and recent build errors. Provide exact fixes.")
            if (project != null) {
                appendLine("Project: ${project.name} (${project.type.displayName}), Output: ${project.buildConfig.outputFormat.extension}, ABI: ${project.buildConfig.architecture.abi}")
            }
            if (recentErrors.isNotBlank()) appendLine("Recent Errors:\n$recentErrors")
            if (diags.isNotBlank()) appendLine("Static Diagnostics:\n$diags")
            if (activeTab != null) {
                appendLine("Active File (${activeTab.relativePath}):\n```${activeTab.language.displayName}\n${activeTab.content.take(3000)}\n```")
            }
        }
        sendAiMessage(prompt, highThinkingOverride = true)
    }

    fun sendAiMessage(userText: String, highThinkingOverride: Boolean? = null) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty() || _uiState.value.aiBusy) return
        val useHigh = highThinkingOverride ?: _uiState.value.aiHighThinking

        _uiState.update {
            it.copy(
                aiMessages = it.aiMessages + AiChatMessage(isUser = true, text = trimmed),
                aiBusy = true,
                aiStreamingText = ""
            )
        }

        viewModelScope.launch {
            var activeModelLabel = ""
            try {
                val reply = aiService.streamChatTurn(
                    history = aiHistory.toList(),
                    userPrompt = trimmed,
                    useHighThinking = useHigh,
                    onModelSelected = { activeModelLabel = it },
                    onChunk = { partial ->
                        _uiState.update { it.copy(aiStreamingText = partial) }
                    }
                )
                if (reply.isNotBlank()) {
                    aiHistory.add(content("user") { text(trimmed) })
                    aiHistory.add(content("model") { text(reply) })
                    _uiState.update {
                        it.copy(
                            aiMessages = it.aiMessages + AiChatMessage(
                                isUser = false,
                                text = reply,
                                modelUsed = activeModelLabel
                            ),
                            aiBusy = false,
                            aiStreamingText = ""
                        )
                    }
                    appendConsole("DRX-AI", LogSeverity.SUCCESS, "AI response received via $activeModelLabel (${reply.length} chars)")
                } else {
                    _uiState.update {
                        it.copy(
                            aiMessages = it.aiMessages + AiChatMessage(
                                isUser = false,
                                text = "Model returned an empty response.",
                                isError = true
                            ),
                            aiBusy = false,
                            aiStreamingText = ""
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("DrxWorkspaceVM", "AI generation timed out", e)
                _uiState.update {
                    it.copy(
                        aiMessages = it.aiMessages + AiChatMessage(
                            isUser = false,
                            text = "AI request timed out. Please retry or disable High Thinking for faster responses.",
                            isError = true
                        ),
                        aiBusy = false,
                        aiStreamingText = ""
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("DrxWorkspaceVM", "AI error", e)
                val msg = e.localizedMessage ?: "AI request failed."
                appendConsole("DRX-AI", LogSeverity.ERROR, msg)
                _uiState.update {
                    it.copy(
                        aiMessages = it.aiMessages + AiChatMessage(
                            isUser = false,
                            text = "AI Error: $msg",
                            isError = true
                        ),
                        aiBusy = false,
                        aiStreamingText = ""
                    )
                }
            }
        }
    }

    // --- Storage, Preferences, Extensions ---
    fun linkSafDirectory(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                storageManager.takePersistableSafPermission(uri)
                prefsRepo.setSafTreeUri(uri.toString())
                storageManager.ensureInitialized(uri)
                refreshStorageStats()
                appendConsole("DRX-STORAGE", LogSeverity.SUCCESS, "Linked SAF storage URI: $uri")
                showToast("DRXUniversal SAF folder linked")
            }.onFailure { err ->
                appendConsole("DRX-STORAGE", LogSeverity.ERROR, "Failed to link SAF folder: ${err.message}")
                showToast("Could not link folder: ${err.message}")
            }
        }
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            val stats = storageManager.computeStorageStats(userSettings.value.safTreeUri)
            val backups = storageManager.listBackups()
            val artifacts = storageManager.listBuildArtifacts()
            _uiState.update { it.copy(storageStats = stats, backups = backups, buildArtifacts = artifacts) }
        }
    }

    fun createBackup() {
        viewModelScope.launch {
            val file = storageManager.createBackup()
            refreshStorageStats()
            appendConsole("DRX-BACKUP", LogSeverity.SUCCESS, "Created verified backup: ${file.name}")
            showToast("Backup created: ${file.name}")
        }
    }

    fun restoreBackup(file: File) {
        viewModelScope.launch {
            val (ok, msg) = storageManager.restoreBackup(file)
            if (ok) {
                val projects = storageManager.loadAllProjects()
                _uiState.update { it.copy(projects = projects) }
                projects.firstOrNull()?.let { openProject(it) }
                appendConsole("DRX-BACKUP", LogSeverity.SUCCESS, msg)
            } else {
                appendConsole("DRX-BACKUP", LogSeverity.ERROR, msg)
            }
            refreshStorageStats()
            showToast(msg)
        }
    }

    fun clearCacheOnly() {
        viewModelScope.launch {
            val freed = storageManager.clearCacheOnly()
            refreshStorageStats()
            appendConsole("DRX-STORAGE", LogSeverity.INFO, "Cleared Cache (${freed} bytes). All projects, sources, and keystores preserved.")
            showToast("Cache cleared (${freed / 1024} KB freed)")
        }
    }

    fun deleteBuildArtifact(file: File) {
        viewModelScope.launch {
            if (file.exists()) file.delete()
            refreshStorageStats()
            appendConsole("DRX-OUTPUT", LogSeverity.WARN, "Deleted build artifact ${file.name}")
        }
    }

    fun renameBuildArtifact(file: File, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            val clean = newName.trim().replace(Regex("[^A-Za-z0-9._-]"), "_")
            val target = File(file.parentFile, clean)
            if (file.exists() && !target.exists() && file.renameTo(target)) {
                refreshStorageStats()
                appendConsole("DRX-OUTPUT", LogSeverity.INFO, "Renamed output to ${target.name}")
                showToast("Renamed to ${target.name}")
            } else {
                showToast("Could not rename artifact")
            }
        }
    }

    fun exportConsoleLogsToStorage() {
        viewModelScope.launch {
            val all = _uiState.value.consoleLogs.joinToString("\n") { "[${it.timestamp}] [${it.tag}] ${it.message}" }
            val saved = storageManager.writeLogFile("SystemLogs", "drx_console", all)
            refreshStorageStats()
            showToast("Exported logs to ${saved.name}")
        }
    }

    suspend fun searchActiveProjectFiles(query: String): List<Pair<String, Int>> {
        val project = _uiState.value.activeProject ?: return emptyList()
        if (query.isBlank()) return emptyList()
        val matches = mutableListOf<Pair<String, Int>>()
        for (node in _uiState.value.projectFiles) {
            if (!node.isDirectory && !node.language.isBinaryArtifact) {
                val content = storageManager.readProjectFile(project, node.relativePath)
                content.lines().forEachIndexed { idx, line ->
                    if (line.contains(query, ignoreCase = true)) {
                        matches.add(node.relativePath to (idx + 1))
                    }
                }
            }
        }
        return matches.take(40)
    }

    fun setThemeMode(mode: DrxThemeMode) {
        viewModelScope.launch {
            prefsRepo.setThemeMode(mode)
            firestoreRepo.savePreferences(userSettings.value.copy(themeMode = mode))
        }
    }

    fun setCustomAccent(hex: Long) {
        viewModelScope.launch {
            prefsRepo.setCustomAccentHex(hex)
            firestoreRepo.savePreferences(userSettings.value.copy(customAccentHex = hex))
        }
    }

    fun setBackendUrl(url: String) {
        val clean = url.trim().trimEnd('/')
        viewModelScope.launch {
            prefsRepo.setBackendUrl(clean)
            firestoreRepo.savePreferences(userSettings.value.copy(backendUrl = clean))
            runBackendDiagnostics("all")
        }
    }

    fun setEditorFontSize(sp: Int) {
        viewModelScope.launch {
            prefsRepo.setEditorFontSize(sp)
            firestoreRepo.savePreferences(userSettings.value.copy(editorFontSizeSp = sp))
        }
    }

    fun setWordWrap(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setWordWrap(enabled)
            firestoreRepo.savePreferences(userSettings.value.copy(wordWrap = enabled))
        }
    }

    fun setShowMinimap(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setShowMinimap(enabled)
            firestoreRepo.savePreferences(userSettings.value.copy(showMinimap = enabled))
        }
    }

    fun setGitAuthor(name: String) {
        viewModelScope.launch {
            prefsRepo.setGitAuthor(name)
            firestoreRepo.savePreferences(userSettings.value.copy(gitAuthorName = name))
        }
    }

    fun toggleExtensionInstalled(id: String, install: Boolean) {
        viewModelScope.launch { prefsRepo.toggleExtensionInstalled(id, install) }
    }

    fun toggleExtensionEnabled(id: String, enable: Boolean) {
        viewModelScope.launch { prefsRepo.toggleExtensionEnabled(id, enable) }
    }

    fun catalogExtensions(settings: UserSettings): List<ExtensionPlugin> = listOf(
        ExtensionPlugin("ext_cpp_lint", "Clang-Tidy & JNI Guard", "DerreX Official", "2.1.0", "Native C/C++", "Static header & JNI signature verification for .c/.cpp/.h files.", "ext_cpp_lint" in settings.installedExtensions, "ext_cpp_lint" in settings.enabledExtensions),
        ExtensionPlugin("ext_pawn_samp", "SA-MP Pawn IntelliSense", "DRX Community", "1.8.4", "Pawn", "a_samp native completions, callback snippets, and .inc resolver.", "ext_pawn_samp" in settings.installedExtensions, "ext_pawn_samp" in settings.enabledExtensions),
        ExtensionPlugin("ext_drx_violet", "DRX Violet Pro Pack", "DerreX Official", "2.0.0", "Themes", "Enhanced violet syntax tokens and terminal badges.", "ext_drx_violet" in settings.installedExtensions, "ext_drx_violet" in settings.enabledExtensions),
        ExtensionPlugin("ext_arduino_esp", "ESP32 & AVR Board Pack", "Embedded Hub", "3.0.2", "Arduino", "Pinout presets for ESP32 DevKit, Uno, Mega, and Pico.", "ext_arduino_esp" in settings.installedExtensions, "ext_arduino_esp" in settings.enabledExtensions),
        ExtensionPlugin("ext_tailwind_studio", "Website Studio Blocks Pro", "WebWorks", "1.4.0", "Website", "Extra responsive cards, navbars, and CSS grid presets.", "ext_tailwind_studio" in settings.installedExtensions, "ext_tailwind_studio" in settings.enabledExtensions)
    )

    override fun onCleared() {
        super.onCleared()
        simTickerJob?.cancel()
        buildPollingJob?.cancel()
        activeLogSocket?.close(1000, "ViewModel cleared")
    }
}
