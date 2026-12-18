package com.mca.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Layar Profil (v1.7.0): kartu identitas aplikasi dengan avatar clay
 * plus pintasan ke Monitor, Sesi, Aktivitas, Statistik, Jadwal, dan
 * Daftar Akun.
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
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ClayAvatar(
                    initials = "M",
                    size = 54.dp,
                    seed = 0
                )
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(
                        text = "MCSafe App",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$accountsCount ${s.accounts.connectedAccounts}",
                        style = MaterialTheme.typography.bodySmall,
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
