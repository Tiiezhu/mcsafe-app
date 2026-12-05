package com.mca.app.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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

/**
 * Color style (v1.5.6 redesign, Material You): the neutrals of the
 * scheme — background, surfaces, text, outline — while AppAccent
 * still picks the primary. MIDNIGHT is the v1.5.3 palette,
 * byte-identical. DYNAMIC is wallpaper-driven dynamic color on
 * Android 12+ (below 12 it falls back to Midnight). TERANG is the
 * bright, comfortable answer to "too dark": warm paper in light
 * mode, raised soft slate instead of near-black navy in dark mode
 * — and since v1.5.7 it is the DEFAULT for users who never picked
 * a style (a stored choice still wins). GRAFIT is a true neutral
 * grey with no blue tint. Stored in UiPrefs (same prefs file as
 * the other UI settings) and carried through UiSettings like
 * themeMode/accent. Every text/background pair was checked
 * against the 4.5:1 contrast gate, including muted text on
 * surfaceVariant cards.
 */
enum class AppThemeStyle(val id: String, val label: String) {
    MIDNIGHT("midnight", "Midnight"),
    DYNAMIC("dynamic", "Material You"),
    TERANG("terang", "Terang"),
    GRAFIT("grafit", "Grafit");

    companion object {
        fun fromId(id: String): AppThemeStyle =
            entries.firstOrNull { it.id == id } ?: MIDNIGHT
    }
}

/** The six neutral tokens that differ per style (see above). */
private data class StyleNeutrals(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val outline: Color
)

private fun styleNeutrals(style: AppThemeStyle, dark: Boolean): StyleNeutrals =
    when (style) {
        AppThemeStyle.TERANG -> if (dark) StyleNeutrals(
            background = Color(0xFF1E2A38),
            surface = Color(0xFF27394B),
            surfaceVariant = Color(0xFF33465C),
            onSurface = Color(0xFFEDF2F7),
            onSurfaceVariant = Color(0xFFA7B6C6),
            outline = Color(0xFF3D5268)
        ) else StyleNeutrals(
            // v1.5.7: surface is warm near-white, not pure white —
            // pure white cards glare on warm paper (afd-theme-systems
            // §7: pure white vibrates; use a near-white). Text
            // #1F2937 on #FFFDF8 is still ~14:1, muted #5B6675 on
            // it ~5.6:1 — both clear the 4.5:1 gate.
            background = Color(0xFFFBF9F4),
            surface = Color(0xFFFFFDF8),
            surfaceVariant = Color(0xFFF0EBDD),
            onSurface = Color(0xFF1F2937),
            onSurfaceVariant = Color(0xFF5B6675),
            outline = Color(0xFFE5E0D3)
        )
        AppThemeStyle.GRAFIT -> if (dark) StyleNeutrals(
            background = Color(0xFF161616),
            surface = Color(0xFF1F1F1F),
            surfaceVariant = Color(0xFF2C2C2C),
            onSurface = Color(0xFFF2F2F2),
            onSurfaceVariant = Color(0xFFA3A3A3),
            outline = Color(0xFF3A3A3A)
        ) else StyleNeutrals(
            background = Color(0xFFF5F5F4),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFEBEBEA),
            onSurface = Color(0xFF1C1C1C),
            onSurfaceVariant = Color(0xFF616161),
            outline = Color(0xFFDEDCDB)
        )
        // MIDNIGHT and the pre-12 fallback of DYNAMIC: the v1.5.3
        // values, unchanged.
        else -> if (dark) StyleNeutrals(
            background = Color(0xFF0A1424),
            surface = Color(0xFF101E33),
            surfaceVariant = Color(0xFF1A2C47),
            onSurface = Color(0xFFE9EEF6),
            onSurfaceVariant = Color(0xFF9DADC4),
            outline = Color(0xFF24344E)
        ) else StyleNeutrals(
            background = Color(0xFFF7F8FA),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFEDF0F5),
            onSurface = Color(0xFF0F1B2D),
            onSurfaceVariant = Color(0xFF52657E),
            outline = Color(0xFFDFE4EC)
        )
    }

/**
 * v1.5.9: the scheme background for non-composable callers
 * (MainActivity.configureSystemBars). Reuses styleNeutrals —
 * no palette or logic is duplicated or changed here. Note the
 * Material You case: styleNeutrals has no dynamic branch, so
 * DYNAMIC falls back to the Midnight neutrals (the same fallback
 * the dynamic scheme itself uses below Android 12); on 12+ the
 * real dynamic background is a close tonal variant, so the bars
 * may differ from it slightly in hue.
 */
fun schemeBackground(style: AppThemeStyle, dark: Boolean): Color =
    styleNeutrals(style, dark).background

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
    // v1.5.6: color style (Midnight / Material You / Terang /
    // Grafit). v1.5.7: defaults to Terang — bright and
    // eye-friendly — instead of Midnight.
    themeStyle: AppThemeStyle = AppThemeStyle.TERANG,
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
    // v1.5.7: Terang is ALWAYS light — even when the phone is in
    // dark mode, "Terang" must stay bright warm paper, never the
    // raised slate. Midnight/Grafit/Material You still follow
    // the system dark mode as before. (The TERANG dark neutrals
    // in styleNeutrals are now unreachable but kept: the function
    // still takes a dark flag, and removing the branch would only
    // churn the diff.)
    val effectiveDark = darkTheme && themeStyle != AppThemeStyle.TERANG
    // v1.5.6: Material You — dynamic color from the wallpaper on
    // Android 12+. Below 12 there is no dynamic color, so the
    // style falls back to the Midnight neutrals (same as default).
    // In every other style the accent still picks the primary and
    // the style only sets the neutrals.
    val context = LocalContext.current
    val colors = if (themeStyle == AppThemeStyle.DYNAMIC &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    ) {
        if (effectiveDark) dynamicDarkColorScheme(context)
        else dynamicLightColorScheme(context)
    } else {
        val n = styleNeutrals(themeStyle, effectiveDark)
        if (effectiveDark) {
            darkColorScheme(
                primary = accent.darkPrimary,
                onPrimary = Color(0xFF0A1424),
                primaryContainer = Color(0xFF1A2C47),
                onPrimaryContainer = Color(0xFFE9EEF6),
                secondary = Color(0xFF7E9CCB),
                secondaryContainer = Color(0xFF1A2C47),
                onSecondaryContainer = Color(0xFFE9EEF6),
                // Semantic success green (brief §2 token): the
                // "Aktif" status dot. v1.5.6: softened from the
                // neon 0xFF4ADE80 — that bright green on the
                // near-black navy was the green in the user's
                // screenshot. tertiary is otherwise unused.
                tertiary = Color(0xFF86EFAC),
                background = n.background,
                surface = n.surface,
                surfaceVariant = n.surfaceVariant,
                onSurface = n.onSurface,
                onSurfaceVariant = n.onSurfaceVariant,
                outline = n.outline,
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
                // Semantic success green (brief §2 token): the
                // "Aktif" status dot. tertiary is otherwise unused.
                tertiary = Color(0xFF1B6B3A),
                background = n.background,
                surface = n.surface,
                surfaceVariant = n.surfaceVariant,
                onSurface = n.onSurface,
                onSurfaceVariant = n.onSurfaceVariant,
                outline = n.outline,
                error = Color(0xFFB3261E),
                errorContainer = Color(0xFFFDECEA)
            )
        }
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
