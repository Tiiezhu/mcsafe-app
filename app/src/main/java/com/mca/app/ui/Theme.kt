package com.mca.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

// Palette v1.5.3 ("Midnight ledger", brief §2): quiet, ledger-like
// neutrals with one safir blue as the deliberate accent. Light
// background #F7F8FA, dark background #0A1424. The accent is the
// one deliberate color, chosen by the user in Settings — blue by
// default. Components read only these tokens (via colorScheme /
// AppAccent), never raw hex in the UI code.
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
    // Retuned v1.5.3 (brief §2): 800/300 pairs.
    BLUE("blue", "Blue", Color(0xFF1E40AF), Color(0xFF8FB0F7)),
    TEAL("teal", "Teal", Color(0xFF0F766E), Color(0xFF5EEAD4)),
    VIOLET("violet", "Violet", Color(0xFF5B21B6), Color(0xFFC4B5FD)),
    PINK("pink", "Pink", Color(0xFFBE185D), Color(0xFFF9A8D4)),
    AMBER("amber", "Amber", Color(0xFF92400E), Color(0xFFFCD34D)),
    GREEN("green", "Green", Color(0xFF166534), Color(0xFF86EFAC));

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
    // v1.5.1 fix (Bug 3): the size comes in as Compose state from
    // MainActivity (UiSettings.fontScale) instead of being read
    // from the pref here — a pref read is not state, so changing
    // the size in Settings never recomposed the theme.
    fontScale: Float = 1f,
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
            onPrimary = Color(0xFF0A1424),
            primaryContainer = Color(0xFF1A2C47),
            onPrimaryContainer = Color(0xFFE9EEF6),
            secondary = Color(0xFF7E9CCB),
            secondaryContainer = Color(0xFF1A2C47),
            onSecondaryContainer = Color(0xFFE9EEF6),
            // Semantic success green (brief §2 token): the "Aktif"
            // status dot. tertiary is otherwise unused.
            tertiary = Color(0xFF4ADE80),
            background = Color(0xFF0A1424),
            surface = Color(0xFF101E33),
            surfaceVariant = Color(0xFF1A2C47),
            onSurface = Color(0xFFE9EEF6),
            onSurfaceVariant = Color(0xFF9DADC4),
            outline = Color(0xFF24344E),
            error = Color(0xFFF2B8B5),
            errorContainer = Color(0xFF5C1A16)
        )
    } else {
        lightColorScheme(
            primary = accent.lightPrimary,
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFD7E3F8),
            onPrimaryContainer = Color(0xFF0F1B2D),
            secondary = Color(0xFF3D5A80),
            secondaryContainer = Color(0xFFDCE6F5),
            onSecondaryContainer = Color(0xFF0F1B2D),
            // Semantic success green (brief §2 token): the "Aktif"
            // status dot. tertiary is otherwise unused.
            tertiary = Color(0xFF1B6B3A),
            background = Color(0xFFF7F8FA),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFEDF0F5),
            onSurface = Color(0xFF0F1B2D),
            onSurfaceVariant = Color(0xFF52657E),
            outline = Color(0xFFDFE4EC),
            error = Color(0xFFB3261E),
            errorContainer = Color(0xFFFDECEA)
        )
    }
    // v1.5.0 (#22): user font size. Only the font scale is
    // multiplied — dp layout sizes are untouched, since
    // Density.fontScale affects sp only.
    val baseDensity = LocalDensity.current
    val scaledDensity = Density(
        density = baseDensity.density,
        fontScale = baseDensity.fontScale * fontScale
    )
    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        MaterialTheme(colorScheme = colors, content = content)
    }
}
