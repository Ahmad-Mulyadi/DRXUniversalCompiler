package com.derrex.universalcompiler.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.MenuOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.WrapText
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.derrex.universalcompiler.data.model.LanguageProfile
import com.derrex.universalcompiler.data.model.LogSeverity
import com.derrex.universalcompiler.ui.components.DrxStatusPill
import com.derrex.universalcompiler.ui.components.SyntaxHighlighter
import com.derrex.universalcompiler.ui.theme.JetBrainsMonoFontFamily
import com.derrex.universalcompiler.ui.theme.LocalDrxColors
import com.derrex.universalcompiler.ui.viewmodel.DrxWorkspaceUiState
import kotlinx.coroutines.launch

@Composable
fun CodeEditorScreen(
    uiState: DrxWorkspaceUiState,
    editorFontSizeSp: Int,
    wordWrap: Boolean,
    showMinimap: Boolean,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onOpenFile: (String, Int?) -> Unit,
    onUpdateContent: (String) -> Unit,
    onSaveFile: () -> Unit,
    onCreateFile: (String) -> Unit,
    onDeleteFile: (String) -> Unit,
    onImportFile: (Uri, String) -> Unit,
    onSearchProject: suspend (String) -> List<Pair<String, Int>>,
    onExecuteCommand: (String) -> Unit,
    onToggleWordWrap: () -> Unit,
    onChangeFontSize: (Int) -> Unit,
    onTriggerBuild: () -> Unit,
    onAskAiFix: () -> Unit,
    onConsumeLineJump: () -> Unit
) {
    val c = LocalDrxColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activeTab = uiState.openTabs.firstOrNull { it.relativePath == uiState.activeTabPath }

    var showExplorer by remember { mutableStateOf(false) }
    var explorerTab by remember { mutableIntStateOf(0) } // 0=Files, 1=Project Search
    var projectSearchQuery by remember { mutableStateOf("") }
    var projectSearchResults by remember { mutableStateOf<List<Pair<String, Int>>>(emptyList()) }

    var showFindBar by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var showOutlineDialog by remember { mutableStateOf(false) }
    var showGoToLineDialog by remember { mutableStateOf(false) }
    var splitView by remember { mutableStateOf(false) }
    var fullscreenEditor by remember { mutableStateOf(false) }

    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var bottomPanelTab by remember { mutableIntStateOf(0) } // 0=Problems, 1=Output, 2=Terminal, 3=Hidden
    var inlineCmd by remember { mutableStateOf("") }
    val codeVerticalScroll = rememberScrollState()

    var editorFieldValue by remember(activeTab?.relativePath) {
        mutableStateOf(TextFieldValue(activeTab?.content.orEmpty()))
    }
    LaunchedEffect(activeTab?.content, activeTab?.relativePath) {
        val current = activeTab?.content.orEmpty()
        if (editorFieldValue.text != current) {
            val safeSel = editorFieldValue.selection.start.coerceIn(0, current.length)
            editorFieldValue = TextFieldValue(current, TextRange(safeSel))
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            var name = "imported_source.txt"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) name = cursor.getString(idx)
                }
            }
            onImportFile(uri, name)
        }
    }

    LaunchedEffect(uiState.pendingEditorLineJump) {
        val line = uiState.pendingEditorLineJump
        if (line != null && line > 1) {
            codeVerticalScroll.animateScrollTo(((line - 1) * 42).coerceAtLeast(0))
            onConsumeLineJump()
        }
    }

    val bracketBalanced = remember(activeTab?.content) {
        val txt = activeTab?.content.orEmpty()
        var curly = 0
        var paren = 0
        var square = 0
        txt.forEach { ch ->
            when (ch) {
                '{' -> curly++
                '}' -> curly--
                '(' -> paren++
                ')' -> paren--
                '[' -> square++
                ']' -> square--
            }
        }
        curly == 0 && paren == 0 && square == 0
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgDeep)
    ) {
        // Editor Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.bgSurface)
                .border(1.dp, c.borderSubtle)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!fullscreenEditor) {
                    IconButton(
                        onClick = { showExplorer = !showExplorer },
                        modifier = Modifier.testTag("editor_toggle_explorer")
                    ) {
                        Icon(Icons.Filled.MenuOpen, contentDescription = "Toggle File Explorer", tint = if (showExplorer) c.accent else c.textSecondary)
                    }
                }
                if (activeTab != null) {
                    DrxStatusPill(activeTab.language.displayName, c.accent)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showFindBar = !showFindBar }) {
                    Icon(Icons.Filled.Search, contentDescription = "Find & Replace", tint = if (showFindBar) c.accent else c.textSecondary)
                }
                IconButton(onClick = onToggleWordWrap) {
                    Icon(Icons.Filled.WrapText, contentDescription = "Word Wrap", tint = if (wordWrap) c.accent else c.textSecondary)
                }
                IconButton(onClick = { splitView = !splitView }, modifier = Modifier.testTag("editor_split_btn")) {
                    Icon(Icons.Filled.VerticalSplit, contentDescription = "Toggle Split View", tint = if (splitView) c.accent else c.textSecondary)
                }
                IconButton(onClick = { showOutlineDialog = true }) {
                    Icon(Icons.Filled.FindReplace, contentDescription = "Symbol Outline", tint = c.textSecondary)
                }
                IconButton(onClick = { fullscreenEditor = !fullscreenEditor }, modifier = Modifier.testTag("editor_fullscreen_btn")) {
                    Icon(
                        if (fullscreenEditor) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                        contentDescription = "Fullscreen Editor",
                        tint = if (fullscreenEditor) c.accent else c.textSecondary
                    )
                }
                IconButton(
                    onClick = onSaveFile,
                    enabled = activeTab?.isModified == true,
                    modifier = Modifier.testTag("editor_save_btn")
                ) {
                    Icon(
                        Icons.Filled.Save,
                        contentDescription = "Save File",
                        tint = if (activeTab?.isModified == true) c.warning else c.textSecondary
                    )
                }
                IconButton(onClick = onAskAiFix, modifier = Modifier.testTag("editor_ai_fix_btn")) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = "AI Error Analyzer", tint = c.accent)
                }
                Button(
                    onClick = onTriggerBuild,
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.padding(start = 2.dp).testTag("editor_build_btn")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Build", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Build", fontSize = 12.sp)
                }
            }
        }

        // Open File Tabs
        if (!fullscreenEditor && uiState.openTabs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.bgSurface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                uiState.openTabs.forEach { tab ->
                    val selected = tab.relativePath == uiState.activeTabPath
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) c.bgElevated else c.bgDeep)
                            .border(1.dp, if (selected) c.accent else c.borderSubtle, RoundedCornerShape(8.dp))
                            .clickable { onSelectTab(tab.relativePath) }
                            .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (tab.isModified) "● ${tab.fileName}" else tab.fileName,
                            color = if (selected) c.textPrimary else c.textSecondary,
                            fontSize = 12.sp,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                        IconButton(
                            onClick = { onCloseTab(tab.relativePath) },
                            modifier = Modifier.size(22.dp)
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Close Tab", tint = c.textSecondary, modifier = Modifier.size(13.dp))
                        }
                    }
                }
            }
        }

        // Language-specific snippet quick-insert bar
        if (activeTab != null && !activeTab.language.isBinaryArtifact) {
            val snippets = remember(activeTab.language) { languageSnippets(activeTab.language) }
            if (snippets.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.bgDeep)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    snippets.forEach { (label, snippet) ->
                        SuggestionChip(
                            onClick = {
                                val sel = editorFieldValue.selection.start.coerceIn(0, editorFieldValue.text.length)
                                val updated = StringBuilder(editorFieldValue.text).insert(sel, snippet).toString()
                                val nextCaret = sel + snippet.length
                                editorFieldValue = TextFieldValue(updated, TextRange(nextCaret))
                                onUpdateContent(updated)
                            },
                            label = { Text(label, fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily) }
                        )
                    }
                }
            }
        }

        // Find & Replace Bar
        if (showFindBar && activeTab != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.bgElevated)
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = findQuery,
                    onValueChange = { findQuery = it },
                    placeholder = { Text("Find", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = replaceQuery,
                    onValueChange = { replaceQuery = it },
                    placeholder = { Text("Replace", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    if (findQuery.isNotEmpty()) {
                        onUpdateContent(activeTab.content.replace(findQuery, replaceQuery))
                    }
                }) {
                    Text("Replace All", fontSize = 11.sp)
                }
            }
        }

        // Main Workspace: Explorer + Editor + Optional Split Outline/Preview
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (showExplorer && !fullscreenEditor) {
                Column(
                    modifier = Modifier
                        .width(218.dp)
                        .fillMaxHeight()
                        .background(c.bgSurface)
                        .border(1.dp, c.borderSubtle)
                        .padding(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = explorerTab == 0, onClick = { explorerTab = 0 }, label = { Text("Files", fontSize = 11.sp) })
                        FilterChip(selected = explorerTab == 1, onClick = { explorerTab = 1 }, label = { Text("Search", fontSize = 11.sp) })
                    }
                    Spacer(Modifier.height(6.dp))
                    if (explorerTab == 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = uiState.activeProject?.name ?: "Files",
                                color = c.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Row {
                                IconButton(onClick = { showNewFileDialog = true }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Filled.Add, contentDescription = "New File", tint = c.accent, modifier = Modifier.size(16.dp))
                                }
                                IconButton(onClick = { importFileLauncher.launch(arrayOf("*/*")) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Filled.FileUpload, contentDescription = "Import File", tint = c.info, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(uiState.projectFiles, key = { it.relativePath }) { node ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable(enabled = !node.isDirectory) { onOpenFile(node.relativePath, null) }
                                        .padding(horizontal = 6.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(
                                            imageVector = if (node.isDirectory) Icons.Filled.Folder else Icons.Filled.Description,
                                            contentDescription = null,
                                            tint = if (node.isDirectory) c.warning else c.accent,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = node.relativePath,
                                            color = if (node.relativePath == uiState.activeTabPath) c.accent else c.textPrimary,
                                            fontSize = 11.sp,
                                            fontFamily = JetBrainsMonoFontFamily
                                        )
                                    }
                                    if (!node.isDirectory) {
                                        IconButton(onClick = { onDeleteFile(node.relativePath) }, modifier = Modifier.size(22.dp)) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete File", tint = c.textSecondary, modifier = Modifier.size(12.dp))
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = projectSearchQuery,
                            onValueChange = { projectSearchQuery = it },
                            placeholder = { Text("Search across project...", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    projectSearchResults = onSearchProject(projectSearchQuery)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Find Matches", fontSize = 11.sp)
                        }
                        Spacer(Modifier.height(6.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(projectSearchResults) { (filePath, line) ->
                                Text(
                                    text = "$filePath:$line",
                                    color = c.info,
                                    fontSize = 11.sp,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onOpenFile(filePath, line) }
                                        .padding(6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Code Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(c.bgEditor)
            ) {
                if (activeTab == null) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("No File Open", color = c.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Text("Tap the Explorer icon at top-left to browse or create source files.", color = c.textSecondary, fontSize = 13.sp)
                    }
                } else if (activeTab.language.isBinaryArtifact) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        DrxStatusPill("BINARY ARTIFACT (${activeTab.language.displayName})", c.warning)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "${activeTab.relativePath} is a compiled binary/library and cannot be edited or directly recompiled without source code and build configuration.",
                            color = c.textSecondary,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    val lineCount = remember(activeTab.content) { activeTab.content.count { it == '\n' } + 1 }
                    val highlightTransformation = remember(activeTab.language, c) {
                        VisualTransformation { text ->
                            TransformedText(
                                SyntaxHighlighter.highlight(text.text, activeTab.language, c),
                                OffsetMapping.Identity
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(codeVerticalScroll)
                            .padding(vertical = 10.dp)
                    ) {
                        // Line numbers gutter
                        Column(
                            modifier = Modifier
                                .width(44.dp)
                                .padding(end = 8.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            for (ln in 1..lineCount) {
                                Text(
                                    text = ln.toString(),
                                    color = c.textSecondary.copy(alpha = 0.65f),
                                    fontSize = editorFontSizeSp.sp,
                                    lineHeight = (editorFontSizeSp + 6).sp,
                                    fontFamily = JetBrainsMonoFontFamily
                                )
                            }
                        }

                        // Editable syntax-highlighted source field with auto-indentation
                        val horizModifier = if (wordWrap) Modifier.weight(1f)
                        else Modifier.weight(1f).horizontalScroll(rememberScrollState())

                        Box(modifier = horizModifier.padding(end = 12.dp)) {
                            BasicTextField(
                                value = editorFieldValue,
                                onValueChange = { nextVal ->
                                    val applied = applyAutoIndentIfNewline(editorFieldValue, nextVal)
                                    editorFieldValue = applied
                                    onUpdateContent(applied.text)
                                },
                                textStyle = TextStyle(
                                    color = c.textPrimary,
                                    fontSize = editorFontSizeSp.sp,
                                    lineHeight = (editorFontSizeSp + 6).sp,
                                    fontFamily = JetBrainsMonoFontFamily
                                ),
                                cursorBrush = SolidColor(c.accent),
                                visualTransformation = highlightTransformation,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("code_editor_input")
                            )
                        }
                    }
                }
            }

            // Optional Split Pane (Symbols / Minimap Outline)
            if ((splitView || showMinimap) && activeTab != null && !activeTab.language.isBinaryArtifact) {
                val symbols = remember(activeTab.content, activeTab.language) {
                    SyntaxHighlighter.extractSymbols(activeTab.content, activeTab.language)
                }
                Column(
                    modifier = Modifier
                        .width(142.dp)
                        .fillMaxHeight()
                        .background(c.bgSurface)
                        .border(1.dp, c.borderSubtle)
                        .padding(8.dp)
                ) {
                    Text("Outline", color = c.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    if (symbols.isEmpty()) {
                        Text("No symbols", color = c.textSecondary, fontSize = 10.sp)
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(symbols) { (sym, ln) ->
                                Text(
                                    text = "$sym :$ln",
                                    color = c.textPrimary,
                                    fontSize = 10.sp,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable {
                                            scope.launch { codeVerticalScroll.animateScrollTo(((ln - 1) * 42).coerceAtLeast(0)) }
                                        }
                                        .padding(4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Status & Diagnostics / Output / Inline Terminal Bar
        if (!fullscreenEditor) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.bgSurface)
                    .border(1.dp, c.borderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Problems (${uiState.diagnostics.size})",
                            color = if (bottomPanelTab == 0) c.accent else c.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { bottomPanelTab = if (bottomPanelTab == 0) 3 else 0 }
                        )
                        Text(
                            text = "Output (${uiState.consoleLogs.size})",
                            color = if (bottomPanelTab == 1) c.accent else c.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { bottomPanelTab = if (bottomPanelTab == 1) 3 else 1 }
                        )
                        Text(
                            text = "Terminal",
                            color = if (bottomPanelTab == 2) c.accent else c.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { bottomPanelTab = if (bottomPanelTab == 2) 3 else 2 }
                        )
                        if (activeTab != null) {
                            DrxStatusPill(
                                label = if (bracketBalanced) "{ } OK" else "{ } UNBALANCED",
                                color = if (bracketBalanced) c.success else c.error
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Ln",
                            color = c.info,
                            fontSize = 11.sp,
                            fontFamily = JetBrainsMonoFontFamily,
                            modifier = Modifier.clickable { showGoToLineDialog = true }.padding(4.dp)
                        )
                        Text("A-", color = c.textSecondary, fontSize = 11.sp, modifier = Modifier.clickable { onChangeFontSize(editorFontSizeSp - 1) }.padding(4.dp))
                        Text("${editorFontSizeSp}sp", color = c.textPrimary, fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily)
                        Text("A+", color = c.textSecondary, fontSize = 11.sp, modifier = Modifier.clickable { onChangeFontSize(editorFontSizeSp + 1) }.padding(4.dp))
                    }
                }

                if (bottomPanelTab != 3) {
                    if (bottomPanelTab == 2) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(118.dp)
                                .background(c.bgDeep)
                                .padding(8.dp)
                        ) {
                            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                items(uiState.consoleLogs.takeLast(12).reversed()) { log ->
                                    Text(
                                        text = "[${log.tag}] ${log.message}",
                                        color = when (log.severity) {
                                            LogSeverity.ERROR -> c.error
                                            LogSeverity.WARN -> c.warning
                                            LogSeverity.SUCCESS -> c.success
                                            LogSeverity.COMMAND -> c.accent
                                            LogSeverity.INFO -> c.textSecondary
                                        },
                                        fontSize = 11.sp,
                                        fontFamily = JetBrainsMonoFontFamily
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = inlineCmd,
                                    onValueChange = { inlineCmd = it },
                                    placeholder = { Text("drx> command (help, build, diagnostics)...", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = {
                                    if (inlineCmd.isNotBlank()) {
                                        onExecuteCommand(inlineCmd)
                                        inlineCmd = ""
                                    }
                                }) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Run Command", tint = c.accent)
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .background(c.bgDeep)
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (bottomPanelTab == 0) {
                                if (uiState.diagnostics.isEmpty()) {
                                    item { Text("No syntax problems detected.", color = c.success, fontSize = 12.sp, fontFamily = JetBrainsMonoFontFamily) }
                                } else {
                                    items(uiState.diagnostics) { diag ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onOpenFile(diag.filePath, diag.line) }
                                                .padding(vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "${diag.filePath}:${diag.line} • ${diag.message}",
                                                color = if (diag.severity == LogSeverity.ERROR) c.error else c.warning,
                                                fontSize = 11.sp,
                                                fontFamily = JetBrainsMonoFontFamily
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(uiState.consoleLogs.takeLast(20).reversed()) { log ->
                                    Text(
                                        text = "[${log.timestamp}] [${log.tag}] ${log.message}",
                                        color = when (log.severity) {
                                            LogSeverity.ERROR -> c.error
                                            LogSeverity.WARN -> c.warning
                                            LogSeverity.SUCCESS -> c.success
                                            LogSeverity.COMMAND -> c.accent
                                            LogSeverity.INFO -> c.textSecondary
                                        },
                                        fontSize = 11.sp,
                                        fontFamily = JetBrainsMonoFontFamily
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewFileDialog) {
        var newPath by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text("New File in Project") },
            text = {
                OutlinedTextField(
                    value = newPath,
                    onValueChange = { newPath = it },
                    label = { Text("Relative Path") },
                    placeholder = { Text("src/utils.cpp or include/mod.inc") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newPath.isNotBlank()) {
                        onCreateFile(newPath)
                        showNewFileDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showGoToLineDialog) {
        var lineInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showGoToLineDialog = false },
            title = { Text("Go to Line") },
            text = {
                OutlinedTextField(
                    value = lineInput,
                    onValueChange = { lineInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Line Number") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val target = lineInput.toIntOrNull() ?: 1
                    showGoToLineDialog = false
                    scope.launch {
                        codeVerticalScroll.animateScrollTo(((target - 1) * 42).coerceAtLeast(0))
                    }
                }) { Text("Jump") }
            },
            dismissButton = {
                TextButton(onClick = { showGoToLineDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showOutlineDialog && activeTab != null) {
        val symbols = remember(activeTab.content, activeTab.language) {
            SyntaxHighlighter.extractSymbols(activeTab.content, activeTab.language)
        }
        AlertDialog(
            onDismissRequest = { showOutlineDialog = false },
            title = { Text("Symbols in ${activeTab.fileName}") },
            text = {
                if (symbols.isEmpty()) {
                    Text("No functions or classes extracted for ${activeTab.language.displayName}.")
                } else {
                    LazyColumn(modifier = Modifier.height(220.dp)) {
                        items(symbols) { (sym, line) ->
                            Text(
                                text = "$sym (line $line)",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 13.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showOutlineDialog = false
                                        scope.launch { codeVerticalScroll.animateScrollTo(((line - 1) * 42).coerceAtLeast(0)) }
                                    }
                                    .padding(vertical = 6.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showOutlineDialog = false }) { Text("Close") }
            }
        )
    }
}

private fun applyAutoIndentIfNewline(oldVal: TextFieldValue, newVal: TextFieldValue): TextFieldValue {
    if (newVal.text.length != oldVal.text.length + 1) return newVal
    val caret = newVal.selection.start
    if (caret <= 0 || caret > newVal.text.length || newVal.text[caret - 1] != '\n') return newVal
    val beforeNewline = newVal.text.substring(0, caret - 1)
    val prevLine = beforeNewline.substringAfterLast('\n')
    val baseIndent = prevLine.takeWhile { it == ' ' || it == '\t' }
    val trimmedPrev = prevLine.trimEnd()
    val extraIndent = if (trimmedPrev.endsWith("{") || trimmedPrev.endsWith(":")) "    " else ""
    val indentToInsert = baseIndent + extraIndent
    if (indentToInsert.isEmpty()) return newVal
    val indentedText = StringBuilder(newVal.text).insert(caret, indentToInsert).toString()
    return TextFieldValue(indentedText, TextRange(caret + indentToInsert.length))
}

private fun languageSnippets(language: LanguageProfile): List<Pair<String, String>> = when (language) {
    LanguageProfile.C, LanguageProfile.CPP -> listOf(
        "JNIEXPORT" to "extern \"C\" JNIEXPORT jstring JNICALL\nJava_com_example_nativeCall(JNIEnv* env, jobject) {\n    return env->NewStringUTF(\"OK\");\n}\n",
        "#include" to "#include <iostream>\n",
        "for()" to "for (int i = 0; i < n; ++i) {\n    \n}\n"
    )
    LanguageProfile.PAWN -> listOf(
        "public" to "public OnPlayerCommandText(playerid, cmdtext[]) {\n    return 0;\n}\n",
        "stock" to "stock SendInfo(playerid, const msg[]) {\n    SendClientMessage(playerid, -1, msg);\n}\n",
        "#include" to "#include <a_samp>\n"
    )
    LanguageProfile.ARDUINO -> listOf(
        "pinMode" to "pinMode(13, OUTPUT);\n",
        "digitalWrite" to "digitalWrite(13, HIGH);\n",
        "Serial.println" to "Serial.println(\"DRX\");\n",
        "delay" to "delay(500);\n"
    )
    LanguageProfile.KOTLIN, LanguageProfile.JAVA -> listOf(
        "fun" to "fun executeTask() {\n    \n}\n",
        "when" to "when (state) {\n    else -> Unit\n}\n"
    )
    LanguageProfile.HTML, LanguageProfile.CSS, LanguageProfile.JAVASCRIPT -> listOf(
        "<section>" to "<section class=\"card\">\n    <h2>Title</h2>\n</section>\n",
        "flex" to "display: flex;\njustify-content: space-between;\nalign-items: center;\n",
        "console.log" to "console.log('DRX Ready');\n"
    )
    else -> emptyList()
}
