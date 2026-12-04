package com.mca.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Brand palette follows the mascot: blue logo on a pale blue field.
// Light: background #DBEAFF. Dark: deep navy #0A1730. The accent is
// the one deliberate color (antislop: accent at the key moment only),
// chosen by the user in Settings — blue by default.
enum class ThemeMode(val code: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromCode(code: String): ThemeMode =
            entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

enum class AppAccent(
    val id: String,
    val label: String,
    val lightPrimary: Color,
    val darkPrimary: Color
) {
    BLUE("blue", "Blue", Color(0xFF2B6BFF), Color(0xFF6B9BFF)),
    TEAL("teal", "Teal", Color(0xFF0E7C6B), Color(0xFF4DB8A6)),
    VIOLET("violet", "Violet", Color(0xFF6C4CF1), Color(0xFFA78BFA)),
    PINK("pink", "Pink", Color(0xFFD6336C), Color(0xFFF472A0)),
    AMBER("amber", "Amber", Color(0xFFB97A0A), Color(0xFFF2B544)),
    GREEN("green", "Green", Color(0xFF1E7A3C), Color(0xFF5CB87A));

    companion object {
        fun fromId(id: String): AppAccent =
            entries.firstOrNull { it.id == id } ?: BLUE
    }
}

/** Compact list density (Settings). True = tighter rows, more accounts visible. */
val LocalCompact = staticCompositionLocalOf { true }

@Composable
fun MuseSafeTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accent: AppAccent = AppAccent.BLUE,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (darkTheme) {
        darkColorScheme(
            primary = accent.darkPrimary,
            onPrimary = Color(0xFF0A1730),
            secondary = Color(0xFF93B4FF),
            background = Color(0xFF0A1730),
            surface = Color(0xFF12233F),
            surfaceVariant = Color(0xFF1B3055)
        )
    } else {
        lightColorScheme(
            primary = accent.lightPrimary,
            onPrimary = Color(0xFFFFFFFF),
            secondary = Color(0xFF1E40AF),
            background = Color(0xFFDBEAFF),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFC9DCFB)
        )
    }
    MaterialTheme(colorScheme = colors, content = content)
}
