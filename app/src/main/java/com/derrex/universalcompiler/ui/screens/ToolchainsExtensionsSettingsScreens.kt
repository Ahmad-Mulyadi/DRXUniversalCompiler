package com.derrex.universalcompiler.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.derrex.universalcompiler.data.model.DrxThemeMode
import com.derrex.universalcompiler.data.model.ExtensionPlugin
import com.derrex.universalcompiler.data.model.ToolchainStatus
import com.derrex.universalcompiler.data.preferences.UserSettings
import com.derrex.universalcompiler.ui.components.DrxGlassCard
import com.derrex.universalcompiler.ui.components.DrxSectionHeader
import com.derrex.universalcompiler.ui.components.DrxStatusPill
import com.derrex.universalcompiler.ui.theme.JetBrainsMonoFontFamily
import com.derrex.universalcompiler.ui.theme.LocalDrxColors
import com.derrex.universalcompiler.ui.viewmodel.DrxWorkspaceUiState

@Composable
fun ToolchainManagerScreen(
    uiState: DrxWorkspaceUiState,
    backendUrl: String,
    onSaveBackendUrl: (String) -> Unit,
    onRefreshToolchains: () -> Unit,
    onExportWorkerKit: () -> Unit
) {
    val c = LocalDrxColors.current
    var urlInput by remember(backendUrl) { mutableStateOf(backendUrl) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgDeep),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            DrxSectionHeader(
                title = "Toolchain Manager",
                subtitle = "Real compiler detection via DRX Linux/Docker Build Worker",
                trailing = {
                    OutlinedButton(onClick = onRefreshToolchains) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Probe Toolchains", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Probe", fontSize = 12.sp)
                    }
                }
            )
        }

        item {
            DrxGlassCard {
                Text("Build Worker Endpoint", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Connect a Linux/Docker container running the DRX Build Worker (Clang, Android NDK, Gradle, PawnCC, Arduino CLI).",
                    color = c.textSecondary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    placeholder = { Text("http://192.168.1.50:3080 or https://worker.example.com", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("toolchain_backend_url_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onSaveBackendUrl(urlInput) },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                        modifier = Modifier.weight(1f).testTag("toolchain_connect_btn")
                    ) {
                        Text("Connect & Verify", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = onExportWorkerKit,
                        modifier = Modifier.weight(1f).testTag("toolchain_export_kit_btn")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = "Export Docker Kit", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export Worker Kit", fontSize = 12.sp)
                    }
                }
            }
        }

        item {
            var showApiRef by remember { mutableStateOf(false) }
            DrxGlassCard(onClick = { showApiRef = !showApiRef }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Backend API Reference (8 Endpoints + Docker)", color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    DrxStatusPill(if (showApiRef) "HIDE" else "VIEW", c.info)
                }
                if (showApiRef) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = """
                            GET  /api/toolchains
                            POST /api/projects/import
                            POST /api/build/start
                            GET  /api/build/status/:id
                            GET  /api/build/logs/:id
                            GET  /api/build/download/:id
                            POST /api/build/cancel
                            GET  /api/build/history
                            WS   /ws/logs

                            Docker Quickstart:
                            1. Tap 'Export Worker Kit' above
                            2. Unzip drx-build-worker-kit.zip on Linux/VPS
                            3. Run: docker build -t drx-worker . && docker run -p 3080:3080 drx-worker
                        """.trimIndent(),
                        color = c.textSecondary,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                }
            }
        }

        items(uiState.toolchains, key = { it.id }) { tc ->
            val pillColor = when (tc.status) {
                ToolchainStatus.INSTALLED -> c.success
                ToolchainStatus.NOT_INSTALLED -> c.error
                ToolchainStatus.BACKEND_OFFLINE -> c.warning
                ToolchainStatus.CHECKING -> c.info
            }
            DrxGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tc.name, color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("${tc.category} • bin: ${tc.binaryName}", color = c.textSecondary, fontSize = 12.sp)
                        Text("Version: ${tc.version}", color = c.info, fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily)
                        Text("Install: ${tc.installHint}", color = c.textSecondary, fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily)
                    }
                    DrxStatusPill(tc.status.label, pillColor)
                }
            }
        }
    }
}

