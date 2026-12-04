package com.mca.app.ui

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext

/**
 * Micro-interactions (v1.4.0). Small, purposeful, and cheap:
 * - [pressScale]: a card or button shrinks slightly while pressed,
 *   then springs back. Transform only — no layout shift.
 * - [tapToSpin] is handled inside AnimatedBanner (tap the mascot).
 *
 * Deliberately NOT used everywhere: the one place a press feedback
 * belongs is on the thing being pressed. A page where every card
 * scales on hover is the AI-slop tell this file exists to avoid.
 *
 * Audit fix (v1.5.0): the first version created a
 * MutableInteractionSource that nothing ever wrote to — the
 * press state could never become true, so the scale never moved.
 * It now observes the press directly with detectTapGestures.
 *
 * v1.5.3 (diagnosis Bug 1): pressScale must NEVER sit on the same
 * element as an outer clickable — detectTapGestures consumes the
 * tap first, so the click never fires. It is safe on Buttons (the
 * Button's own click handler sits deeper) and on PrimaryButton,
 * but the "+" cell and account cells in AccountSwitcherScreen
 * use plain clickable with no pressScale.
 */
fun Modifier.pressScale(scale: Float = 0.97f): Modifier = composed {
    var pressed by remember { mutableStateOf(false) }
    val current by animateFloatAsState(
        targetValue = if (pressed) scale else 1f,
        label = "pressScale"
    )
    this
        .pointerInput(Unit) {
            detectTapGestures(
                onPress = {
                    pressed = true
                    try {
                        tryAwaitRelease()
                    } finally {
                        pressed = false
                    }
                }
            )
        }
        .graphicsLayer {
            scaleX = current
            scaleY = current
        }
}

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
