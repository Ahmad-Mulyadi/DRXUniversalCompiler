package com.derrex.universalcompiler.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DeveloperBoard
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.ui.graphics.vector.ImageVector

enum class DrxSection(
    val route: String,
    val title: String,
    val shortTitle: String,
    val icon: ImageVector,
    val showInBottomBar: Boolean = false
) {
    DASHBOARD("dashboard", "Dashboard", "Home", Icons.Outlined.Dashboard, showInBottomBar = true),
    PROJECTS("projects", "My Projects", "Projects", Icons.Outlined.FolderZip, showInBottomBar = true),
    CODE_EDITOR("editor", "Code Editor", "Editor", Icons.Outlined.Code, showInBottomBar = true),
    ARDUINO_STUDIO("arduino", "Arduino Studio", "Arduino", Icons.Outlined.DeveloperBoard),
    NATIVE_COMPILER("native_compiler", "Native Compiler (.so)", "Native", Icons.Outlined.Memory),
    PAWN_COMPILER("pawn_compiler", "Pawn Compiler (.amx)", "Pawn", Icons.Outlined.AccountTree),
    ANDROID_BUILDER("android_builder", "Android Builder", "Android", Icons.Outlined.Android),
    WEBSITE_STUDIO("website_studio", "Website Studio", "Website", Icons.Outlined.Language),
    BUILD_CENTER("build_center", "Build Center", "Build", Icons.Outlined.Build, showInBottomBar = true),
    CONSOLE("console", "System Console", "Console", Icons.Outlined.Terminal, showInBottomBar = true),
    STORAGE_MANAGER("storage", "Storage Manager", "Storage", Icons.Outlined.Storage),
    TOOLCHAINS("toolchains", "Toolchain Manager", "Toolchains", Icons.Outlined.Memory),
    BACKEND_DIAGNOSTICS("backend_diagnostics", "Backend Diagnostics", "Diagnostics", Icons.Outlined.NetworkCheck),
    EXTENSIONS("extensions", "Extensions", "Extensions", Icons.Outlined.Extension),
    SETTINGS("settings", "Settings", "Settings", Icons.Outlined.Settings)
}
