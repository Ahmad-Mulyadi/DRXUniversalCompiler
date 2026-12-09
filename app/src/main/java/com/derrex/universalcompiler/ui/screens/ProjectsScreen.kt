package com.derrex.universalcompiler.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Commit
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.derrex.universalcompiler.data.model.DrxProject
import com.derrex.universalcompiler.data.model.ProjectType
import com.derrex.universalcompiler.ui.components.BuildStatusBadge
import com.derrex.universalcompiler.ui.components.DrxGlassCard
import com.derrex.universalcompiler.ui.components.DrxSectionHeader
import com.derrex.universalcompiler.ui.components.DrxStatusPill
import com.derrex.universalcompiler.ui.theme.JetBrainsMonoFontFamily
import com.derrex.universalcompiler.ui.theme.LocalDrxColors
import com.derrex.universalcompiler.ui.viewmodel.DrxWorkspaceUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProjectsScreen(
    uiState: DrxWorkspaceUiState,
    showCreateDialogInitially: Boolean = false,
    onDismissInitialDialog: () -> Unit = {},
    onCreateProject: (String, ProjectType, String) -> Unit,
    onOpenProject: (DrxProject) -> Unit,
    onRenameProject: (DrxProject, String) -> Unit,
    onDuplicateProject: (DrxProject) -> Unit,
    onDeleteProject: (DrxProject) -> Unit,
    onImportZip: (Uri, String, ProjectType) -> Unit,
    onExportZipToUri: (DrxProject, Uri) -> Unit,
    onExportToExportsDir: (DrxProject) -> Unit,
    onGitCommit: (String) -> Unit,
    onGitSwitchBranch: (String) -> Unit
) {
    val c = LocalDrxColors.current
    var showCreateDialog by remember(showCreateDialogInitially) { mutableStateOf(showCreateDialogInitially) }
    var projectToRename by remember { mutableStateOf<DrxProject?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingExportProject by remember { mutableStateOf<DrxProject?>(null) }
    var filterCategory by remember { mutableStateOf("All") }
    var gitCommitMsg by remember { mutableStateOf("") }
    var showBranchDialog by remember { mutableStateOf(false) }

    val zipImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingImportUri = uri
    }

    val zipExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val proj = pendingExportProject
        if (uri != null && proj != null) {
            onExportZipToUri(proj, uri)
        }
        pendingExportProject = null
    }

    val filteredProjects = remember(uiState.projects, filterCategory) {
        if (filterCategory == "All") uiState.projects
        else uiState.projects.filter { it.type.folderCategory == filterCategory }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgDeep),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            DrxSectionHeader(
                title = "Project Manager",
                subtitle = "Organized in DRXUniversal/Projects with project.json persistence",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { zipImportLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed")) },
                            modifier = Modifier.testTag("projects_import_zip_btn")
                        ) {
                            Icon(Icons.Filled.FileUpload, contentDescription = "Import ZIP", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Import ZIP", fontSize = 12.sp)
                        }
                        Button(
                            onClick = { showCreateDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                            modifier = Modifier.testTag("projects_create_btn")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "New Project", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New", fontSize = 12.sp)
                        }
                    }
                }
            )
        }

        // Category Filter
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("All", "Android", "Native", "Pawn", "Arduino", "Websites").forEach { cat ->
                    FilterChip(
                        selected = filterCategory == cat,
                        onClick = { filterCategory = cat },
                        label = { Text(cat, fontSize = 12.sp) }
                    )
                }
            }
        }

        // Active Project Git Version Control Card
        uiState.activeProject?.let { active ->
            item {
                DrxGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Git Version Control • ${active.name}", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("Branch: ${active.gitBranch} • ${active.gitCommits.size} commit(s)", color = c.textSecondary, fontSize = 12.sp, fontFamily = JetBrainsMonoFontFamily)
                        }
                        OutlinedButton(onClick = { showBranchDialog = true }) {
                            Text("Branch: ${active.gitBranch}", fontSize = 11.sp)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = gitCommitMsg,
                            onValueChange = { gitCommitMsg = it },
                            placeholder = { Text("Commit message...", fontSize = 12.sp) },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (gitCommitMsg.isNotBlank()) {
                                    onGitCommit(gitCommitMsg)
                                    gitCommitMsg = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                            modifier = Modifier.testTag("git_commit_btn")
                        ) {
                            Icon(Icons.Filled.Commit, contentDescription = "Commit", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Commit", fontSize = 12.sp)
                        }
                    }
                    if (active.gitCommits.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        val latest = active.gitCommits.first()
                        Text(
                            text = "HEAD [${latest.hash}] ${latest.message} (${latest.author})",
                            color = c.info,
                            fontSize = 11.sp,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                }
            }
        }

        // Project Cards
        items(filteredProjects, key = { it.id }) { proj ->
            val isActive = uiState.activeProject?.id == proj.id
            val modifiedText = SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(Date(proj.lastModified))
            DrxGlassCard(onClick = { onOpenProject(proj) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(proj.name, color = c.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            if (isActive) DrxStatusPill("ACTIVE", c.accent)
                        }
                        Spacer(Modifier.height(2.dp))
                        Text("${proj.type.displayName} • ${proj.packageName}", color = c.textSecondary, fontSize = 12.sp, fontFamily = JetBrainsMonoFontFamily)
                        Text("Path: ${proj.relativeFolder} • Updated $modifiedText", color = c.textSecondary, fontSize = 11.sp)
                    }
                    BuildStatusBadge(proj.lastBuildStatus)
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { onOpenProject(proj) },
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent)
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = "Open", modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Open Editor", fontSize = 12.sp)
                    }
                    Row {
                        IconButton(onClick = {
                            onOpenProject(proj)
                            onExportToExportsDir(proj)
                        }) {
                            Icon(Icons.Filled.IosShare, contentDescription = "Save ZIP to Exports", tint = c.textSecondary)
                        }
                        IconButton(onClick = {
                            pendingExportProject = proj
                            zipExportLauncher.launch("DRX_${proj.name}_${proj.version}.zip")
                        }) {
                            Icon(Icons.Filled.FileUpload, contentDescription = "Export ZIP via SAF", tint = c.info)
                        }
                        IconButton(onClick = {
                            projectToRename = proj
                            renameInput = proj.name
                        }) {
                            Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = "Rename", tint = c.textSecondary)
                        }
                        IconButton(onClick = { onDuplicateProject(proj) }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate", tint = c.textSecondary)
                        }
                        IconButton(onClick = { onDeleteProject(proj) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = c.error)
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateProjectDialog(
            title = "Create New Project",
            onDismiss = {
                showCreateDialog = false
                onDismissInitialDialog()
            },
            onConfirm = { name, type, pkg ->
                showCreateDialog = false
                onDismissInitialDialog()
                onCreateProject(name, type, pkg)
            }
        )
    }

    pendingImportUri?.let { uri ->
        CreateProjectDialog(
            title = "Import ZIP as Project",
            showPackageField = false,
            onDismiss = { pendingImportUri = null },
            onConfirm = { name, type, _ ->
                pendingImportUri = null
                onImportZip(uri, name, type)
            }
        )
    }

    projectToRename?.let { proj ->
        AlertDialog(
            onDismissRequest = { projectToRename = null },
            title = { Text("Rename Project") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("Project Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameProject(proj, renameInput)
                    projectToRename = null
                }) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { projectToRename = null }) { Text("Cancel") }
            }
        )
    }

    if (showBranchDialog) {
        var branchName by remember { mutableStateOf(uiState.activeProject?.gitBranch ?: "main") }
        AlertDialog(
            onDismissRequest = { showBranchDialog = false },
            title = { Text("Switch Git Branch") },
            text = {
                OutlinedTextField(
                    value = branchName,
                    onValueChange = { branchName = it },
                    label = { Text("Branch name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onGitSwitchBranch(branchName)
                    showBranchDialog = false
                }) { Text("Checkout") }
            },
            dismissButton = {
                TextButton(onClick = { showBranchDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CreateProjectDialog(
    title: String,
    showPackageField: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (String, ProjectType, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var packageName by remember { mutableStateOf("com.derrex.project") }
    var selectedType by remember { mutableStateOf(ProjectType.ANDROID_KOTLIN) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Project Name") },
                    placeholder = { Text("MyAwesomeModule") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_project_name_input")
                )
                if (showPackageField) {
                    OutlinedTextField(
                        value = packageName,
                        onValueChange = { packageName = it },
                        label = { Text("Package Name / Namespace") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text("Template:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                LazyColumn(modifier = Modifier.height(210.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(ProjectType.entries) { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text("${type.displayName} (${type.primaryLanguage})", fontSize = 12.sp) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) onConfirm(name, selectedType, packageName)
                },
                modifier = Modifier.testTag("create_project_confirm_btn")
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
