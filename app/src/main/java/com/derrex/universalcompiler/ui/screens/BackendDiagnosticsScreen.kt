package com.derrex.universalcompiler.ui.screens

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
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.derrex.universalcompiler.data.model.ServiceHealthItem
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
fun BackendDiagnosticsScreen(
    uiState: DrxWorkspaceUiState,
    backendUrl: String,
    onSaveBackendUrl: (String) -> Unit,
    onRunDiagnostics: (target: String) -> Unit,
    onExportWorkerKit: () -> Unit
) {
    val c = LocalDrxColors.current
    var urlInput by remember(backendUrl) { mutableStateOf(backendUrl) }
    val report = uiState.diagnosticsReport

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgDeep),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            DrxSectionHeader(
                title = "Backend Diagnostics",
                subtitle = "Live probe for Cloud Run API, Cloud Build, Cloud Storage, Firestore & Worker Toolchains",
                trailing = {
                    Button(
                        onClick = { onRunDiagnostics("all") },
                        enabled = !uiState.diagnosticsBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                        modifier = Modifier.testTag("run_full_diagnostics_btn")
                    ) {
                        if (uiState.diagnosticsBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                            Text("Probing...", fontSize = 12.sp)
                        } else {
                            Icon(Icons.Filled.NetworkCheck, contentDescription = "Run Full Diagnostics", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Run All", fontSize = 12.sp)
                        }
                    }
                }
            )
        }

        item {
            DrxGlassCard {
                Text("Cloud Run Backend Endpoint", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Requests authenticate with your signed-in Firebase ID token (Authorization: Bearer).",
                    color = c.textSecondary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    placeholder = { Text("https://drx-compiler-backend-xxxxx.a.run.app", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("diagnostics_backend_url_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onSaveBackendUrl(urlInput) },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                        modifier = Modifier.weight(1f).testTag("diagnostics_save_connect_btn")
                    ) {
                        Text("Save & Probe", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = onExportWorkerKit,
                        modifier = Modifier.weight(1f).testTag("diagnostics_export_kit_btn")
                    ) {
                        Text("Export Cloud Kit", fontSize = 12.sp)
                    }
                }
                if (report.checkedAtMs > 0L) {
                    Spacer(Modifier.height(6.dp))
                    val timeStr = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(report.checkedAtMs))
                    Text("Last checked: $timeStr", color = c.textSecondary, fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily)
                }
            }
        }

        item {
            ServiceHealthCard(
                item = report.backendApi,
                icon = Icons.Filled.Cloud,
                testTag = "diag_test_backend_api_btn",
                onTest = { onRunDiagnostics("backend_api") }
            )
        }

        item {
            ServiceHealthCard(
                item = report.cloudBuild,
                icon = Icons.Filled.CloudQueue,
                testTag = "diag_test_cloud_build_btn",
                onTest = { onRunDiagnostics("cloud_build") }
            )
        }

        item {
            ServiceHealthCard(
                item = report.cloudStorage,
                icon = Icons.Filled.Storage,
                testTag = "diag_test_cloud_storage_btn",
                onTest = { onRunDiagnostics("cloud_storage") }
            )
        }

        item {
            ServiceHealthCard(
                item = report.firestore,
                icon = Icons.Filled.Storage,
                testTag = "diag_test_firestore_btn",
                onTest = { onRunDiagnostics("firestore") }
            )
        }

        item {
            DrxSectionHeader(
                title = "Worker Container Toolchains",
                subtitle = "Verified binaries inside Google Cloud Build DRX worker image",
                trailing = {
                    OutlinedButton(
                        onClick = { onRunDiagnostics("toolchains") },
                        modifier = Modifier.testTag("diag_test_toolchains_btn")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Test Toolchains", modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Test", fontSize = 12.sp)
                    }
                }
            )
        }

        if (report.toolchains.isEmpty()) {
            item {
                DrxGlassCard {
                    Text(
                        "Connect a Cloud Run backend and run diagnostics to probe Clang, Android NDK, Gradle, OpenJDK, PawnCC, and Arduino CLI.",
                        color = c.textSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            items(report.toolchains, key = { it.id }) { tc ->
                ServiceHealthCard(
                    item = tc,
                    icon = Icons.Filled.Memory,
                    testTag = "diag_tc_${tc.id}",
                    onTest = { onRunDiagnostics("toolchains") }
                )
            }
        }
    }
}

@Composable
private fun ServiceHealthCard(
    item: ServiceHealthItem,
    icon: ImageVector,
    testTag: String,
    onTest: () -> Unit
) {
    val c = LocalDrxColors.current
    val pillColor = when {
        item.ok -> c.success
        item.statusLabel == "NOT TESTED" -> c.warning
        else -> c.error
    }
    DrxGlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(icon, contentDescription = item.title, tint = pillColor, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(item.title, color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = buildString {
                            append(item.category)
                            if (item.version.isNotBlank()) append(" • v${item.version}")
                            if (item.latencyMs > 0) append(" • ${item.latencyMs}ms")
                        },
                        color = c.textSecondary,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                }
            }
            DrxStatusPill(item.statusLabel, pillColor)
        }
        if (item.details.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(item.details, color = c.textSecondary, fontSize = 12.sp, fontFamily = JetBrainsMonoFontFamily)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onTest,
            modifier = Modifier.testTag(testTag)
        ) {
            Text("Test Connection", fontSize = 12.sp)
        }
    }
}
