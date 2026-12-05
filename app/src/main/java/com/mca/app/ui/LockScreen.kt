package com.mca.app.ui

import androidx.compose.foundation.background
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
    val s = LocalAppStrings.current
    LaunchedEffect(Unit) { onUnlockRequest() }
    Column(
        // v1.5.9: paint the scheme background — this screen had
        // none, so the dark window background showed through.
        modifier = Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(s.lock.lockTitle, style = MaterialTheme.typography.headlineMedium)
        Text(
            s.lock.lockHint,
            style = MaterialTheme.typography.bodyMedium
        )
        Button(onClick = onUnlockRequest, modifier = Modifier.padding(top = 16.dp)) {
            Text(s.lock.lockButton)
        }
    }
}
