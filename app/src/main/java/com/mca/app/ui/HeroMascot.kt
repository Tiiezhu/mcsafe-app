package com.mca.app.ui

import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.mca.app.R
import kotlin.math.cos
import kotlin.math.sin

/**
 * Panggung maskot 3D di layar utama.
 *
 * Maskot (launcher_m.png) melayang dan miring dengan perspektif
 * nyata (graphicsLayer rotationX/rotationY + cameraDistance),
 * dikelilingi tiga titik orbit dan bayangan yang ikut mengecil
 * saat maskot naik — jadi ruang kosong di bawah daftar akun
 * terisi gerakan, bukan kekosongan.
 *
 * Hanya transform/opacity yang dianimasikan (tanpa layout shift).
 * Bila skala animasi sistem dimatikan (Pengaturan developer /
 * aksesibilitas), maskot tampil statis — animasi tidak pernah
 * menyembunyikan konten.
 */
@Composable
fun MascotStage(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    // Saklar mati bawaan sistem: animator duration scale 0 berarti
    // pengguna mematikan animasi di tingkat OS.
    val motionOn = remember {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f) != 0f
    }
    val density = LocalDensity.current.density

    // Nilai animasi; statis bila motionOn false.
    val rotY: Float
    val rotX: Float
    val floatY: Float
    val orbit: Float
    if (motionOn) {
        val transition = rememberInfiniteTransition(label = "mascot")
        rotY = transition.animateFloat(
            initialValue = -14f,
            targetValue = 14f,
            animationSpec = infiniteRepeatable(
                animation = tween(3600, easing = FastOutSlowEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "rotY"
        ).value
        rotX = transition.animateFloat(
            initialValue = 7f,
            targetValue = -7f,
            animationSpec = infiniteRepeatable(
                animation = tween(4200, easing = FastOutSlowEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "rotX"
        ).value
        floatY = transition.animateFloat(
            initialValue = -9f,
            targetValue = 9f,
            animationSpec = infiniteRepeatable(
                animation = tween(2400, easing = FastOutSlowEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "floatY"
        ).value
        orbit = transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(9000, easing = LinearEasing)
            ),
            label = "orbit"
        ).value
    } else {
        rotY = 0f
        rotX = 0f
        floatY = 0f
        orbit = 0f
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(196.dp),
        contentAlignment = Alignment.Center
    ) {
        // Cahaya latar radial di belakang maskot.
        Box(
            modifier = Modifier
                .size(180.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF2B6BFF).copy(alpha = 0.55f),
                            Color(0xFF2B6BFF).copy(alpha = 0.0f)
                        )
                    )
                )
        )
        // Elips orbit + tiga titik yang mengorbit.
        Canvas(modifier = Modifier.fillMaxWidth().height(196.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val rx = size.width * 0.40f
            val ry = size.height * 0.36f
            drawOval(
                color = Color.White.copy(alpha = 0.20f),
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
                    radius = 5.dp.toPx(),
                    center = Offset(x, y)
                )
            }
        }
        // Bayangan di bawah maskot: mengecil saat maskot naik.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .size(120.dp, 14.dp)
                .graphicsLayer {
                    val lift = (floatY + 9f) / 18f // 0..1
                    scaleX = 1f - lift * 0.22f
                    alpha = 0.32f - lift * 0.14f
                }
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f))
        )
        // Maskot dengan kemiringan 3D (perspektif nyata).
        Image(
            painter = painterResource(id = R.drawable.launcher_m),
            contentDescription = "Maskot MCA App",
            modifier = Modifier
                .size(148.dp)
                .graphicsLayer {
                    rotationY = rotY
                    rotationX = rotX
                    translationY = floatY
                    cameraDistance = 12f * density
                }
        )
    }
}
