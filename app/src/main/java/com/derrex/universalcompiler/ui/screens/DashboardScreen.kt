package com.derrex.universalcompiler.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.derrex.universalcompiler.R
import com.derrex.universalcompiler.data.model.BuildStatus
import com.derrex.universalcompiler.data.model.DrxProject
import com.derrex.universalcompiler.data.model.ProjectType
import com.derrex.universalcompiler.data.model.ToolchainStatus
import com.derrex.universalcompiler.ui.components.BuildStatusBadge
import com.derrex.universalcompiler.ui.components.DrxGlassCard
import com.derrex.universalcompiler.ui.components.DrxSectionHeader
import com.derrex.universalcompiler.ui.components.DrxStatusPill
import com.derrex.universalcompiler.ui.navigation.DrxSection
import com.derrex.universalcompiler.ui.theme.JetBrainsMonoFontFamily
import com.derrex.universalcompiler.ui.theme.LocalDrxColors
import com.derrex.universalcompiler.ui.viewmodel.DrxWorkspaceUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    uiState: DrxWorkspaceUiState,
    onNavigate: (DrxSection) -> Unit,
    onOpenProject: (DrxProject) -> Unit,
    onNewProjectClick: () -> Unit,
    onQuickCreatePreset: (String, ProjectType) -> Unit,
    onOpenAiAssistant: () -> Unit
) {
    val c = LocalDrxColors.current
    val allBuilds = uiState.projects.flatMap { it.buildHistory }.sortedByDescending { it.buildDate }
    val successCount = allBuilds.count { it.status == BuildStatus.SUCCESS }
    val failedCount = allBuilds.count { it.status == BuildStatus.FAILED || it.status == BuildStatus.BACKEND_REQUIRED }
    val installedToolchains = uiState.toolchains.count { it.status == ToolchainStatus.INSTALLED }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgDeep),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Welcome Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .clip(RoundedCornerShape(16.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_drx_hero_1796784617860),
                    contentDescription = "DRX Workstation Hero",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(c.bgDeep.copy(alpha = 0.92f), c.bgDeep.copy(alpha = 0.58f))
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DrxStatusPill(
                                label = if (uiState.backendConnected) "WORKER ONLINE" else "LOCAL + AI READY",
                                color = if (uiState.backendConnected) c.success else c.accent
                            )
                            Text(
                                text = "v2.0.0 • DerreX",
                                color = c.textSecondary,
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }
                        Column {
                            Text(
                                text = "Welcome Back, Developer",
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Your development environment is ready.",
                                color = Color(0xFFD5D1EB),
                                fontSize = 13.sp
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onNewProjectClick,
                                colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("dashboard_new_project_btn")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("New Project", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = onOpenAiAssistant,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("dashboard_ai_btn")
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("AI Assistant", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // Statistics Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile("Projects", uiState.projects.size.toString(), Icons.Filled.FolderOpen, c.accent, Modifier.weight(1f))
                StatTile("Succeeded", successCount.toString(), Icons.Filled.CheckCircle, c.success, Modifier.weight(1f))
                StatTile("Failed", failedCount.toString(), Icons.Filled.ErrorOutline, c.error, Modifier.weight(1f))
                StatTile("Toolchains", "$installedToolchains/${uiState.toolchains.size}", Icons.Filled.Memory, c.info, Modifier.weight(1f))
            }
        }

        // 7 Quick Actions
        item {
            DrxSectionHeader(title = "Quick Actions", subtitle = "Create, import, edit, or compile directly")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    QuickActionCard("New Project", Icons.Filled.Add, c.accent, "dashboard_qa_new") {
                        onNewProjectClick()
                    }
                }
                item {
                    QuickActionCard("Open Project", Icons.Filled.FolderOpen, c.info, "dashboard_qa_open") {
                        onNavigate(DrxSection.PROJECTS)
                    }
                }
                item {
                    QuickActionCard("Import ZIP", Icons.Filled.Archive, c.accent, "dashboard_qa_zip") {
                        onNavigate(DrxSection.PROJECTS)
                    }
                }
                item {
                    QuickActionCard("New Arduino", Icons.Filled.DeveloperBoard, c.warning, "dashboard_qa_arduino") {
                        onQuickCreatePreset("DRX_Arduino_${uiState.projects.size + 1}", ProjectType.ARDUINO_SKETCH)
                        onNavigate(DrxSection.ARDUINO_STUDIO)
                    }
                }
                item {
                    QuickActionCard("New Website", Icons.Filled.Language, c.accent, "dashboard_qa_website") {
                        onQuickCreatePreset("DRX_Web_${uiState.projects.size + 1}", ProjectType.WEBSITE_PROJECT)
                        onNavigate(DrxSection.WEBSITE_STUDIO)
                    }
                }
                item {
                    QuickActionCard("Build APK", Icons.Filled.Android, c.success, "dashboard_qa_android") {
                        onNavigate(DrxSection.ANDROID_BUILDER)
                    }
                }
                item {
                    QuickActionCard("Compile Native .so", Icons.Filled.Memory, c.info, "dashboard_qa_native") {
                        onNavigate(DrxSection.NATIVE_COMPILER)
                    }
                }
            }
        }

        // Recent Projects
        item {
            DrxSectionHeader(
                title = "Recent Projects",
                subtitle = "Stored in DRXUniversal/Projects",
                trailing = {
                    OutlinedButton(
                        onClick = { onNavigate(DrxSection.PROJECTS) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text("Manage All", fontSize = 12.sp)
                    }
                }
            )
        }

        items(uiState.projects.take(5), key = { it.id }) { proj ->
            DrxGlassCard(
                onClick = {
                    onOpenProject(proj)
                    onNavigate(DrxSection.CODE_EDITOR)
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.accentMuted),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when (proj.type) {
                                    ProjectType.ARDUINO_SKETCH -> Icons.Filled.DeveloperBoard
                                    ProjectType.WEBSITE_PROJECT -> Icons.Filled.Language
                                    ProjectType.NATIVE_SO_LIBRARY, ProjectType.CLEO_AML_PLUGIN -> Icons.Filled.Memory
                                    else -> Icons.Filled.Android
                                },
                                contentDescription = proj.type.displayName,
                                tint = c.accent
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = proj.name,
                                color = c.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${proj.type.displayName} • ${proj.type.primaryLanguage}",
                                color = c.textSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    BuildStatusBadge(proj.lastBuildStatus)
                }
            }
        }

        // Recent Build Activity
        item {
            DrxSectionHeader(title = "Recent Build Activity", subtitle = "Real worker compile & diagnostic runs")
            if (allBuilds.isEmpty()) {
                DrxGlassCard {
                    Text(
                        text = "No builds executed yet. Open Build Center or connect a DRX Build Worker to compile real artifacts.",
                        color = c.textSecondary,
                        fontSize = 13.sp
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    allBuilds.take(4).forEach { rec ->
                        val dateText = SimpleDateFormat("MMM dd HH:mm", Locale.US).format(Date(rec.buildDate))
                        DrxGlassCard(onClick = { onNavigate(DrxSection.BUILD_CENTER) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rec.outputFileName, color = c.textPrimary, fontSize = 13.sp, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Medium)
                                    Text("${rec.compilerVersion} • ${rec.architecture} • $dateText", color = c.textSecondary, fontSize = 11.sp)
                                }
                                BuildStatusBadge(rec.status)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val c = LocalDrxColors.current
    DrxGlassCard(modifier = modifier) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(6.dp))
        Text(value, color = c.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily)
        Text(label, color = c.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    icon: ImageVector,
    tint: Color,
    tag: String,
    onClick: () -> Unit
) {
    val c = LocalDrxColors.current
    DrxGlassCard(
        modifier = Modifier
            .width(142.dp)
            .testTag(tag),
        onClick = onClick
    ) {
        Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(8.dp))
        Text(title, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
