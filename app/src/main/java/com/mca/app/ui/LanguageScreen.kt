package com.mca.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Layar Bahasa (v1.7.0): deteksi otomatis perangkat plus 8 bahasa
 * dengan baris RadioRow neumorphism (label 15sp).
 */
@Composable
fun LanguageScreen(
    uiSettings: UiSettings,
    onUiSettingsChange: (UiSettings) -> Unit
) {
    val s = LocalAppStrings.current
    SettingsCard {
        Text(
            text = s.settings.languageLabel,
            style = MaterialTheme.typography.bodyLarge,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 6.dp
            )
        )
        RadioRow(
            label = s.settings.languageAuto,
            selected = uiSettings.language == AppLanguage.AUTO,
            onClick = {
                onUiSettingsChange(uiSettings.copy(language = AppLanguage.AUTO))
            }
        )
        AppLanguage.entries
            .filter { it != AppLanguage.AUTO }
            .forEach { language ->
                RadioRow(
                    label = language.displayName,
                    selected = uiSettings.language == language,
                    onClick = {
                        onUiSettingsChange(
                            uiSettings.copy(language = language)
                        )
                    }
                )
            }
    }
}
