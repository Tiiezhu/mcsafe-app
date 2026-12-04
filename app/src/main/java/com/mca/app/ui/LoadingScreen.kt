package com.mca.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Loading screen (v1.5.3): dark stage with the same AnimatedBanner
 * as home plus a 48dp progress ring in the theme primary. No glow,
 * no orbit dots. The screen can never trap the user: MainActivity
 * hides it after a short fixed delay (the accounts are already
 * loaded by then), so there is no wait on any network or WebView
 * work.
 */
@Composable
fun LoadingScreen(mascotAnimation: Boolean = true) {
    val s = LocalAppStrings.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05090F)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(1f))
        AnimatedBanner(
            mascotAnimation = mascotAnimation,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        )
        Spacer(Modifier.height(28.dp))
        CircularProgressIndicator(
            modifier = Modifier.size(48.dp),
            color = MaterialTheme.colorScheme.primary,
            strokeWidth = 4.dp
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = s.misc.loadingStatus,
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFE9EEF6)
        )
        Spacer(Modifier.weight(1f))
    }
}
