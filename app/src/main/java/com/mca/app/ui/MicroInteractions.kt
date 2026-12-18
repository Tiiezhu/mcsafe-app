package com.mca.app.ui

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Gerbang gerak bersama. pressScale lama dihapus di v1.7.0: komponen
 * neumorphic (Neo.kt) menangani press lewat interactionSource sendiri,
 * dan detectTapGestures pada elemen clickable menelan klik (diagnosis
 * lama Bug 1) — tidak ada lagi pemakai pressScale.
 */
/**
 * The ONE motion gate (v1.5.3): motion runs only when the user
 * left the banner-animation setting on AND the system animator
 * scale is not 0 AND battery saver is off. Used by AnimatedBanner
 * and any other ambient animation.
 */
@Composable
fun rememberMotionEnabled(userEnabled: Boolean): Boolean {
    val context = LocalContext.current
    val systemMotionOn = remember {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f) != 0f
    }
    val powerSaverOn = runCatching {
        (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)
            ?.isPowerSaveMode() == true
    }.getOrDefault(false)
    return userEnabled && systemMotionOn && !powerSaverOn
}
