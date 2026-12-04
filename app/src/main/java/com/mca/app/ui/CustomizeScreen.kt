package com.mca.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
    onUiSettingsChange: (UiSettings) -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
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
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AppAccent.entries.forEach { accent ->
                        val selected = uiSettings.accent == accent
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
    }
}
