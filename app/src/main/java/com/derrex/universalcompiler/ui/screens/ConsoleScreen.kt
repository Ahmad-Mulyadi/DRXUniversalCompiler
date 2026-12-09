package com.derrex.universalcompiler.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.derrex.universalcompiler.data.model.LogSeverity
import com.derrex.universalcompiler.ui.components.DrxStatusPill
import com.derrex.universalcompiler.ui.theme.JetBrainsMonoFontFamily
import com.derrex.universalcompiler.ui.theme.LocalDrxColors
import com.derrex.universalcompiler.ui.viewmodel.DrxWorkspaceUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ConsoleScreen(
    uiState: DrxWorkspaceUiState,
    onExecuteCommand: (String) -> Unit,
    onClearConsole: () -> Unit,
    onExportLogs: () -> Unit,
    onJumpToFileLine: (String, Int) -> Unit,
    onShowToast: (String) -> Unit
) {
    val c = LocalDrxColors.current
    val clipboard = LocalClipboardManager.current
    var commandInput by remember { mutableStateOf("") }
    var historyCursor by remember { mutableIntStateOf(-1) }
    var searchFilter by remember { mutableStateOf("") }
    var severityFilter by remember { mutableStateOf<LogSeverity?>(null) }
    val listState = rememberLazyListState()
    val timeLabel = remember { SimpleDateFormat("HH:mm:ss", Locale.US).format(Date()) }

    val visibleLogs = remember(uiState.consoleLogs, searchFilter, severityFilter) {
        uiState.consoleLogs.filter { entry ->
            (severityFilter == null || entry.severity == severityFilter) &&
                (searchFilter.isBlank() || entry.message.contains(searchFilter, ignoreCase = true) || entry.tag.contains(searchFilter, ignoreCase = true))
        }
    }

    LaunchedEffect(visibleLogs.size) {
        if (visibleLogs.isNotEmpty()) {
            listState.animateScrollToItem(visibleLogs.size - 1)
        }
    }

    fun stepHistory(delta: Int) {
        val hist = uiState.commandHistory
        if (hist.isEmpty()) return
        val next = if (historyCursor == -1 && delta < 0) {
            hist.lastIndex
        } else {
            (historyCursor + delta).coerceIn(-1, hist.lastIndex)
        }
        historyCursor = next
        commandInput = if (next >= 0) hist[next] else ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgDeep)
            .padding(14.dp)
    ) {
        // Console Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(c.bgSurface)
                .border(1.dp, c.borderSubtle, RoundedCornerShape(12.dp))
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("DRX SYSTEM CONSOLE", color = c.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily)
                    Text(
                        text = "SESSION: ACTIVE  |  WS: ${if (uiState.backendConnected) "CONNECTED" else "LOCAL"}  |  STATUS: READY",
                        color = c.textSecondary,
                        fontSize = 10.sp,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                }
                Row {
                    IconButton(onClick = onExportLogs, modifier = Modifier.testTag("console_export_btn")) {
                        Icon(Icons.Filled.Save, contentDescription = "Export Logs to File", tint = c.accent)
                    }
                    IconButton(onClick = {
                        val all = uiState.consoleLogs.joinToString("\n") { "[${it.timestamp}] [${it.tag}] ${it.message}" }
                        clipboard.setText(AnnotatedString(all))
                        onShowToast("Copied console logs")
                    }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Logs", tint = c.textSecondary)
                    }
                    IconButton(onClick = onClearConsole, modifier = Modifier.testTag("console_clear_btn")) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear Console", tint = c.textSecondary)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = searchFilter,
                onValueChange = { searchFilter = it },
                placeholder = { Text("Filter logs...", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(selected = severityFilter == null, onClick = { severityFilter = null }, label = { Text("ALL", fontSize = 11.sp) })
                LogSeverity.entries.forEach { sev ->
                    FilterChip(selected = severityFilter == sev, onClick = { severityFilter = sev }, label = { Text(sev.name, fontSize = 11.sp) })
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Log Output Area
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(c.bgEditor)
                .border(1.dp, c.borderSubtle, RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(visibleLogs, key = { it.id }) { log ->
                val color = when (log.severity) {
                    LogSeverity.ERROR -> c.error
                    LogSeverity.WARN -> c.warning
                    LogSeverity.SUCCESS -> c.success
                    LogSeverity.COMMAND -> c.accent
                    LogSeverity.INFO -> c.textPrimary
                }
                Text(
                    text = "[${log.timestamp}] [${log.tag}] ${log.message}",
                    color = color,
                    fontSize = 12.sp,
                    fontFamily = JetBrainsMonoFontFamily,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (log.fileRef != null && log.lineNumber != null) {
                                Modifier.clickable { onJumpToFileLine(log.fileRef, log.lineNumber) }
                            } else Modifier
                        )
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Quick Command Autocomplete Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("help", "toolchains", "projects", "build", "diagnostics", "history", "arduino", "website", "storage", "clear").forEach { cmd ->
                SuggestionChip(
                    onClick = { onExecuteCommand(cmd) },
                    label = { Text(cmd, fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily) }
                )
            }
        }

        // Command Input Prompt with Up/Down History
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DrxStatusPill("<DRX-$timeLabel>", c.accent)
            Spacer(Modifier.width(6.dp))
            OutlinedTextField(
                value = commandInput,
                onValueChange = { commandInput = it },
                placeholder = { Text("Enter command (help, toolchains, ai <q>)...", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .onPreviewKeyEvent { evt ->
                        if (evt.type == KeyEventType.KeyDown) {
                            when (evt.key) {
                                Key.DirectionUp -> { stepHistory(-1); true }
                                Key.DirectionDown -> { stepHistory(1); true }
                                else -> false
                            }
                        } else false
                    }
                    .testTag("console_cmd_input")
            )
            IconButton(onClick = { stepHistory(-1) }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.ArrowUpward, contentDescription = "Previous Command", tint = c.textSecondary, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = { stepHistory(1) }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.ArrowDownward, contentDescription = "Next Command", tint = c.textSecondary, modifier = Modifier.size(16.dp))
            }
            IconButton(
                onClick = {
                    if (commandInput.isNotBlank()) {
                        val cText = commandInput
                        commandInput = ""
                        historyCursor = -1
                        onExecuteCommand(cText)
                    }
                },
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.accent)
                    .testTag("console_send_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Execute Command", tint = androidx.compose.ui.graphics.Color.White)
            }
        }
    }
}
