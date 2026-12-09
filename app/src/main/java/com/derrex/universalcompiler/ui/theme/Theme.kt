package com.derrex.universalcompiler.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.derrex.universalcompiler.data.model.DrxThemeMode

val LocalDrxColors = staticCompositionLocalOf { DrxDarkTokens }

@Composable
fun DrxUniversalTheme(
    themeMode: DrxThemeMode = DrxThemeMode.DRX_DARK,
    customAccentColor: Color = Color(0xFF8B5CF6),
    content: @Composable () -> Unit
) {
    val tokens = when (themeMode) {
        DrxThemeMode.DRX_DARK -> DrxDarkTokens
        DrxThemeMode.DRX_MIDNIGHT_PURPLE -> DrxMidnightPurpleTokens
        DrxThemeMode.DRX_GRAPHITE -> DrxGraphiteTokens
        DrxThemeMode.DRX_LIGHT -> DrxLightTokens
        DrxThemeMode.CUSTOM -> DrxDarkTokens.copy(
            accent = customAccentColor,
            accentMuted = customAccentColor.copy(alpha = 0.28f),
            syntaxKeyword = customAccentColor
        )
    }

    val colorScheme = if (themeMode.isLight) {
        lightColorScheme(
            primary = tokens.accent,
            onPrimary = Color.White,
            primaryContainer = tokens.accentMuted,
            onPrimaryContainer = tokens.accent,
            secondary = tokens.info,
            background = tokens.bgDeep,
            onBackground = tokens.textPrimary,
            surface = tokens.bgSurface,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.bgElevated,
            onSurfaceVariant = tokens.textSecondary,
            outline = tokens.borderSubtle,
            error = tokens.error
        )
    } else {
        darkColorScheme(
            primary = tokens.accent,
            onPrimary = Color.White,
            primaryContainer = tokens.accentMuted,
            onPrimaryContainer = tokens.textPrimary,
            secondary = tokens.info,
            background = tokens.bgDeep,
            onBackground = tokens.textPrimary,
            surface = tokens.bgSurface,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.bgElevated,
            onSurfaceVariant = tokens.textSecondary,
            outline = tokens.borderSubtle,
            error = tokens.error
        )
    }

    CompositionLocalProvider(LocalDrxColors provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DrxTypography,
            content = content
        )
    }
}
