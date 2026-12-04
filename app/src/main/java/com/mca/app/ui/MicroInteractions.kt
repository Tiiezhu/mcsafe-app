package com.mca.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Micro-interactions (v1.4.0). Small, purposeful, and cheap:
 * - [pressScale]: a card or button shrinks slightly while pressed,
 *   then springs back. Transform only — no layout shift.
 * - [tapToSpin] is handled inside MascotStage (tap the mascot).
 *
 * Deliberately NOT used everywhere: the one place a press feedback
 * belongs is on the thing being pressed. A page where every card
 * scales on hover is the AI-slop tell this file exists to avoid.
 */
fun Modifier.pressScale(scale: Float = 0.97f): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val current by animateFloatAsState(
        targetValue = if (pressed) scale else 1f,
        label = "pressScale"
    )
    this
        .graphicsLayer {
            scaleX = current
            scaleY = current
        }
}

/** Tap feedback without the Material ripple, for elements that already have one. */
fun Modifier.tapHint(onTap: () -> Unit): Modifier = pointerInput(onTap) {
    detectTapGestures(onTap = { onTap() })
}

/** Clickable with the default ripple, kept as a single named helper. */
fun Modifier.tapAction(onClick: () -> Unit): Modifier = clickable { onClick() }
