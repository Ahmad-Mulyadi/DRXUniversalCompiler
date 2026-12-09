package com.derrex.universalcompiler.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.derrex.universalcompiler.data.model.DrxThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.drxDataStore: DataStore<Preferences> by preferencesDataStore(name = "drx_user_prefs")

data class UserSettings(
    val themeMode: DrxThemeMode = DrxThemeMode.DRX_DARK,
    val customAccentHex: Long = 0xFF8B5CF6,
    val safTreeUri: String? = null,
    val backendUrl: String = "",
    val editorFontSizeSp: Int = 13,
    val wordWrap: Boolean = false,
    val showMinimap: Boolean = true,
    val gitAuthorName: String = "DerreX",
    val installedExtensions: Set<String> = setOf("ext_cpp_lint", "ext_pawn_samp", "ext_drx_violet"),
    val enabledExtensions: Set<String> = setOf("ext_cpp_lint", "ext_pawn_samp", "ext_drx_violet"),
    val highThinkingDefault: Boolean = false
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CUSTOM_ACCENT = stringPreferencesKey("custom_accent_hex")
        val SAF_TREE_URI = stringPreferencesKey("saf_tree_uri")
        val BACKEND_URL = stringPreferencesKey("backend_url")
        val EDITOR_FONT_SIZE = intPreferencesKey("editor_font_size")
        val WORD_WRAP = booleanPreferencesKey("word_wrap")
        val SHOW_MINIMAP = booleanPreferencesKey("show_minimap")
        val GIT_AUTHOR = stringPreferencesKey("git_author")
        val INSTALLED_EXTS = stringSetPreferencesKey("installed_extensions")
        val ENABLED_EXTS = stringSetPreferencesKey("enabled_extensions")
        val HIGH_THINKING_DEFAULT = booleanPreferencesKey("high_thinking_default")
    }

    val settingsFlow: Flow<UserSettings> = context.drxDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let {
            runCatching { DrxThemeMode.valueOf(it) }.getOrNull()
        } ?: DrxThemeMode.DRX_DARK

        val customHex = prefs[Keys.CUSTOM_ACCENT]?.toLongOrNull() ?: 0xFF8B5CF6L

        UserSettings(
            themeMode = theme,
            customAccentHex = customHex,
            safTreeUri = prefs[Keys.SAF_TREE_URI]?.takeIf { it.isNotBlank() },
            backendUrl = prefs[Keys.BACKEND_URL].orEmpty(),
            editorFontSizeSp = prefs[Keys.EDITOR_FONT_SIZE] ?: 13,
            wordWrap = prefs[Keys.WORD_WRAP] ?: false,
            showMinimap = prefs[Keys.SHOW_MINIMAP] ?: true,
            gitAuthorName = prefs[Keys.GIT_AUTHOR] ?: "DerreX",
            installedExtensions = prefs[Keys.INSTALLED_EXTS] ?: setOf("ext_cpp_lint", "ext_pawn_samp", "ext_drx_violet"),
            enabledExtensions = prefs[Keys.ENABLED_EXTS] ?: setOf("ext_cpp_lint", "ext_pawn_samp", "ext_drx_violet"),
            highThinkingDefault = prefs[Keys.HIGH_THINKING_DEFAULT] ?: false
        )
    }

    suspend fun setThemeMode(mode: DrxThemeMode) {
        context.drxDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setCustomAccentHex(colorLong: Long) {
        context.drxDataStore.edit { it[Keys.CUSTOM_ACCENT] = colorLong.toString() }
    }

    suspend fun setSafTreeUri(uriString: String?) {
        context.drxDataStore.edit {
            if (uriString.isNullOrBlank()) it.remove(Keys.SAF_TREE_URI)
            else it[Keys.SAF_TREE_URI] = uriString
        }
    }

    suspend fun setBackendUrl(url: String) {
        context.drxDataStore.edit { it[Keys.BACKEND_URL] = url.trim().trimEnd('/') }
    }

    suspend fun setEditorFontSize(sizeSp: Int) {
        context.drxDataStore.edit { it[Keys.EDITOR_FONT_SIZE] = sizeSp.coerceIn(10, 24) }
    }

    suspend fun setWordWrap(enabled: Boolean) {
        context.drxDataStore.edit { it[Keys.WORD_WRAP] = enabled }
    }

    suspend fun setShowMinimap(enabled: Boolean) {
        context.drxDataStore.edit { it[Keys.SHOW_MINIMAP] = enabled }
    }

    suspend fun setGitAuthor(name: String) {
        context.drxDataStore.edit { it[Keys.GIT_AUTHOR] = name.trim().ifBlank { "DerreX" } }
    }

    suspend fun setHighThinkingDefault(enabled: Boolean) {
        context.drxDataStore.edit { it[Keys.HIGH_THINKING_DEFAULT] = enabled }
    }

    suspend fun toggleExtensionInstalled(id: String, installed: Boolean) {
        context.drxDataStore.edit { prefs ->
            val currentInst = prefs[Keys.INSTALLED_EXTS]?.toMutableSet() ?: mutableSetOf("ext_cpp_lint", "ext_pawn_samp", "ext_drx_violet")
            val currentEn = prefs[Keys.ENABLED_EXTS]?.toMutableSet() ?: mutableSetOf("ext_cpp_lint", "ext_pawn_samp", "ext_drx_violet")
            if (installed) {
                currentInst.add(id)
                currentEn.add(id)
            } else {
                currentInst.remove(id)
                currentEn.remove(id)
            }
            prefs[Keys.INSTALLED_EXTS] = currentInst
            prefs[Keys.ENABLED_EXTS] = currentEn
        }
    }

    suspend fun toggleExtensionEnabled(id: String, enabled: Boolean) {
        context.drxDataStore.edit { prefs ->
            val current = prefs[Keys.ENABLED_EXTS]?.toMutableSet() ?: mutableSetOf("ext_cpp_lint", "ext_pawn_samp", "ext_drx_violet")
            if (enabled) current.add(id) else current.remove(id)
            prefs[Keys.ENABLED_EXTS] = current
        }
    }
}
