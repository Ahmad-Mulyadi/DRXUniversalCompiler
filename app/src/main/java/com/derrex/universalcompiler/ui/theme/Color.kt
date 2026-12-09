package com.derrex.universalcompiler.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class DrxSemanticColors(
    val bgDeep: Color,
    val bgSurface: Color,
    val bgElevated: Color,
    val bgEditor: Color,
    val borderSubtle: Color,
    val accent: Color,
    val accentMuted: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val info: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val syntaxKeyword: Color,
    val syntaxString: Color,
    val syntaxComment: Color,
    val syntaxNumber: Color,
    val syntaxType: Color,
    val syntaxPreproc: Color
)

val DrxDarkTokens = DrxSemanticColors(
    bgDeep = Color(0xFF07060C),
    bgSurface = Color(0xFF0E0C18),
    bgElevated = Color(0xFF161326),
    bgEditor = Color(0xFF0A0912),
    borderSubtle = Color(0xFF27223D),
    accent = Color(0xFF8B5CF6),
    accentMuted = Color(0xFF3B2A6E),
    success = Color(0xFF22C55E),
    warning = Color(0xFFF59E0B),
    error = Color(0xFFEF4444),
    info = Color(0xFF38BDF8),
    textPrimary = Color(0xFFF3F2F8),
    textSecondary = Color(0xFF9C98B5),
    syntaxKeyword = Color(0xFFC084FC),
    syntaxString = Color(0xFF34D399),
    syntaxComment = Color(0xFF6B6684),
    syntaxNumber = Color(0xFFFBBF24),
    syntaxType = Color(0xFF60A5FA),
    syntaxPreproc = Color(0xFFF472B6)
)

val DrxMidnightPurpleTokens = DrxSemanticColors(
    bgDeep = Color(0xFF0A0614),
    bgSurface = Color(0xFF130B24),
    bgElevated = Color(0xFF1E1338),
    bgEditor = Color(0xFF0D071A),
    borderSubtle = Color(0xFF35235C),
    accent = Color(0xFFA855F7),
    accentMuted = Color(0xFF4C1D95),
    success = Color(0xFF22C55E),
    warning = Color(0xFFF59E0B),
    error = Color(0xFFFB7185),
    info = Color(0xFF38BDF8),
    textPrimary = Color(0xFFF5F3FF),
    textSecondary = Color(0xFFA79BC8),
    syntaxKeyword = Color(0xFFD8B4FE),
    syntaxString = Color(0xFF4ADE80),
    syntaxComment = Color(0xFF7968A3),
    syntaxNumber = Color(0xFFFCD34D),
    syntaxType = Color(0xFF7DD3FC),
    syntaxPreproc = Color(0xFFF9A8D4)
)

val DrxGraphiteTokens = DrxSemanticColors(
    bgDeep = Color(0xFF0C0E12),
    bgSurface = Color(0xFF14171F),
    bgElevated = Color(0xFF1D222D),
    bgEditor = Color(0xFF0F1218),
    borderSubtle = Color(0xFF2D3342),
    accent = Color(0xFF6366F1),
    accentMuted = Color(0xFF312E81),
    success = Color(0xFF10B981),
    warning = Color(0xFFF59E0B),
    error = Color(0xFFF43F5E),
    info = Color(0xFF38BDF8),
    textPrimary = Color(0xFFE5E7EB),
    textSecondary = Color(0xFF9CA3AF),
    syntaxKeyword = Color(0xFF818CF8),
    syntaxString = Color(0xFF34D399),
    syntaxComment = Color(0xFF6B7280),
    syntaxNumber = Color(0xFFFBBF24),
    syntaxType = Color(0xFF60A5FA),
    syntaxPreproc = Color(0xFFF472B6)
)

val DrxLightTokens = DrxSemanticColors(
    bgDeep = Color(0xFFF4F3FA),
    bgSurface = Color(0xFFFFFFFF),
    bgElevated = Color(0xFFECE9F7),
    bgEditor = Color(0xFFFAF9FE),
    borderSubtle = Color(0xFFD8D3EA),
    accent = Color(0xFF6D28D9),
    accentMuted = Color(0xFFEDE9FE),
    success = Color(0xFF16A34A),
    warning = Color(0xFFD97706),
    error = Color(0xFFDC2626),
    info = Color(0xFF0284C7),
    textPrimary = Color(0xFF171429),
    textSecondary = Color(0xFF5D577A),
    syntaxKeyword = Color(0xFF7C3AED),
    syntaxString = Color(0xFF059669),
    syntaxComment = Color(0xFF8B85A6),
    syntaxNumber = Color(0xFFD97706),
    syntaxType = Color(0xFF2563EB),
    syntaxPreproc = Color(0xFFDB2777)
)
