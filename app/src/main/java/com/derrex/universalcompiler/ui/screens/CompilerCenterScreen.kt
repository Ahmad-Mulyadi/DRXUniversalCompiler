package com.derrex.universalcompiler.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.derrex.universalcompiler.data.model.BuildPipelineStage
import com.derrex.universalcompiler.data.model.BuildRecord
import com.derrex.universalcompiler.data.model.BuildStatus
import com.derrex.universalcompiler.data.model.BuildType
import com.derrex.universalcompiler.data.model.LogSeverity
import com.derrex.universalcompiler.data.model.OutputFormat
import com.derrex.universalcompiler.data.model.ProjectBuildConfig
import com.derrex.universalcompiler.data.model.TargetArchitecture
import com.derrex.universalcompiler.ui.components.BuildStatusBadge
import com.derrex.universalcompiler.ui.components.DrxGlassCard
import com.derrex.universalcompiler.ui.components.DrxSectionHeader
import com.derrex.universalcompiler.ui.components.formatBytesHuman
import com.derrex.universalcompiler.ui.navigation.DrxSection
import com.derrex.universalcompiler.ui.theme.JetBrainsMonoFontFamily
import com.derrex.universalcompiler.ui.theme.LocalDrxColors
import com.derrex.universalcompiler.ui.viewmodel.DrxWorkspaceUiState
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CompilerCenterScreen(
    section: DrxSection,
    uiState: DrxWorkspaceUiState,
    onUpdateBuildConfig: ((ProjectBuildConfig) -> ProjectBuildConfig) -> Unit,
    onStartBuild: (compilerOverride: String?, outputFormatOverride: OutputFormat?) -> Unit,
    onCancelBuild: () -> Unit,
    onDownloadBuildRecord: (BuildRecord) -> Unit,
    onRenameArtifact: (File, String) -> Unit,
    onDeleteArtifact: (File) -> Unit,
    onShowToast: (String) -> Unit,
    onNavigateToToolchains: () -> Unit,
    onOpenFileAtLine: (String, Int) -> Unit,
    onAskAiAnalyze: () -> Unit
) {
    val c = LocalDrxColors.current
    val context = LocalContext.current
    val project = uiState.activeProject
    val cfg = project?.buildConfig ?: ProjectBuildConfig()

    // Ephemeral in-memory only keystore password (NEVER persisted or logged!)
    var ephemeralKeystorePass by remember { mutableStateOf("") }
    var renamingArtifact by remember { mutableStateOf<File?>(null) }
    var pendingExportArtifact by remember { mutableStateOf<File?>(null) }

    val exportArtifactLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri: Uri? ->
        val src = pendingExportArtifact
        if (uri != null && src != null && src.exists()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    src.inputStream().use { it.copyTo(out) }
                }
                onShowToast("Exported ${src.name}")
            }.onFailure {
                onShowToast("Export failed: ${it.message}")
            }
        }
        pendingExportArtifact = null
    }

    val screenTitle = when (section) {
        DrxSection.NATIVE_COMPILER -> "Native Library Builder (.so)"
        DrxSection.PAWN_COMPILER -> "Pawn Compiler (.pwn -> .amx)"
        DrxSection.ANDROID_BUILDER -> "Android APK / AAB Builder"
        else -> "DRX Build Center"
    }

    val forcedFormat = when (section) {
        DrxSection.NATIVE_COMPILER -> OutputFormat.SO
        DrxSection.PAWN_COMPILER -> OutputFormat.AMX
        else -> null
    }

    val forcedCompiler = when (section) {
        DrxSection.NATIVE_COMPILER -> "clang"
        DrxSection.PAWN_COMPILER -> "pawncc"
        DrxSection.ANDROID_BUILDER -> "gradle"
        else -> null
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgDeep),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            DrxSectionHeader(
                title = screenTitle,
                subtitle = if (project != null) "Active Project: ${project.name} (${project.type.displayName})" else "Select a project first",
                trailing = { BuildStatusBadge(uiState.activeBuildStatus) }
            )
        }

        // Honest Worker Status Alert when disconnected
        if (!uiState.backendConnected) {
            item {
                DrxGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, contentDescription = "Worker Disconnected", tint = c.warning)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Remote DRX Build Worker Not Connected", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "Real .apk, .aab, .so, and .amx compilation runs on a Linux/Docker DRX Build Worker (Clang, NDK, Gradle, PawnCC). Local static diagnostics run on-device; no fake binaries are ever produced.",
                                color = c.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onNavigateToToolchains) {
                        Text("Open Backend Diagnostics & Cloud Setup", fontSize = 12.sp)
                    }
                }
            }
        }

        // Configuration Card
        if (project != null) {
            item {
                DrxGlassCard {
                    Text("Build Configuration", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(10.dp))

                    if (forcedFormat == null) {
                        Text("Output Format", color = c.textSecondary, fontSize = 12.sp)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(OutputFormat.APK, OutputFormat.AAB, OutputFormat.SO, OutputFormat.AMX, OutputFormat.ZIP).forEach { fmt ->
                                FilterChip(
                                    selected = cfg.outputFormat == fmt,
                                    onClick = { onUpdateBuildConfig { it.copy(outputFormat = fmt) } },
                                    label = { Text(fmt.label, fontSize = 12.sp) }
                                )
                            }
                        }
                    }

                    Text("Build Type", color = c.textSecondary, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BuildType.entries.forEach { bt ->
                            FilterChip(
                                selected = cfg.buildType == bt,
                                onClick = { onUpdateBuildConfig { it.copy(buildType = bt) } },
                                label = { Text(bt.label, fontSize = 12.sp) }
                            )
                        }
                    }

                    if (section != DrxSection.PAWN_COMPILER) {
                        Text("Target Architecture (ABI)", color = c.textSecondary, fontSize = 12.sp)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TargetArchitecture.entries.forEach { arch ->
                                FilterChip(
                                    selected = cfg.architecture == arch,
                                    onClick = { onUpdateBuildConfig { it.copy(architecture = arch) } },
                                    label = { Text(arch.abi, fontSize = 12.sp, fontFamily = JetBrainsMonoFontFamily) }
                                )
                            }
                        }
                    }

                    if (section == DrxSection.NATIVE_COMPILER || section == DrxSection.BUILD_CENTER) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = cfg.cppStandard,
                                onValueChange = { val v = it; onUpdateBuildConfig { c2 -> c2.copy(cppStandard = v) } },
                                label = { Text("C++ Std") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = cfg.optimizationLevel,
                                onValueChange = { val v = it; onUpdateBuildConfig { c2 -> c2.copy(optimizationLevel = v) } },
                                label = { Text("Opt Level") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (section == DrxSection.PAWN_COMPILER) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("SA-MP Gamemode Preset (-;+ -(+ -d3)", color = c.textPrimary, fontSize = 13.sp)
                                Text("Enables a_samp include resolution & debug symbols", color = c.textSecondary, fontSize = 11.sp)
                            }
                            Switch(
                                checked = cfg.sampPreset,
                                onCheckedChange = { checked -> onUpdateBuildConfig { it.copy(sampPreset = checked) } }
                            )
                        }
                    }

                    if (section == DrxSection.ANDROID_BUILDER) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = cfg.minSdk.toString(),
                                onValueChange = { v -> v.toIntOrNull()?.let { m -> onUpdateBuildConfig { it.copy(minSdk = m) } } },
                                label = { Text("Min SDK") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = cfg.targetSdk.toString(),
                                onValueChange = { v -> v.toIntOrNull()?.let { t -> onUpdateBuildConfig { it.copy(targetSdk = t) } } },
                                label = { Text("Target SDK") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (cfg.buildType == BuildType.RELEASE) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = cfg.keystoreAlias,
                                onValueChange = { v -> onUpdateBuildConfig { it.copy(keystoreAlias = v, signed = v.isNotBlank()) } },
                                label = { Text("Keystore Alias (Release Signing)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = ephemeralKeystorePass,
                                onValueChange = { ephemeralKeystorePass = it },
                                label = { Text("Keystore Password (Memory-only, never logged)") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onStartBuild(forcedCompiler, forcedFormat) },
                            enabled = !uiState.activeBuildStatus.isInProgress,
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                            modifier = Modifier.weight(1f).testTag("build_start_btn")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Start Build", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (uiState.activeBuildStatus.isInProgress) uiState.activeBuildStatus.label else "Start Build")
                        }
                        if (uiState.activeBuildStatus.isInProgress) {
                            OutlinedButton(onClick = onCancelBuild, modifier = Modifier.testTag("build_cancel_btn")) {
                                Icon(Icons.Filled.Cancel, contentDescription = "Cancel", tint = c.error, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Cancel", color = c.error)
                            }
                        } else {
                            OutlinedButton(onClick = onAskAiAnalyze, modifier = Modifier.testTag("build_ai_analyze_btn")) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = "AI Analyze", tint = c.accent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("AI Analyze")
                            }
                        }
                    }
                }
            }
        }

        // Real 11-Stage Pipeline Progress
        item {
            DrxGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Build Pipeline (Cloud Build Stages)", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    if (!uiState.activeBuildJobId.isNullOrBlank()) {
                        Text("Job: ${uiState.activeBuildJobId.take(12)}", color = c.info, fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily)
                    }
                }
                Spacer(Modifier.height(8.dp))
                val progress = if (uiState.activeBuildStatus == BuildStatus.IDLE) 0f
                else uiState.activeBuildStage.stepNumber / 11f
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                    color = if (uiState.activeBuildStatus == BuildStatus.FAILED || uiState.activeBuildStatus == BuildStatus.BACKEND_REQUIRED) c.error else c.accent
                )
                Spacer(Modifier.height(10.dp))
                BuildPipelineStage.entries.forEach { stage ->
                    val reached = uiState.activeBuildStatus != BuildStatus.IDLE && stage.stepNumber <= uiState.activeBuildStage.stepNumber
                    val active = uiState.activeBuildStatus.isInProgress && stage == uiState.activeBuildStage
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (reached) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = when {
                                active -> c.info
                                reached -> c.success
                                else -> c.textSecondary.copy(alpha = 0.45f)
                            },
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${stage.stepNumber}. ${stage.title}",
                            color = if (reached || active) c.textPrimary else c.textSecondary,
                            fontSize = 12.sp,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                }
            }
        }

        // Clickable Error Diagnostics -> Jump straight to file & line
        if (uiState.diagnostics.isNotEmpty()) {
            item {
                DrxGlassCard {
                    Text("Diagnostics (Tap to jump to line)", color = c.error, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    uiState.diagnostics.forEach { diag ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onOpenFileAtLine(diag.filePath, diag.line) }
                                .padding(vertical = 5.dp)
                        ) {
                            Text(
                                text = "${diag.filePath}:${diag.line} — ${diag.message}",
                                color = if (diag.severity == LogSeverity.ERROR) c.error else c.warning,
                                fontSize = 12.sp,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }
                    }
                }
            }
        }

        // Build History for Active Project
        if (project != null && project.buildHistory.isNotEmpty()) {
            item {
                DrxSectionHeader(title = "Build History", subtitle = "Exit codes & duration logs")
            }
            items(project.buildHistory.take(8), key = { it.id }) { rec ->
                val dateStr = SimpleDateFormat("MMM dd HH:mm:ss", Locale.US).format(Date(rec.buildDate))
                DrxGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.outputFileName, color = c.textPrimary, fontSize = 12.sp, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold)
                            Text("${rec.compilerVersion} • ${rec.architecture} • exit=${rec.exitCode} • ${rec.durationMs}ms • $dateStr", color = c.textSecondary, fontSize = 10.sp)
                            if (rec.errorSummary.isNotBlank() && rec.status != BuildStatus.SUCCESS) {
                                Text(rec.errorSummary, color = c.error, fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily)
                            }
                        }
                        if (rec.status == BuildStatus.SUCCESS) {
                            IconButton(onClick = { onDownloadBuildRecord(rec) }) {
                                Icon(Icons.Filled.Download, contentDescription = "Download Artifact", tint = c.accent)
                            }
                        }
                        BuildStatusBadge(rec.status)
                    }
                }
            }
        }

        // Output Manager (DRXUniversal/Builds)
        item {
            DrxSectionHeader(title = "Output Manager", subtitle = "Validated build artifacts in DRXUniversal/Builds")
        }
        if (uiState.buildArtifacts.isEmpty()) {
            item {
                DrxGlassCard {
                    Text("No compiled artifacts saved yet.", color = c.textSecondary, fontSize = 13.sp)
                }
            }
        } else {
            items(uiState.buildArtifacts, key = { it.absolutePath }) { file ->
                DrxGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(file.name, color = c.textPrimary, fontSize = 13.sp, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold)
                            Text("${file.parentFile?.name} • ${formatBytesHuman(file.length())}", color = c.textSecondary, fontSize = 11.sp)
                        }
                        Row {
                            IconButton(onClick = { renamingArtifact = file }) {
                                Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = "Rename Output", tint = c.info)
                            }
                            IconButton(onClick = {
                                pendingExportArtifact = file
                                exportArtifactLauncher.launch(file.name)
                            }) {
                                Icon(Icons.Filled.IosShare, contentDescription = "Export Output", tint = c.accent)
                            }
                            IconButton(onClick = { onDeleteArtifact(file) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete Output", tint = c.error)
                            }
                        }
                    }
                }
            }
        }
    }

    renamingArtifact?.let { target ->
        var newName by remember { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renamingArtifact = null },
            title = { Text("Rename Build Output") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Artifact Filename") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameArtifact(target, newName)
                    renamingArtifact = null
                }) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { renamingArtifact = null }) { Text("Cancel") }
            }
        )
    }
}
