package com.mca.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Profile screen (v1.5.3, brief §5): one card — the app identity
 * plus navigation rows to Monitor, Sessions, Activity, Stats and
 * the account list (Home). Reached from drawer item 2.
 */
@Composable
fun ProfileScreen(
    accountsCount: Int,
    onNavigateToScreen: (Screen) -> Unit
) {
    val s = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary
                ) {
                    androidx.compose.foundation.layout.Box(
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "M",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        "MCSafe App",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "$accountsCount ${s.settings.profileAccounts}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            NavRow(s.settings.profileOpenMonitor) {
                onNavigateToScreen(Screen.Monitor)
            }
            NavRow(s.settings.profileOpenSessions) {
                onNavigateToScreen(Screen.Sessions)
            }
            NavRow(s.misc.activityScreenTitle) {
                onNavigateToScreen(Screen.Activity)
            }
            NavRow(s.workspace.statsTitle) {
                onNavigateToScreen(Screen.Stats)
            }
            NavRow(s.workspace.scheduleTitle) {
                onNavigateToScreen(Screen.Schedule)
            }
            NavRow(s.settings.profileOpenAccounts) {
                onNavigateToScreen(Screen.Home)
            }
        }
    }
}
