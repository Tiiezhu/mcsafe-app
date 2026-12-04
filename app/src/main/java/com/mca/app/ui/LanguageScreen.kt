package com.mca.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Language screen (v1.5.3, brief §5): one card — auto-detect plus
 * all 8 languages as radio rows. Reached from drawer item 4.
 */
@Composable
fun LanguageScreen(
    uiSettings: UiSettings,
    onUiSettingsChange: (UiSettings) -> Unit
) {
    val s = LocalAppStrings.current
    SettingsCard {
        Text(
            s.settings.languageLabel,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 8.dp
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
