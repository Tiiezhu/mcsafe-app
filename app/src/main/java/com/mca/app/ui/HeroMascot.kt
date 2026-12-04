package com.mca.app.ui

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mca.app.R
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

/**
 * Mascot stage (v1.4.0, minimalist).
 *
 * Flat deep-navy stage — no radial glow, no gradient wash (antislop:
 * a glow behind the hero is the most common AI tell). The mascot
 * floats slowly and tilts in real perspective (graphicsLayer
 * rotationX/rotationY + cameraDistance), with a thin orbit ring and
 * three small dots. Tapping the mascot spins it once in 3D — the
 * one playful micro-interaction on the home screen.
 *
 * Motion is calm on purpose: small angles, slow durations, and it
 * stops entirely when the user turns mascot animation off in
 * Settings, or when the system animator scale is 0.
 */
@Composable
fun MascotStage(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    mascotSize: Dp = 112.dp
) {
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
    // v1.5.0 (#38): battery saver on -> static pose, like the
    // animator-scale-0 case. The mascot is decoration; it must not
    // spend battery the user asked the system to save. Read once per
    // composition, same as systemMotionOn above.
    val powerSaverOn = runCatching {
        (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)
            ?.isPowerSaverMode() == true
    }.getOrDefault(false)
    val motionOn = enabled && systemMotionOn && !powerSaverOn
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()

    // Tap-to-spin: one 360 deg rotationY, then back to idle.
    val spin = remember { Animatable(0f) }
    var spinning by remember { mutableStateOf(false) }
    fun onMascotTap() {
        if (!motionOn || spinning) return
        spinning = true
        scope.launch {
            spin.animateTo(360f, animationSpec = tween(650, easing = LinearEasing))
            spin.snapTo(0f)
            spinning = false
        }
    }

    val rotY: Float
    val rotX: Float
    val floatY: Float
    val orbit: Float
    if (motionOn) {
        val transition = rememberInfiniteTransition(label = "mascot")
        rotY = transition.animateFloat(
            initialValue = -8f,
            targetValue = 8f,
            animationSpec = infiniteRepeatable(
                animation = tween(5200),
                repeatMode = RepeatMode.Reverse
            ),
            label = "rotY"
        ).value
        rotX = transition.animateFloat(
            initialValue = 4f,
            targetValue = -4f,
            animationSpec = infiniteRepeatable(
                animation = tween(6100),
                repeatMode = RepeatMode.Reverse
            ),
            label = "rotX"
        ).value
        floatY = transition.animateFloat(
            initialValue = -5f,
            targetValue = 5f,
            animationSpec = infiniteRepeatable(
                animation = tween(3400),
                repeatMode = RepeatMode.Reverse
            ),
            label = "floatY"
        ).value
        orbit = transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(12000, easing = LinearEasing)
            ),
            label = "orbit"
        ).value
    } else {
        rotY = 0f
        rotX = 0f
        floatY = 0f
        orbit = 0f
    }

    val stageHeight = mascotSize + 44.dp
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(stageHeight),
        contentAlignment = Alignment.Center
    ) {
        // Thin orbit ellipse + three small dots (real motion, no glow).
        Canvas(modifier = Modifier.fillMaxWidth().height(stageHeight)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val rx = size.width * 0.38f
            val ry = size.height * 0.34f
            drawOval(
                color = Color.White.copy(alpha = 0.16f),
                topLeft = Offset(cx - rx, cy - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(width = 1.dp.toPx())
            )
            val dotColors = listOf(
                Color(0xFF93B4FF),
                Color(0xFFF6B531),
                Color(0xFFF4768B)
            )
            for (i in 0 until 3) {
                val angle = Math.toRadians((orbit + i * 120f).toDouble())
                val x = cx + rx * cos(angle).toFloat()
                val y = cy + ry * sin(angle).toFloat()
                drawCircle(
                    color = dotColors[i],
                    radius = 4.dp.toPx(),
                    center = Offset(x, y)
                )
            }
        }
        // Shadow under the mascot: shrinks as it rises.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .size(mascotSize * 0.8f, 10.dp)
                .graphicsLayer {
                    val lift = (floatY + 5f) / 10f // 0..1
                    scaleX = 1f - lift * 0.2f
                    alpha = 0.30f - lift * 0.12f
                }
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f))
        )
        // Mascot with real 3D tilt; tap to spin.
        Image(
            painter = painterResource(id = R.drawable.launcher_m),
            contentDescription = "Mascot MCSafe App",
            modifier = Modifier
                .size(mascotSize)
                .clickable(enabled = motionOn) { onMascotTap() }
                .graphicsLayer {
                    rotationY = rotY + spin.value
                    rotationX = rotX
                    translationY = floatY
                    cameraDistance = 12f * density
                }
        )
    }
}
