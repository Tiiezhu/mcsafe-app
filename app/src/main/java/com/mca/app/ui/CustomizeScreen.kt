package com.mca.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * Customize screen (v1.5.3, brief §5): two groups — "Tampilan"
 * (theme mode, font size, force-dark pages) and "Aksen &
 * kepadatan" (accent color, density, banner animation). This is
 * the ONLY merge of two old sections, because the drawer list is
 * locked at 7 items. Reached from drawer item 3.
 */
@Composable
fun CustomizeScreen(
    uiSettings: UiSettings,
    onUiSettingsChange: (UiSettings) -> Unit,
    // v1.6.0 ala Musang: pilih wallpaper kustom / hapus kustom.
    // Picker + hapus file tinggal di MainActivity.
    onPickWallpaper: () -> Unit,
    onRemoveWallpaper: () -> Unit,
    // v1.6.1: foto profil banner + latar banner (picker di MainActivity).
    onPickProfile: () -> Unit,
    onRemoveProfile: () -> Unit,
    onPickBannerBg: () -> Unit,
    onRemoveBannerBg: () -> Unit,
    // Terapkan "Gelapkan halaman" ke WebView hangat saat itu juga,
    // bukan menunggu onResume berikutnya.
    onForceDarkChange: (Boolean) -> Unit = {}
) {
    val s = LocalAppStrings.current
    val neo = LocalNeo.current
    val context = LocalContext.current
    val sliderColors = SliderDefaults.colors(
        thumbColor = MaterialTheme.colorScheme.primary,
        activeTrackColor = MaterialTheme.colorScheme.primary,
        inactiveTrackColor = neo.shadowDark
    )
    var forceDarkPage by remember {
        mutableStateOf(UiPrefs.isForceDarkPage(context))
    }
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle(s.settings.sectionAppearance)
            SettingsCard {
                Text(
                    s.settings.themeLabel,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 16.dp, top = 14.dp)
                )
                ThemeMode.entries.forEach { mode ->
                    RadioRow(
                        label = when (mode) {
                            ThemeMode.SYSTEM -> s.settings.themeSystem
                            ThemeMode.LIGHT -> s.settings.themeLight
                            ThemeMode.DARK -> s.settings.themeDark
                        },
                        selected = uiSettings.themeMode == mode,
                        onClick = {
                            onUiSettingsChange(uiSettings.copy(themeMode = mode))
                        }
                    )
                }
                // Gaya tema memuat seluruh entri AppThemeStyle (termasuk Lembut).
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.outline)
                )
                AppThemeStyle.entries.forEach { style ->
                    RadioRow(
                        label = style.label,
                        selected = uiSettings.themeStyle == style,
                        onClick = {
                            onUiSettingsChange(uiSettings.copy(themeStyle = style))
                        }
                    )
                }
                Text(
                    s.settings.fontSize,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp)
                )
                listOf(
                    0.85f to s.settings.fontSmall,
                    1f to s.settings.fontNormal,
                    1.15f to s.settings.fontLarge
                ).forEach { (scale, label) ->
                    RadioRow(
                        label = label,
                        selected = uiSettings.fontScale == scale,
                        onClick = {
                            onUiSettingsChange(uiSettings.copy(fontScale = scale))
                        }
                    )
                }
                SwitchRow(
                    label = s.settings.forceDarkPage,
                    hint = s.settings.forceDarkPageDesc,
                    checked = forceDarkPage,
                    onCheckedChange = {
                        forceDarkPage = it
                        UiPrefs.setForceDarkPage(context, it)
                        onForceDarkChange(it)
                    }
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle(s.settings.sectionCustomize)
            SettingsCard {
                Text(
                    s.settings.accentLabel,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 16.dp, top = 14.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppAccent.entries.forEach { accent ->
                        val selected = uiSettings.accent == accent
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(accent.lightPrimary)
                                    .then(
                                        if (selected) Modifier.border(
                                            2.dp,
                                            MaterialTheme.colorScheme.onSurface,
                                            CircleShape
                                        ) else Modifier
                                    )
                                    .clickable {
                                        onUiSettingsChange(
                                            uiSettings.copy(accent = accent)
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = accent.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
                Text(
                    s.settings.densityLabel,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp)
                )
                RadioRow(
                    label = s.settings.densityCompact,
                    selected = uiSettings.compact,
                    onClick = {
                        onUiSettingsChange(uiSettings.copy(compact = true))
                    }
                )
                RadioRow(
                    label = s.settings.densityComfortable,
                    selected = !uiSettings.compact,
                    onClick = {
                        onUiSettingsChange(uiSettings.copy(compact = false))
                    }
                )
                SwitchRow(
                    label = s.settings.mascotAnimationLabel,
                    hint = s.settings.mascotAnimationHint,
                    checked = uiSettings.mascotAnimation,
                    onCheckedChange = {
                        onUiSettingsChange(uiSettings.copy(mascotAnimation = it))
                    }
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle(s.settings.textStyleLabel)
            SettingsCard {
                // Font sistem saja (Sans/Serif/Monospace) — nama
                // proper noun seperti nama gaya tema, tanpa string
                // baru. Diterapkan ke teks banner + judul seksi
                // home; WebView muse.ai tidak diubah.
                BannerTextFont.entries.forEach { font ->
                    RadioRow(
                        label = when (font) {
                            BannerTextFont.SANS -> "Sans"
                            BannerTextFont.SERIF -> "Serif"
                            BannerTextFont.MONO -> "Monospace"
                        },
                        selected = uiSettings.textFont == font,
                        onClick = {
                            onUiSettingsChange(uiSettings.copy(textFont = font))
                        }
                    )
                }
                Text(
                    s.settings.textColorLabel,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp)
                )
                // v1.6.2: warna teks UTAMA (dulu warna teks banner)
                // — nama akun, judul seksi, baris hitungan. Teks
                // banner kini selalu putih dan tidak bisa diubah.
                MainTextColor.entries.forEach { color ->
                    RadioRow(
                        label = when (color) {
                            MainTextColor.THEME -> s.settings.textColorSurface
                            MainTextColor.ACCENT -> s.settings.textColorAccent
                            MainTextColor.BLACK -> s.settings.textColorBlack
                            MainTextColor.WHITE -> s.settings.textColorWhite
                        },
                        selected = uiSettings.mainTextColor == color,
                        onClick = {
                            onUiSettingsChange(
                                uiSettings.copy(mainTextColor = color)
                            )
                        }
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle(s.settings.bannerProfileLabel)
            SettingsCard {
                if (uiSettings.profileFile != null) {
                    Text(
                        uiSettings.profileFile,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, top = 14.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PrimaryButton(
                        text = s.settings.bannerProfileChange,
                        onClick = onPickProfile,
                        modifier = Modifier.weight(1f)
                    )
                    if (uiSettings.profileFile != null) {
                        TextButton(onClick = onRemoveProfile) {
                            Text(
                                s.rooms.officeAvatarRemove,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                // v1.6.3: zoom foto profil 1x–2x (di dalam lingkaran,
                // jadi tidak meluber keluar batas).
                Text(
                    "${s.settings.profileZoomLabel} — " +
                        "${"%.2f".format(uiSettings.profileZoom)}x",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, top = 8.dp)
                )
                Slider(
                    value = uiSettings.profileZoom,
                    onValueChange = {
                        onUiSettingsChange(uiSettings.copy(profileZoom = it))
                    },
                    valueRange = 1f..2f,
                    steps = 3,
                    colors = sliderColors,
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle(s.settings.bannerBackgroundLabel)
            SettingsCard {
                if (uiSettings.bannerBgFile != null) {
                    Text(
                        uiSettings.bannerBgFile,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, top = 14.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PrimaryButton(
                        text = s.settings.bannerBackgroundChange,
                        onClick = onPickBannerBg,
                        modifier = Modifier.weight(1f)
                    )
                    if (uiSettings.bannerBgFile != null) {
                        TextButton(onClick = onRemoveBannerBg) {
                            Text(
                                s.settings.bannerBackgroundRemove,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle(s.settings.wallpaperLabel)
            SettingsCard {
                // v1.6.0 ala Musang: preset gradasi + kustom dari
                // perangkat. Kustom menang atas preset bila ada;
                // memilih preset menghapus kustom (file ikut
                // dihapus MainActivity lewat applyUiSettings).
                HomeWallpaper.entries.forEach { preset ->
                    RadioRow(
                        label = if (preset == HomeWallpaper.NONE) s.settings.wallpaperNone
                        else preset.label,
                        selected = uiSettings.customWallpaperFile == null &&
                            uiSettings.wallpaperPreset == preset,
                        onClick = {
                            onUiSettingsChange(
                                uiSettings.copy(
                                    wallpaperPreset = preset,
                                    customWallpaperKind = null,
                                    customWallpaperFile = null
                                )
                            )
                        }
                    )
                }
                Text(
                    s.settings.wallpaperCustomNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
                if (uiSettings.customWallpaperFile != null) {
                    Text(
                        uiSettings.customWallpaperFile,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PrimaryButton(
                        text = s.settings.wallpaperPick,
                        onClick = onPickWallpaper,
                        modifier = Modifier.weight(1f)
                    )
                    if (uiSettings.customWallpaperFile != null) {
                        TextButton(onClick = onRemoveWallpaper) {
                            Text(
                                s.settings.wallpaperRemove,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
        // v1.6.3: transparansi kartu beranda (0% = pekat seperti
        // dulu … 80% = hampir tembus, wallpaper terlihat).
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle(s.settings.cardTransparencyLabel)
            SettingsCard {
                Text(
                    "${(uiSettings.cardTransparency * 100).toInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, top = 14.dp)
                )
                Slider(
                    value = uiSettings.cardTransparency,
                    onValueChange = {
                        onUiSettingsChange(uiSettings.copy(cardTransparency = it))
                    },
                    valueRange = 0f..0.8f,
                    steps = 7,
                    colors = sliderColors,
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
        }
    }
}
