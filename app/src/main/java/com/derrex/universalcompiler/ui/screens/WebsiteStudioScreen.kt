package com.derrex.universalcompiler.ui.screens

import android.annotation.SuppressLint
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.derrex.universalcompiler.data.model.WebBlockElement
import com.derrex.universalcompiler.data.model.WebBlockType
import com.derrex.universalcompiler.ui.components.DrxGlassCard
import com.derrex.universalcompiler.ui.components.DrxSectionHeader
import com.derrex.universalcompiler.ui.components.DrxStatusPill
import com.derrex.universalcompiler.ui.theme.JetBrainsMonoFontFamily
import com.derrex.universalcompiler.ui.theme.LocalDrxColors
import com.derrex.universalcompiler.ui.viewmodel.DrxWorkspaceUiState

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebsiteStudioScreen(
    uiState: DrxWorkspaceUiState,
    combinedHtml: String,
    onAddBlock: (WebBlockType) -> Unit,
    onUpdateBlock: (WebBlockElement) -> Unit,
    onDuplicateBlock: (String) -> Unit,
    onRemoveBlock: (String) -> Unit,
    onMoveBlock: (String, Int) -> Unit,
    onApplyTemplate: (String) -> Unit,
    onSetViewport: (String) -> Unit,
    onRefreshPreview: () -> Unit,
    onWebConsoleMessage: (String) -> Unit,
    onClearWebConsole: () -> Unit,
    onExportSingleHtml: () -> Unit,
    onExportProject: () -> Unit,
    onDeployBundle: (String) -> Unit,
    onOpenCodeEditor: () -> Unit
) {
    val c = LocalDrxColors.current
    var modeTab by remember { mutableIntStateOf(0) } // 0=Visual Builder, 1=Live Preview, 2=Templates & Export
    var editingBlock by remember { mutableStateOf<WebBlockElement?>(null) }
    var zoomPercent by remember { mutableIntStateOf(100) }
    var fullscreenPreview by remember { mutableStateOf(false) }
    var deployEndpointInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgDeep)
            .padding(16.dp)
    ) {
        DrxSectionHeader(
            title = "DRX Website Studio",
            subtitle = "Synchronized Visual Block Builder, Code Mode & Live WebView",
            trailing = {
                OutlinedButton(onClick = onOpenCodeEditor) {
                    Text("Code Mode", fontSize = 12.sp)
                }
            }
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Visual Builder", "Live Preview", "Templates & Deploy").forEachIndexed { idx, label ->
                FilterChip(
                    selected = modeTab == idx,
                    onClick = { modeTab = idx },
                    label = { Text(label, fontSize = 12.sp) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        when (modeTab) {
            0 -> {
                // Element Palette
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WebBlockType.entries.forEach { type ->
                        OutlinedButton(
                            onClick = { onAddBlock(type) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(type.label, fontSize = 11.sp)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.webBlocks, key = { it.id }) { block ->
                        DrxGlassCard(onClick = { editingBlock = block }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    DrxStatusPill(block.type.label, c.accent)
                                    Spacer(Modifier.height(4.dp))
                                    Text(block.text, color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    if (block.subText.isNotBlank()) {
                                        Text(block.subText, color = c.textSecondary, fontSize = 12.sp)
                                    }
                                    Text(
                                        text = "Size ${block.fontSizePx}px • Pad ${block.paddingPx}px • Align ${block.alignment}",
                                        color = c.textSecondary,
                                        fontSize = 10.sp,
                                        fontFamily = JetBrainsMonoFontFamily
                                    )
                                }
                                Row {
                                    IconButton(onClick = { onDuplicateBlock(block.id) }) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate Block", tint = c.info)
                                    }
                                    IconButton(onClick = { onMoveBlock(block.id, -1) }) {
                                        Icon(Icons.Filled.ArrowUpward, contentDescription = "Move Up", tint = c.textSecondary)
                                    }
                                    IconButton(onClick = { onMoveBlock(block.id, 1) }) {
                                        Icon(Icons.Filled.ArrowDownward, contentDescription = "Move Down", tint = c.textSecondary)
                                    }
                                    IconButton(onClick = { onRemoveBlock(block.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete Block", tint = c.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Mobile", "Tablet", "Laptop", "Desktop").forEach { vp ->
                            FilterChip(
                                selected = uiState.webViewport == vp,
                                onClick = { onSetViewport(vp) },
                                label = { Text(vp, fontSize = 11.sp) }
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { zoomPercent = (zoomPercent - 15).coerceAtLeast(60) }) {
                            Text("-", color = c.textSecondary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("${zoomPercent}%", color = c.textPrimary, fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily)
                        IconButton(onClick = { zoomPercent = (zoomPercent + 15).coerceAtMost(150) }) {
                            Text("+", color = c.textSecondary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = { fullscreenPreview = true }, modifier = Modifier.testTag("web_preview_fullscreen")) {
                            Icon(Icons.Filled.Fullscreen, contentDescription = "Fullscreen Preview", tint = c.textSecondary)
                        }
                        IconButton(onClick = onRefreshPreview, modifier = Modifier.testTag("web_preview_refresh")) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh Preview", tint = c.accent)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                val maxWidthDp = when (uiState.webViewport) {
                    "Mobile" -> 380.dp
                    "Tablet" -> 640.dp
                    "Laptop" -> 960.dp
                    else -> 1280.dp
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = maxWidthDp)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, c.borderSubtle, RoundedCornerShape(12.dp))
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.textZoom = zoomPercent
                                    webViewClient = WebViewClient()
                                    webChromeClient = object : WebChromeClient() {
                                        override fun onConsoleMessage(msg: ConsoleMessage): Boolean {
                                            onWebConsoleMessage("[${msg.messageLevel().name}] L${msg.lineNumber()}: ${msg.message()}")
                                            return true
                                        }
                                    }
                                }
                            },
                            update = { webView ->
                                webView.settings.textZoom = zoomPercent
                                webView.loadDataWithBaseURL(null, combinedHtml, "text/html", "UTF-8", null)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                // JS Console output viewer
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(86.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.bgEditor)
                        .border(1.dp, c.borderSubtle, RoundedCornerShape(8.dp))
                        .padding(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("JS Console (${uiState.webConsoleLogs.size})", color = c.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        IconButton(onClick = onClearWebConsole, modifier = Modifier.size(20.dp)) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear JS Console", tint = c.textSecondary, modifier = Modifier.size(14.dp))
                        }
                    }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (uiState.webConsoleLogs.isEmpty()) {
                            item { Text("No console errors or logs.", color = c.textSecondary, fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily) }
                        } else {
                            items(uiState.webConsoleLogs.takeLast(10)) { line ->
                                Text(line, color = c.textPrimary, fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily)
                            }
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        DrxGlassCard {
                            Text("Website Templates (10 Presets)", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(8.dp))
                            val templates = listOf(
                                "Portfolio",
                                "Business Landing Page",
                                "Personal Website",
                                "Dashboard",
                                "Blog",
                                "Documentation",
                                "Product Showcase",
                                "Game Community",
                                "Developer Portfolio",
                                "Coming Soon Page"
                            )
                            templates.forEach { tpl ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(tpl, color = c.textPrimary, fontSize = 13.sp)
                                    OutlinedButton(onClick = { onApplyTemplate(tpl) }) {
                                        Text("Apply", fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        DrxGlassCard {
                            Text("Export HTML / ZIP", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text("Export standalone HTML or full HTML/CSS/JS bundle to DRXUniversal/Exports.", color = c.textSecondary, fontSize = 12.sp)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onExportSingleHtml,
                                    modifier = Modifier.weight(1f).testTag("web_export_html_btn")
                                ) {
                                    Text("Export HTML", fontSize = 12.sp)
                                }
                                Button(
                                    onClick = onExportProject,
                                    colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                                    modifier = Modifier.weight(1f).testTag("web_export_zip_btn")
                                ) {
                                    Text("Export ZIP", fontSize = 12.sp)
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
                                Text("HTTP Deployment Adapter", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                DrxStatusPill(
                                    label = if (uiState.webDeployStatus.startsWith("Deployed")) "LIVE" else "LOCAL",
                                    color = if (uiState.webDeployStatus.startsWith("Deployed")) c.success else c.warning
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(uiState.webDeployStatus, color = c.textSecondary, fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = deployEndpointInput,
                                onValueChange = { deployEndpointInput = it },
                                label = { Text("Deploy Webhook / Server URL") },
                                placeholder = { Text("https://deploy.example.com/upload") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = { onDeployBundle(deployEndpointInput) },
                                colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                                modifier = Modifier.fillMaxWidth().testTag("web_deploy_btn")
                            ) {
                                Icon(Icons.Filled.CloudUpload, contentDescription = "Deploy Website", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Deploy Website Bundle", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (fullscreenPreview) {
        Dialog(
            onDismissRequest = { fullscreenPreview = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(modifier = Modifier.fillMaxSize().background(c.bgDeep)) {
                Row(
                    modifier = Modifier.fillMaxWidth().background(c.bgSurface).padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Fullscreen Live Preview (${uiState.webViewport})", color = c.textPrimary, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { fullscreenPreview = false }) { Text("Exit") }
                }
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.textZoom = zoomPercent
                            webViewClient = WebViewClient()
                        }
                    },
                    update = { it.loadDataWithBaseURL(null, combinedHtml, "text/html", "UTF-8", null) },
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }
        }
    }

    editingBlock?.let { blk ->
        var text by remember { mutableStateOf(blk.text) }
        var subText by remember { mutableStateOf(blk.subText) }
        var bgHex by remember { mutableStateOf(blk.backgroundColorHex) }
        var fgHex by remember { mutableStateOf(blk.textColorHex) }
        var fontSize by remember { mutableIntStateOf(blk.fontSizePx) }
        var paddingPx by remember { mutableIntStateOf(blk.paddingPx) }
        var alignment by remember { mutableStateOf(blk.alignment) }

        AlertDialog(
            onDismissRequest = { editingBlock = null },
            title = { Text("Edit ${blk.type.label}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Primary Text") })
                    OutlinedTextField(value = subText, onValueChange = { subText = it }, label = { Text("Subtitle / Links") })
                    OutlinedTextField(value = bgHex, onValueChange = { bgHex = it }, label = { Text("Background Hex") })
                    OutlinedTextField(value = fgHex, onValueChange = { fgHex = it }, label = { Text("Text Hex") })
                    Text("Font Size: ${fontSize}px", fontSize = 12.sp)
                    Slider(value = fontSize.toFloat(), onValueChange = { fontSize = it.toInt() }, valueRange = 12f..42f)
                    Text("Padding: ${paddingPx}px", fontSize = 12.sp)
                    Slider(value = paddingPx.toFloat(), onValueChange = { paddingPx = it.toInt() }, valueRange = 4f..40f)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("left", "center", "right").forEach { align ->
                            FilterChip(selected = alignment == align, onClick = { alignment = align }, label = { Text(align, fontSize = 11.sp) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateBlock(
                        blk.copy(
                            text = text,
                            subText = subText,
                            backgroundColorHex = bgHex,
                            textColorHex = fgHex,
                            fontSizePx = fontSize,
                            paddingPx = paddingPx,
                            alignment = alignment
                        )
                    )
                    editingBlock = null
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { editingBlock = null }) { Text("Cancel") }
            }
        )
    }
}
