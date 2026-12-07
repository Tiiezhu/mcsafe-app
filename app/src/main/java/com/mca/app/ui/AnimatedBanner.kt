package com.mca.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.mca.app.BuildConfig
import com.mca.app.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// Kinetic-mograph easings (brief §4.7), private to this file.
private val amSym = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
private val amOut = CubicBezierEasing(0.42f, 0f, 0f, 1f)

private val STAGE_TOP = Color(0xFF0E1B30)
private val STAGE_BOTTOM = Color(0xFF05090F)
private val BLOB_SAFIR = Color(0xFF1E40AF)
private val BLOB_INDIGO = Color(0xFF3730A3)

// One master clock (12 s loop). Every layer derives its pose from
// the clock, so no layer needs its own timer. When motion is off
// the clock is snapped to 0 and no animation runs at all (zero CPU);
// the hooks themselves are unconditional, so toggling the setting
// mid-composition can never reorder them.
private const val CLOCK_MS = 12000

/**
 * Animated mascot banner (v1.5.3, brief §4). Same PNG as v1.5.2,
 * native Compose layers on a static navy wash (the only gradient):
 * two drifting color blobs, 14 rising particles, an orbit ellipse
 * with three dots, and the mascot bobbing/breathing with a shadow
 * that shrinks as it rises. Tap the mascot for a 650 ms spin.
 * [scrollOffsetPx] drives the parallax (mascot -0.25x, particles
 * fade over 120dp, blobs +0.1x). [mascotAnimation] is the user's
 * banner-animation setting; when off, the banner is a still image.
 *
 * v1.6.1: bila [showInfo] (hanya beranda, bukan loading screen),
 * banner jadi beberapa bagian — foto/video profil 1:1 (ketuk
 * untuk ganti, default maskot), jam + tanggal live zona waktu
 * perangkat, info versi aplikasi, dan baris status Aktif/Idle/
 * Sleep dari data nyata dengan dot berdenyut. [bannerBgFile]
 * mengganti seluruh stage maskot dengan foto/GIF/video + scrim.
 */
