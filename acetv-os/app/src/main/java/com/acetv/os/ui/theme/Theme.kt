package com.acetv.os.ui.theme

import androidx.compose.ui.graphics.Color
import com.acetv.os.model.ThemePreset

data class AceGlassPalette(
    val glassBg: Color,
    val glassBgFocused: Color,
    val glassBorder: Color,
    val glassBorderFocused: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val scrimTop: Color,
    val scrimBottom: Color,
    val solidBackdrop: Color,
    val accent: Color = Color(0xFF38BDF8)
)

fun paletteFor(preset: ThemePreset, accentHex: String): AceGlassPalette {
    val accent = parseHexColor(accentHex, Color(0xFF38BDF8))
    return when (preset) {
        ThemePreset.LIQUID_GLASS_LIGHT -> AceGlassPalette(
            glassBg = Color(0x40FFFFFF),
            glassBgFocused = Color(0x66FFFFFF),
            glassBorder = Color(0x70FFFFFF),
            glassBorderFocused = Color.White,
            textPrimary = Color.White,
            textSecondary = Color(0xE0F1F5F9),
            scrimTop = Color(0x380F172A),
            scrimBottom = Color(0x660F172A),
            solidBackdrop = Color(0xFF1E293B),
            accent = accent
        )
        ThemePreset.MIDNIGHT_OLED -> AceGlassPalette(
            glassBg = Color(0x70050811),
            glassBgFocused = Color(0x99111827),
            glassBorder = Color(0x38FFFFFF),
            glassBorderFocused = accent,
            textPrimary = Color.White,
            textSecondary = Color(0xB8CBD5E1),
            scrimTop = Color(0x66000000),
            scrimBottom = Color(0x99000000),
            solidBackdrop = Color(0xFF05070D),
            accent = accent
        )
        ThemePreset.SUNSET_WARM -> AceGlassPalette(
            glassBg = Color(0x4A2A1510),
            glassBgFocused = Color(0x70451F14),
            glassBorder = Color(0x4DFFD7B5),
            glassBorderFocused = Color(0xFFFFD7B5),
            textPrimary = Color.White,
            textSecondary = Color(0xDCFDE68A),
            scrimTop = Color(0x3D1C0F0A),
            scrimBottom = Color(0x7A1C0F0A),
            solidBackdrop = Color(0xFF24120D),
            accent = accent
        )
        ThemePreset.OCEAN_MIST -> AceGlassPalette(
            glassBg = Color(0x470B253A),
            glassBgFocused = Color(0x70113B5E),
            glassBorder = Color(0x4DBAE6FD),
            glassBorderFocused = Color(0xFF7DD3FC),
            textPrimary = Color.White,
            textSecondary = Color(0xDCE0F2FE),
            scrimTop = Color(0x3D081C2E),
            scrimBottom = Color(0x7A081C2E),
            solidBackdrop = Color(0xFF071B2C),
            accent = accent
        )
        ThemePreset.LIQUID_GLASS_DARK -> AceGlassPalette(
            glassBg = Color(0x480F172A),
            glassBgFocused = Color(0x751E293B),
            glassBorder = Color(0x4DFFFFFF),
            glassBorderFocused = accent,
            textPrimary = Color.White,
            textSecondary = Color(0xCCF1F5F9),
            scrimTop = Color(0x40060913),
            scrimBottom = Color(0x80060913),
            solidBackdrop = Color(0xFF0B1120),
            accent = accent
        )
    }
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFF38BDF8)): Color =
    runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(fallback)