@Composable
fun ExtensionsScreen(
    extensions: List<ExtensionPlugin>,
    onInstallOrRemove: (String, Boolean) -> Unit,
    onToggleEnabled: (String, Boolean) -> Unit
) {
    val c = LocalDrxColors.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgDeep),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            DrxSectionHeader(
                title = "Extensions & Marketplace",
                subtitle = "Extend editor profiles, themes, and board presets"
            )
        }
        items(extensions, key = { it.id }) { ext ->
            DrxGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(ext.name, color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            DrxStatusPill(ext.category, c.accent)
                        }
                        Text("v${ext.version} • by ${ext.author}", color = c.textSecondary, fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily)
                        Spacer(Modifier.height(4.dp))
                        Text(ext.description, color = c.textSecondary, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (ext.installed) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Enabled", color = c.textSecondary, fontSize = 12.sp)
                            Spacer(Modifier.width(6.dp))
                            Switch(checked = ext.enabled, onCheckedChange = { onToggleEnabled(ext.id, it) })
                        }
                        OutlinedButton(onClick = { onInstallOrRemove(ext.id, false) }) {
                            Text("Uninstall", color = c.error, fontSize = 12.sp)
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                        Button(
                            onClick = { onInstallOrRemove(ext.id, true) },
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent)
                        ) {
                            Text("Install", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    settings: UserSettings,
    onSetThemeMode: (DrxThemeMode) -> Unit,
    onSetCustomAccent: (Long) -> Unit,
    onSetBackendUrl: (String) -> Unit,
    onSetWordWrap: (Boolean) -> Unit,
    onSetShowMinimap: (Boolean) -> Unit,
    onSetGitAuthor: (String) -> Unit
) {
    val c = LocalDrxColors.current
    var backendInput by remember(settings.backendUrl) { mutableStateOf(settings.backendUrl) }
    var gitAuthorInput by remember(settings.gitAuthorName) { mutableStateOf(settings.gitAuthorName) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgDeep),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            DrxSectionHeader("Settings", "Themes, Editor, Git & Build Server Configuration")
        }

        // Theme Selector (5 Themes)
        item {
            DrxGlassCard {
                Text("DRX Workstation Theme", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DrxThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = { Text(mode.label, fontSize = 13.sp) },
                            modifier = Modifier.fillMaxWidth().testTag("theme_chip_${mode.name}")
                        )
                    }
                }
                if (settings.themeMode == DrxThemeMode.CUSTOM) {
                    Spacer(Modifier.height(8.dp))
                    Text("Custom Accent Color", color = c.textSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(0xFF8B5CF6L, 0xFF06B6D4L, 0xFF10B981L, 0xFFF43F5EL, 0xFFF59E0BL).forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (settings.customAccentHex == hex) 3.dp else 1.dp,
                                        color = if (settings.customAccentHex == hex) c.textPrimary else c.borderSubtle,
                                        shape = CircleShape
                                    )
                                    .clickable { onSetCustomAccent(hex) }
                            )
                        }
                    }
                }
            }
        }

        // Editor Preferences
        item {
            DrxGlassCard {
                Text("Code Editor Preferences", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Word Wrap", color = c.textPrimary, fontSize = 13.sp)
                    Switch(checked = settings.wordWrap, onCheckedChange = onSetWordWrap)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Show Symbol Minimap", color = c.textPrimary, fontSize = 13.sp)
                    Switch(checked = settings.showMinimap, onCheckedChange = onSetShowMinimap)
                }
            }
        }

        // Git & Backend URL
        item {
            DrxGlassCard {
                Text("Git & Build Worker", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = gitAuthorInput,
                    onValueChange = { gitAuthorInput = it },
                    label = { Text("Git Author Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = backendInput,
                    onValueChange = { backendInput = it },
                    label = { Text("Build Worker URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        onSetGitAuthor(gitAuthorInput)
                        onSetBackendUrl(backendInput)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Configuration")
                }
            }
        }

        // App Identity Info
        item {
            DrxGlassCard {
                Text("Application Identity", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text("Product: DRX UNIVERSAL COMPILER", color = c.textSecondary, fontSize = 12.sp, fontFamily = JetBrainsMonoFontFamily)
                Text("Developer: DerreX", color = c.textSecondary, fontSize = 12.sp, fontFamily = JetBrainsMonoFontFamily)
                Text("Version: 2.0.0", color = c.textSecondary, fontSize = 12.sp, fontFamily = JetBrainsMonoFontFamily)
                Text("Package: com.derrex.universalcompiler", color = c.accent, fontSize = 12.sp, fontFamily = JetBrainsMonoFontFamily)
                Text("Storage Root: DRXUniversal/", color = c.info, fontSize = 12.sp, fontFamily = JetBrainsMonoFontFamily)
            }
        }
    }
}
