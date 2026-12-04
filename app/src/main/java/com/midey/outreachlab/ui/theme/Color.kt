package com.midey.outreachlab.ui.theme

import androidx.compose.ui.graphics.Color

// Light Theme ("Glow & Bloom" Agency Utility)
val LightBgApp = Color(0xFFF4F6FA)
val LightSurface1 = Color(0xFFFFFFFF)
val LightSurface2 = Color(0xFFEFF2F7)
val LightTextPrimary = Color(0xFF161E2E)
val LightTextMuted = Color(0xFF5B667A)
val LightBorderSubtle = Color(0xFFE2E8F0)
val LightBorderStrong = Color(0xFFCBD5E1)

// Dark Theme ("Glow & Bloom" Obsidian)
val DarkBgApp = Color(0xFF0B0F17)
val DarkSurface1 = Color(0xFF121824)
val DarkSurface2 = Color(0xFF182030)
val DarkTextPrimary = Color(0xFFF1F5F9)
val DarkTextMuted = Color(0xFF94A3B8)
val DarkBorderSubtle = Color(0xFF1E293B)
val DarkBorderStrong = Color(0xFF283347)

// Semantic status colors
val EmeraldSuccess = Color(0xFF10B981)
val EmeraldSuccessDark = Color(0xFF34D399)
val RoseError = Color(0xFFEF4444)
val RoseErrorDark = Color(0xFFF87171)
val AmberWarning = Color(0xFFD97706)
val AmberWarningDark = Color(0xFFF59E0B)

data class AccentPreset(
    val name: String,
    val primaryLight: Color,
    val primaryDark: Color,
    val actionLight: Color,
    val actionDark: Color
) {
    // Backwards-compatible accessors for existing tests
    val primary: Color get() = primaryLight
    val secondary: Color get() = actionDark
}

val ACCENT_PRESETS = listOf(
    AccentPreset("Default (Sky / Amber)", Color(0xFF0EA5E9), Color(0xFF38BDF8), Color(0xFFD97706), Color(0xFFF59E0B)),
    AccentPreset("Emerald / Rose", Color(0xFF10B981), Color(0xFF34D399), Color(0xFFE11D48), Color(0xFFFB7185)),
    AccentPreset("Violet / Lime", Color(0xFF7C3AED), Color(0xFFA78BFA), Color(0xFF65A30D), Color(0xFFA3E635)),
    AccentPreset("Cyan / Orange", Color(0xFF0891B2), Color(0xFF22D3EE), Color(0xFFEA580C), Color(0xFFFB923C)),
    AccentPreset("Pink / Teal", Color(0xFFDB2777), Color(0xFFF472B6), Color(0xFF0D9488), Color(0xFF2DD4BF)),
    AccentPreset("Red / Gold", Color(0xFFDC2626), Color(0xFFF87171), Color(0xFFD97706), Color(0xFFFBBF24))
)

fun parseHexColorOrNull(hex: String): Color? {
    val clean = hex.trim().removePrefix("#")
    if (clean.length != 6 && clean.length != 8) return null
    return runCatching {
        val parsed = clean.toLong(16)
        if (clean.length == 6) Color(0xFF000000L or parsed) else Color(parsed)
    }.getOrNull()
}

fun Color.contrastTextColor(): Color {
    val lum = 0.299f * red + 0.587f * green + 0.114f * blue
    return if (lum > 0.56f) Color(0xFF0B0F17) else Color(0xFFFFFFFF)
}

fun Color.toHexString(): String {
    val r = (red * 255).toInt().coerceIn(0, 255)
    val g = (green * 255).toInt().coerceIn(0, 255)
    val b = (blue * 255).toInt().coerceIn(0, 255)
    return "#%02X%02X%02X".format(r, g, b)
}