@Composable
fun AnimatedBanner(
    scrollOffsetPx: Int = 0,
    mascotAnimation: Boolean = true,
    onMascotTap: () -> Unit = {},
    modifier: Modifier = Modifier,
    showInfo: Boolean = false,
    accounts: List<MuseAccount> = emptyList(),
    warmAccountIds: Set<String> = emptySet(),
    textFont: BannerTextFont = BannerTextFont.SANS,
    profileKind: String? = null,
    profileFile: String? = null,
    // v1.6.3: zoom foto profil (1x–2x, default 1x).
    profileZoom: Float = 1f,
    bannerBgKind: String? = null,
    bannerBgFile: String? = null,
    onPickProfile: (() -> Unit)? = null
) {
    val s = LocalAppStrings.current
    val motionOn = rememberMotionEnabled(mascotAnimation)
    val density = LocalDensity.current
    val clock = remember { Animatable(0f) }
    LaunchedEffect(motionOn) {
        if (motionOn) {
            while (true) {
                clock.animateTo(1f, tween(CLOCK_MS, easing = LinearEasing))
                clock.snapTo(0f)
            }
        } else {
            clock.snapTo(0f)
        }
    }
    val phase = clock.value
    val twoPi = (2f * PI).toFloat()
    // Bob ±6dp, 3.4 s period; rotationY ±6deg, 5.2 s; rotationX ±3deg,
    // 6.1 s; breath 1.0 -> 1.02, 2.6 s. Cycles per 12 s clock loop.
    val bobPx = with(density) { (6.dp * sin(phase * twoPi * 3.529f)).toPx() }
    val rotY = sin(phase * twoPi * 2.308f) * 6f
    val rotX = sin(phase * twoPi * 1.967f) * 3f
    val breathe = 1f + 0.02f * (0.5f + 0.5f * sin(phase * twoPi * 4.615f))
    val bob01 = (bobPx / with(density) { 6.dp.toPx() } + 1f) / 2f
    // Blobs drift 11 s / 13.5 s, amplitude ~24dp.
    val blob1X = with(density) { (24.dp * sin(phase * twoPi * 1.091f)).toPx() }
    val blob2X = with(density) { (24.dp * cos(phase * twoPi * 0.889f)).toPx() }
    // Orbit angle, 14 s per revolution.
    val orbitAngle = phase * twoPi * 0.857f
    // Parallax from the home grid scroll.
    val parallaxPx = (scrollOffsetPx * 0.25f).coerceIn(0f, with(density) { 40.dp.toPx() })
    val particleAlpha = 1f - (scrollOffsetPx / with(density) { 120.dp.toPx() } * 0.65f)
        .coerceIn(0f, 0.65f)
    val blobParallaxPx = scrollOffsetPx * 0.1f
    // Entrance: alpha 0 -> 1, translateY 12dp -> 0, 450 ms.
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val enterAlpha by animateFloatAsState(
        if (entered) 1f else 0f,
        tween(450, easing = amOut),
        label = "bannerEnterAlpha"
    )
    val enterOffsetPx by animateFloatAsState(
        if (entered) 0f else with(density) { 12.dp.toPx() },
        tween(450, easing = amOut),
        label = "bannerEnterOffset"
    )
    // Tap-to-spin: 650 ms linear, one full turn, then back to 0.
    val spin = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    // Captured once: inside a Canvas draw scope, `density` is the
    // DrawScope's own Float scale, not the Density object.
    val densityScale = density.density

    // v1.6.1 — jam live + hitungan status (hanya bila showInfo).
    // SimpleDateFormat memakai zona waktu perangkat secara default.
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(showInfo) {
        if (showInfo) {
            while (true) {
                nowMs = System.currentTimeMillis()
                delay(1000)
            }
        }
    }
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateFormat = remember { SimpleDateFormat("EEEE, d MMM", Locale.getDefault()) }
    // v1.6.2: teks banner SELALU putih — terbaca di atas scrim /
    // latar gelap maupun stage navy. Warna yang bisa diubah user
    // kini warna teks UTAMA (MainTextColor), bukan banner.
    val bannerText = Color.White
    // Hitungan dari data nyata yang sama dengan pill kartu:
    // hangat = Aktif; tidak hangat & tidak tidur = Idle (termasuk
    // sesi kedaluwarsa yang memang tidak hangat); tidur = Sleep.
    val activeCount = accounts.count {
        it.id in warmAccountIds && !it.sleeping && !it.sessionExpired
    }
    val idleCount = accounts.count {
        it.id !in warmAccountIds && !it.sleeping
    }
    val sleepCount = accounts.count { it.sleeping }
    // Denyut dot status: infiniteTransition selalu dibuat (hook
    // tidak boleh kondisional); nilainya statis bila motion off.
    val pulse = rememberInfiniteTransition(label = "statusPulse")
    val pulseScale by pulse.animateFloat(
        1f, 1.7f,
        infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "statusPulseScale"
    )
    val pulseAlpha by pulse.animateFloat(
        0.85f, 0.25f,
        infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "statusPulseAlpha"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(240.dp),
        shape = RoundedCornerShape(20.dp),
        color = STAGE_BOTTOM
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(20.dp))
                .graphicsLayer {
                    alpha = enterAlpha
                    translationY = enterOffsetPx
                }
        ) {
            // v1.6.1: latar banner kustom (foto/GIF/video) mengganti
            // seluruh stage maskot; bila tidak ada, stage lama.
            val hasCustomBg = bannerBgFile != null
            if (hasCustomBg) {
                // v1.6.3: latar banner dipotong native ke sudut
                // banner (clip Compose tidak memotong AndroidView).
                CustomMediaBox(
                    kind = bannerBgKind,
                    fileName = bannerBgFile,
                    modifier = Modifier.fillMaxSize(),
                    clip = MediaClip.ROUNDED,
                    cornerRadiusDp = 20f
                )
                Box(
                    modifier = Modifier.fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f))
                )
            } else {
            // Static navy wash (the only gradient in the banner).
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(listOf(STAGE_TOP, STAGE_BOTTOM))
                    )
            )
            // Two drifting color blobs.
            Box(
                modifier = Modifier
                    .size(220.dp)
                    .align(Alignment.TopStart)
                    .offset {
                        IntOffset(
                            (-40.dp.toPx() + blob1X).roundToInt(),
                            (-60.dp.toPx() + blobParallaxPx).roundToInt()
                        )
                    }
                    .background(
                        Brush.radialGradient(
                            0f to BLOB_SAFIR.copy(alpha = 0.14f),
                            1f to Color.Transparent
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .size(200.dp)
                    .align(Alignment.BottomEnd)
                    .offset {
                        IntOffset(
                            (30.dp.toPx() + blob2X).roundToInt(),
                            (40.dp.toPx() - blobParallaxPx).roundToInt()
                        )
                    }
                    .background(
                        Brush.radialGradient(
                            0f to BLOB_INDIGO.copy(alpha = 0.10f),
                            1f to Color.Transparent
                        )
                    )
            )
            // 14 rising particles (rise and fall, no pop on loop).
            Canvas(modifier = Modifier.fillMaxSize()) {
                for (i in 0 until 14) {
                    val p = (phase + i / 14f) % 1f
                    val rise = sin(p * PI).toFloat()
                    val x = size.width * ((i * 0.37f + 0.11f) % 1f)
                    val y = size.height * (0.85f - 0.55f * rise)
                    val alpha = (0.25f + 0.35f * rise) * particleAlpha
                    drawCircle(
                        color = Color(0xFFBFDBFE).copy(alpha = alpha),
                        radius = (1f + (i % 3) * 0.5f) * densityScale,
                        center = Offset(x, y)
                    )
                }
            }
            // Orbit ellipse + three dots.
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height * 0.55f
                val rx = size.width * 0.42f
                val ry = size.height * 0.30f
                drawOval(
                    color = Color.White.copy(alpha = 0.14f),
                    topLeft = Offset(cx - rx, cy - ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 1f * densityScale
                    )
                )
                val dotColors = listOf(
                    Color(0xFF8FB0F7),
                    Color(0xFFE9EEF6),
                    Color(0xFF7E9CCB)
                )
                dotColors.forEachIndexed { i, c ->
                    val a = orbitAngle + i * twoPi / 3f
                    drawCircle(
                        color = c,
                        radius = 3f * densityScale,
                        center = Offset(
                            cx + rx * cos(a),
                            cy + ry * sin(a)
                        )
                    )
                }
            }
            // Mascot + shadow (shadow shrinks as the mascot rises).
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset { IntOffset(0, (-parallaxPx - bobPx).roundToInt()) }
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = (-4).dp)
                        .size(110.dp, 10.dp)
                        .graphicsLayer {
                            scaleX = 1f - bob01 * 0.15f
                            scaleY = 1f - bob01 * 0.15f
                            alpha = 0.35f * (1f - bob01 * 0.3f)
                        }
                        .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                )
                Image(
                    painter = painterResource(R.drawable.mcsafe_banner),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .height(210.dp)
                        .graphicsLayer {
                            rotationY = rotY + spin.value
                            rotationX = rotX
                            scaleX = breathe
                            scaleY = breathe
                            cameraDistance = 12f * density.density
                        }
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null
                        ) {
                            onMascotTap()
                            scope.launch {
                                if (spin.isRunning) return@launch
                                spin.animateTo(
                                    360f,
                                    tween(650, easing = LinearEasing)
                                )
                                spin.snapTo(0f)
                            }
                        }
                )
            }
            } // else: stage maskot
            // v1.6.1 — info beranda di atas stage / latar kustom.
            if (showInfo) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Foto/video profil 1:1 (ketuk untuk ganti);
                        // default maskot, dipotong lingkaran.
                        Box(
                            modifier = Modifier.size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .then(
                                    if (onPickProfile != null) {
                                        Modifier.clickable(onClick = onPickProfile)
                                    } else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (profileFile != null) {
                                // v1.6.3: video/GIF dipotong native ke
                                // lingkaran (clip Compose tidak memotong
                                // AndroidView); zoom di dalam lingkaran.
                                CustomMediaBox(
                                    kind = profileKind,
                                    fileName = profileFile,
                                    modifier = Modifier.fillMaxSize(),
                                    clip = MediaClip.CIRCLE,
                                    zoom = profileZoom
                                )
                            } else {
                                Image(
                                    painter = painterResource(R.drawable.mcsafe_banner),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                        .graphicsLayer {
                                            scaleX = profileZoom
                                            scaleY = profileZoom
                                        }
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = timeFormat.format(Date(nowMs)),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = textFont.family
                                ),
                                fontWeight = FontWeight.Bold,
                                color = bannerText
                            )
                            Text(
                                text = dateFormat.format(Date(nowMs)),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = textFont.family
                                ),
                                color = bannerText.copy(alpha = 0.85f)
                            )
                            Text(
                                text = "v${BuildConfig.VERSION_NAME} " +
                                    "(${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = textFont.family
                                ),
                                color = bannerText.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        BannerStatusItem(
                            count = activeCount,
                            label = s.accounts.statusActive,
                            dotColor = MaterialTheme.colorScheme.tertiary,
                            textColor = bannerText,
                            fontFamily = textFont.family,
                            motionOn = motionOn,
                            pulseScale = pulseScale,
                            pulseAlpha = pulseAlpha
                        )
                        BannerStatusItem(
                            count = idleCount,
                            label = s.accounts.statusIdle,
                            dotColor = Color.White.copy(alpha = 0.7f),
                            textColor = bannerText,
                            fontFamily = textFont.family,
                            motionOn = motionOn,
                            pulseScale = pulseScale,
                            pulseAlpha = pulseAlpha
                        )
                        BannerStatusItem(
                            count = sleepCount,
                            label = s.accounts.statusSleep,
                            dotColor = MaterialTheme.colorScheme.primary,
                            textColor = bannerText,
                            fontFamily = textFont.family,
                            motionOn = motionOn,
                            pulseScale = pulseScale,
                            pulseAlpha = pulseAlpha
                        )
                    }
                }
            }
        }
    }
}

/** Satu hitungan status banner (v1.6.1): dot berdenyut + "n Label". */
@Composable
private fun BannerStatusItem(
    count: Int,
    label: String,
    dotColor: Color,
    textColor: Color,
    fontFamily: FontFamily,
    motionOn: Boolean,
    pulseScale: Float,
    pulseAlpha: Float
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(12.dp),
            contentAlignment = Alignment.Center
        ) {
            // Cincin denyut (hanya bila motion on).
            if (motionOn) {
                Box(
                    modifier = Modifier.size(12.dp)
                        .graphicsLayer {
                            scaleX = pulseScale
                            scaleY = pulseScale
                            alpha = pulseAlpha
                        }
                        .background(dotColor, CircleShape)
                )
            }
            Box(
                modifier = Modifier.size(8.dp)
                    .background(dotColor, CircleShape)
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = "$count $label",
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = fontFamily),
            fontWeight = FontWeight.SemiBold,
            color = textColor
        )
    }
}
