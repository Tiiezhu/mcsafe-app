package com.museai.safecontainer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Layar kunci (v1.0.8). Muncul bila kunci aplikasi aktif dan sesi
 * belum terverifikasi. Prompt biometrik/PIN muncul otomatis sekali
 * saat layar tampil; tombol di bawah untuk mencoba lagi bila prompt
 * ditutup tanpa hasil.
 */
@Composable
fun LockScreen(onUnlockRequest: () -> Unit) {
    LaunchedEffect(Unit) { onUnlockRequest() }
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("muse.ai clone app terkunci", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Verifikasi sidik jari atau PIN perangkat untuk membuka akun-akunmu.",
            style = MaterialTheme.typography.bodyMedium
        )
        Button(onClick = onUnlockRequest, modifier = Modifier.padding(top = 16.dp)) {
            Text("Buka dengan sidik jari / PIN")
        }
    }
}
