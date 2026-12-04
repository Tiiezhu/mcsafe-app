package com.mca.app.ui

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.mca.app.R

/**
 * Loading screen (v1.5.2 §6): full black screen (the banner art
 * already has a black background, so it blends in), the mascot
 * banner in the middle, an animated progress ring + short status
 * text below it.
 *
 * "3D mascot": no 3D model file exists and none is added. The
 * effect is Compose-only — a slow rotationX/rotationY wobble,
 * a breathing scale (1.0 → 1.04) and a pulsing aurora glow behind
 * the mascot. When the user turns mascot animation off (or the
 * system animator scale is 0 / battery saver is on) the mascot
 * is static and only the ring spins — the ring is the progress
 * indicator, not decoration.
 *
 * The screen can never trap the user: MainActivity hides it after
 * a short fixed delay (the accounts are already loaded by then),
 * so there is no wait on any network or WebView work.
 */
@Composable
fun LoadingScreen(mascotAnimation: Boolean = true) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    // Same motion gates as MascotStage: user setting, system
    // animator scale, battery saver.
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
    val motionOn = mascotAnimation && systemMotionOn && !powerSaverOn
    val density = LocalDensity.current.density

    val rotY: Float
    val rotX: Float
    val breathe: Float
    val glow: Float
    if (motionOn) {
        val transition = rememberInfiniteTransition(label = "loadingMascot")
        rotY = transition.animateFloat(
            initialValue = -10f,
            targetValue = 10f,
            animationSpec = infiniteRepeatable(
                animation = tween(4200),
                repeatMode = RepeatMode.Reverse
            ),
            label = "rotY"
        ).value
        rotX = transition.animateFloat(
            initialValue = 5f,
            targetValue = -5f,
            animationSpec = infiniteRepeatable(
                animation = tween(5000),
                repeatMode = RepeatMode.Reverse
            ),
            label = "rotX"
        ).value
        breathe = transition.animateFloat(
            initialValue = 1f,
            targetValue = 1.04f,
            animationSpec = infiniteRepeatable(
                animation = tween(1800),
                repeatMode = RepeatMode.Reverse
            ),
            label = "breathe"
        ).value
        glow = transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 0.55f,
            animationSpec = infiniteRepeatable(
                animation = tween(1800),
                repeatMode = RepeatMode.Reverse
            ),
            label = "glow"
        ).value
    } else {
        rotY = 0f
        rotX = 0f
        breathe = 1f
        glow = 0.35f
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(1f))
        Box(contentAlignment = Alignment.Center) {
            // Pulsing aurora glow behind the mascot.
            Box(
                modifier = Modifier.size(300.dp)
                    .graphicsLayer { alpha = glow }
                    .background(
                        Brush.radialGradient(
                            0.0f to Color(0xFF2B6BFF).copy(alpha = 0.55f),
                            0.55f to Color(0xFF22D3EE).copy(alpha = 0.25f),
                            1.0f to Color.Transparent
                        )
                    )
            )
            Image(
                painter = painterResource(id = R.drawable.mcsafe_banner),
                contentDescription = "Mascot MCSafe App",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(240.dp)
                    .graphicsLayer {
                        rotationY = rotY
                        rotationX = rotX
                        scaleX = breathe
                        scaleY = breathe
                        cameraDistance = 12f * density
                    }
            )
        }
        Spacer(Modifier.height(28.dp))
        CircularProgressIndicator(
            modifier = Modifier.size(48.dp),
            color = Color(0xFF6B9BFF),
            strokeWidth = 4.dp
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = s.misc.loadingStatus,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.75f)
        )
        Spacer(Modifier.weight(1f))
    }
}
