package com.museai.safecontainer.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Palet biru mengikuti logo (huruf M biru di atas latar biru muda).
// Terang: latar #EBF3FF, primer biru logo #2B6BFF.
// Gelap: navy pekat #0A1730 dengan aksen biru terang.
private val LightColors = lightColorScheme(
    primary = Color(0xFF2B6BFF),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF1E40AF),
    background = Color(0xFFEBF3FF),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFDCE8FB)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6B9BFF),
    onPrimary = Color(0xFF0A1730),
    secondary = Color(0xFF93B4FF),
    background = Color(0xFF0A1730),
    surface = Color(0xFF12233F),
    surfaceVariant = Color(0xFF1B3055)
)

@Composable
fun MuseSafeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}
