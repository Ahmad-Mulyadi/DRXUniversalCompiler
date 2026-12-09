package com.derrex.universalcompiler.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.derrex.universalcompiler.data.storage.DrxStorageManager
import com.derrex.universalcompiler.ui.components.DrxGlassCard
import com.derrex.universalcompiler.ui.components.DrxSectionHeader
import com.derrex.universalcompiler.ui.components.DrxStatusPill
import com.derrex.universalcompiler.ui.components.formatBytesHuman
import com.derrex.universalcompiler.ui.theme.JetBrainsMonoFontFamily
import com.derrex.universalcompiler.ui.theme.LocalDrxColors
import com.derrex.universalcompiler.ui.viewmodel.DrxWorkspaceUiState
import java.io.File

@Composable
fun StorageManagerScreen(
    uiState: DrxWorkspaceUiState,
    onLinkSafUri: (Uri) -> Unit,
    onRefreshStats: () -> Unit,
    onCreateBackup: () -> Unit,
    onRestoreBackup: (File) -> Unit,
    onClearCache: () -> Unit
) {
    val c = LocalDrxColors.current
    val stats = uiState.storageStats

    val safFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) onLinkSafUri(uri)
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
                title = "DRXUniversal Storage Manager",
                subtitle = "SAF Persistable URI + App External Storage",
                trailing = {
                    OutlinedButton(onClick = onRefreshStats) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Scan", fontSize = 12.sp)
                    }
                }
            )
        }

        item {
            DrxGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Storage Location", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    DrxStatusPill(
                        label = if (stats?.isSafActive == true) "SAF LINKED" else "APP EXTERNAL",
                        color = if (stats?.isSafActive == true) c.success else c.info
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stats?.locationLabel ?: "Scanning...",
                    color = c.textSecondary,
                    fontSize = 11.sp,
                    fontFamily = JetBrainsMonoFontFamily
                )
                if (stats != null) {
                    Spacer(Modifier.height(10.dp))
                    StorageRow("Total DRXUniversal Used", formatBytesHuman(stats.totalUsedBytes))
                    StorageRow("Projects/", formatBytesHuman(stats.projectsBytes))
                    StorageRow("Builds/ (APK, AAB, SO, AMX)", formatBytesHuman(stats.buildsBytes))
                    StorageRow("Libraries/", formatBytesHuman(stats.librariesBytes))
                    StorageRow("Logs/", formatBytesHuman(stats.logsBytes))
                    StorageRow("Backups/", formatBytesHuman(stats.backupsBytes))
                    StorageRow("Cache/", formatBytesHuman(stats.cacheBytes))
                    StorageRow("Device Available Space", formatBytesHuman(stats.availableSpaceBytes))
                    StorageRow("Folder Hierarchy Diagnostics", if (stats.folderStructureVerified) "VERIFIED (${DrxStorageManager.REQUIRED_TREE.size} dirs)" else "REPAIR NEEDED")
                }

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { safFolderLauncher.launch(null) },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                        modifier = Modifier.weight(1f).testTag("storage_link_saf_btn")
                    ) {
                        Icon(Icons.Filled.FolderShared, contentDescription = "Choose Folder", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Link SAF Folder", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = onClearCache,
                        modifier = Modifier.weight(1f).testTag("storage_clear_cache_btn")
                    ) {
                        Icon(Icons.Filled.CleaningServices, contentDescription = "Clear Cache", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Clear Cache", fontSize = 12.sp)
                    }
                }
            }
        }

        item {
            DrxGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Verified Backups (SHA-256)", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("Creates integrity-verified ZIP snapshots in DRXUniversal/Backups", color = c.textSecondary, fontSize = 12.sp)
                    }
                    Button(
                        onClick = onCreateBackup,
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                        modifier = Modifier.testTag("storage_create_backup_btn")
                    ) {
                        Icon(Icons.Filled.Backup, contentDescription = "Create Backup", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Backup", fontSize = 12.sp)
                    }
                }
            }
        }

        items(uiState.backups, key = { it.absolutePath }) { backupFile ->
            DrxGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(backupFile.name, color = c.textPrimary, fontSize = 13.sp, fontFamily = JetBrainsMonoFontFamily)
                        Text(formatBytesHuman(backupFile.length()), color = c.textSecondary, fontSize = 11.sp)
                    }
                    OutlinedButton(onClick = { onRestoreBackup(backupFile) }) {
                        Icon(Icons.Filled.Restore, contentDescription = "Restore Backup", modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Restore", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageRow(label: String, value: String) {
    val c = LocalDrxColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = c.textSecondary, fontSize = 12.sp)
        Text(value, color = c.textPrimary, fontSize = 12.sp, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Medium)
    }
}
