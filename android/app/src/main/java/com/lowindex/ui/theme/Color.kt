package com.lowindex.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class LowindexPalette(
    val background: Color,
    val surface: Color,
    val ink: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val divider: Color,
    val accent: Color,
    val isDark: Boolean,
)

/**
 * Locked Dark Void polarity (SPEC.md & Option A: Swiss Ledger).
 * Primary ink contrast ~16.6:1; secondary ink contrast ~6.8:1 (WCAG AA/AAA).
 */
val DarkVoidPalette = LowindexPalette(
    background = Color(0xFF0B0B0C),
    surface = Color(0xFF121214),
    ink = Color(0xFFECEAE3),
    inkSecondary = Color(0xFF9A978E),
    inkMuted = Color(0xFF77746C),
    divider = Color(0xFF232325),
    accent = Color(0xFFD93829),
    isDark = true,
)

/**
 * Locked Archival Paper polarity (SPEC.md & Option A: Swiss Ledger).
 * Primary ink contrast ~16.8:1; secondary ink contrast ~6.3:1 (WCAG AA/AAA).
 */
val ArchivalPaperPalette = LowindexPalette(
    background = Color(0xFFF7F6F2),
    surface = Color(0xFFEFECE5),
    ink = Color(0xFF161614),
    inkSecondary = Color(0xFF5C5A54),
    inkMuted = Color(0xFF706D65),
    divider = Color(0xFFDAD6CC),
    accent = Color(0xFFD93829),
    isDark = false,
)
