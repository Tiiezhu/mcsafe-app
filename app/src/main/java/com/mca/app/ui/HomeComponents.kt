package com.mca.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Komponen bersama layar utama: chip status, bilah kuota, kartu
 * statistik, dan grafik aktivitas. Satu sistem radius (20dp kartu,
 * 8dp chip) dan satu skala jarak (8dp) di seluruh layar.
 */

/** Pil kecil status (mis. "Aktif di RAM", "Kuota menipis!"). */
@Composable
fun StatusChip(text: String, containerColor: Color, contentColor: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        contentColor = contentColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

/**
 * Pill status agen ala Musang (v1.6.0). Label + warna hanya dari
 * [AgentStatus] — data nyata (hangat/tidur/kedaluwarsa), bukan
 * tebakan. Tidak ada pill STUCK: status itu tidak bisa dideteksi
 * dengan jujur dari WebView.
 */
@Composable
fun AgentStatusPill(status: AgentStatus) {
    val s = LocalAppStrings.current
    val colors = MaterialTheme.colorScheme
    when (status) {
        AgentStatus.ACTIVE -> StatusChip(
            text = s.accounts.statusActive,
            containerColor = colors.tertiaryContainer,
            contentColor = colors.onTertiaryContainer
        )
        AgentStatus.IDLE -> StatusChip(
            text = s.accounts.statusIdle,
            containerColor = colors.surfaceVariant,
            contentColor = colors.onSurfaceVariant
        )
        AgentStatus.SLEEP -> StatusChip(
            text = s.accounts.statusSleep,
            containerColor = colors.surfaceVariant,
            contentColor = colors.onSurfaceVariant
        )
        AgentStatus.EXPIRED -> StatusChip(
            text = s.accounts.statusSessionExpired,
            containerColor = colors.errorContainer,
            contentColor = colors.onErrorContainer
        )
    }
}

/** Judul seksi dengan hitungan di kanan. */
@Composable
fun SectionHeader(
    title: String,
    countText: String? = null,
    // v1.6.1: font pilihan user (default = font tema).
    fontFamily: androidx.compose.ui.text.font.FontFamily =
        androidx.compose.ui.text.font.FontFamily.Default,
    // v1.6.2: warna teks utama pilihan user (default = onSurface).
    color: Color? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = fontFamily),
            fontWeight = FontWeight.Bold,
            color = color ?: MaterialTheme.colorScheme.onSurface
        )
        if (countText != null) {
            Text(countText, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/**
 * Warna teks UTAMA beranda (v1.6.2): nama akun, judul seksi,
 * baris hitungan. Gelap/terang dibaca dari luminance latar skema
 * — akurat untuk semua gaya tema (Terang tetap terang walau HP
 * mode gelap, Midnight tetap gelap).
 */
@Composable
fun mainTextColor(uiSettings: UiSettings): Color {
    val darkBackground =
        MaterialTheme.colorScheme.background.luminance() < 0.5f
    return uiSettings.mainTextColor.resolve(
        darkBackground,
        uiSettings.accent.lightPrimary,
        MaterialTheme.colorScheme.onSurface
    )
}

/** Baris label–nilai untuk kartu Monitor. */
@Composable
fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * Grafik batang 7 hari dari data pembukaan akun yang sebenarnya
 * (DailyActivityPoint). Batang terakhir = hari ini.
 */
@Composable
fun ActivityChart(points: List<DailyActivityPoint>, modifier: Modifier = Modifier) {
    val s = LocalAppStrings.current
    val max = (points.maxOfOrNull { it.count } ?: 0).coerceAtLeast(1)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(s.nav.activityTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (points.all { it.count == 0 }) {
            Text(
                s.nav.activityEmpty,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            points.forEachIndexed { index, point ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val barHeight = (8 + (point.count * 56 / max)).dp
                    Box(
                        modifier = Modifier
                            .width(22.dp)
                            .height(barHeight)
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(
                                if (index == points.lastIndex) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.primary
                            )
                    )
                    Text(
                        point.dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
