package com.mca.app.ui

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Token bayangan, teks aksen, gradasi, dan palet avatar untuk gaya
 * neumorphism + claymorphism (v1.7.0). Dipasok lewat [LocalNeo] dari
 * MuseSafeTheme agar semua komponen adaptif ke tema terang/gelap dan
 * gaya non-Lembut.
 */
@Immutable
data class NeoTokens(
    val shadowDark: Color,
    val shadowLight: Color,
    val accentText: Color,
    val gradientStart: Color,
    val gradientEnd: Color,
    val avatarPalette: List<Color>,
    val dark: Boolean
)

private val NeoAvatarPalette = listOf(
    Color(0xFFC9D0FF),
    Color(0xFFFFD3B8),
    Color(0xFFBDEBD5),
    Color(0xFFF7C6DD)
)

private val NeoPastelInk = Color(0xFF2A2F45)

private val NeoLightTokens = NeoTokens(
    shadowDark = Color(0xFFC3C9DB),
    shadowLight = Color(0xFFFFFFFF),
    accentText = Color(0xFF2A35B0),
    gradientStart = Color(0xFF5A66E8),
    gradientEnd = Color(0xFF3F49C4),
    avatarPalette = NeoAvatarPalette,
    dark = false
)

val LocalNeo: ProvidableCompositionLocal<NeoTokens> =
    staticCompositionLocalOf { NeoLightTokens }

fun neoTokensFor(
    style: AppThemeStyle,
    dark: Boolean,
    surface: Color,
    primary: Color
): NeoTokens = when {
    // Bawaan Blue = token persis; aksen lain pilihan user menurunkan
    // accentText + gradasi dari primary supaya pemilih aksen tetap hidup.
    style == AppThemeStyle.LEMBUT && !dark ->
        if (primary == Color(0xFF4A55D6)) NeoLightTokens else NeoLightTokens.copy(
            accentText = lerp(primary, Color.Black, 0.25f),
            gradientStart = lerp(primary, Color.White, 0.15f),
            gradientEnd = lerp(primary, Color.Black, 0.15f)
        )
    style == AppThemeStyle.LEMBUT && dark -> NeoTokens(
        shadowDark = Color(0xFF151927),
        shadowLight = Color(0xFF343B55),
        accentText = if (primary == Color(0xFF8B95F0)) Color(0xFFA5AEFF) else primary,
        gradientStart = if (primary == Color(0xFF8B95F0)) Color(0xFF5A66E8)
            else lerp(primary, Color.Black, 0.35f),
        gradientEnd = if (primary == Color(0xFF8B95F0)) Color(0xFF3F49C4)
            else lerp(primary, Color.Black, 0.55f),
        avatarPalette = NeoAvatarPalette,
        dark = true
    )
    else -> NeoTokens(
        shadowDark = lerp(surface, Color.Black, if (dark) 0.45f else 0.16f),
        shadowLight = lerp(surface, Color.White, if (dark) 0.14f else 0.85f),
        accentText = primary,
        gradientStart = primary,
        gradientEnd = lerp(primary, Color.Black, 0.18f),
        avatarPalette = NeoAvatarPalette,
        dark = dark
    )
}

enum class NeoElevation { TINY, SMALL, NORMAL, LARGE }

private fun NeoElevation.offsetAndBlur(): Pair<Dp, Dp> = when (this) {
    NeoElevation.TINY -> 3.dp to 8.dp
    NeoElevation.SMALL -> 6.dp to 14.dp
    NeoElevation.NORMAL -> 8.dp to 18.dp
    NeoElevation.LARGE -> 10.dp to 22.dp
}

/**
 * Cek animator scale sistem sekali saja: durasi transisi menjadi 0
 * bila pengguna mematikan animasi sistem (prefers-reduced-motion).
 * Sengaja tidak meniru cek power saver di MicroInteractions agar
 * respons sentuh tetap konsisten.
 */
@Composable
internal fun rememberNeoMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f) != 0f
    }
}

private fun Outline.toPath(): Path = Path().apply {
    when (val o = this@toPath) {
        is Outline.Rectangle -> addRect(o.rect)
        is Outline.Rounded -> addRoundRect(o.roundRect)
        is Outline.Generic -> addPath(o.path)
    }
}

/**
 * Bayangan timbul berlapis tanpa BlurMaskFilter/setShadowLayer supaya
 * stabil dengan hardware acceleration sejak minSdk 26. Area dalam shape
 * diklip keluar (ClipOp.Difference) agar kartu transparan di atas
 * wallpaper tidak keruh oleh warna bayangan.
 */
private fun DrawScope.drawNeoRaised(
    shape: Shape,
    elevation: NeoElevation,
    neo: NeoTokens,
    alphaScale: Float
) {
    if (alphaScale <= 0.01f || size.width <= 0f || size.height <= 0f) return
    val (offsetDp, blurDp) = elevation.offsetAndBlur()
    val offsetPx = offsetDp.toPx()
    val blurPx = blurDp.toPx()
    val outline = shape.createOutline(size, layoutDirection, this)
    val shapePath = outline.toPath()
    val steps = 5
    val baseAlpha = 0.34f

    clipPath(shapePath, ClipOp.Difference) {
        for (i in 1..steps) {
            val frac = i.toFloat() / steps
            val shift = offsetPx * (0.5f + 0.5f * frac)
            // Ekspansi seragam dalam piksel tetap < shift di tiap lapis
            // sehingga bayangan gelap tidak bocor ke sisi kiri-atas.
            val expand = blurPx * 0.6f * frac
            val sx = (size.width + expand) / size.width
            val sy = (size.height + expand) / size.height
            val layerAlpha = baseAlpha * (1f - (i - 1) / (steps + 0.5f)) * alphaScale

            withTransform({
                translate(left = -shift, top = -shift)
                scale(scaleX = sx, scaleY = sy, pivot = center)
            }) {
                drawOutline(outline, neo.shadowLight.copy(alpha = layerAlpha))
            }
            withTransform({
                translate(left = shift, top = shift)
                scale(scaleX = sx, scaleY = sy, pivot = center)
            }) {
                drawOutline(outline, neo.shadowDark.copy(alpha = layerAlpha))
            }
        }
    }
}

/**
 * Bayangan cekung (inset) tanpa BlurMaskFilter: potong shape dari
 * persegi luar, lalu geser hasil potongan di dalam clip shape.
 * Sisi (+d,+d) menghasilkan bayangan gelap mulus di atas-kiri dan
 * (-d,-d) highlight terang di bawah-kanan tanpa bocor ke sisi lawan.
 */
private fun DrawScope.drawNeoInset(
    shape: Shape,
    small: Boolean,
    neo: NeoTokens,
    alphaScale: Float
) {
    if (alphaScale <= 0.01f || size.width <= 0f || size.height <= 0f) return
    val offsetPx = (if (small) 3.dp else 5.dp).toPx()
    val blurPx = (if (small) 6.dp else 10.dp).toPx()
    val maxDepth = offsetPx + blurPx * 0.4f
    val outline = shape.createOutline(size, layoutDirection, this)
    val shapePath = outline.toPath()
    val pad = maxDepth + 4f
    val outerPath = Path().apply {
        addRect(Rect(-pad, -pad, size.width + pad, size.height + pad))
    }
    val invertedPath = Path().apply {
        op(outerPath, shapePath, PathOperation.Difference)
    }
    val steps = 6
    val baseAlpha = 0.32f

    clipPath(shapePath) {
        for (i in 1..steps) {
            val depth = maxDepth * (i.toFloat() / steps)
            val layerAlpha = baseAlpha * (1f - (i - 1) / (steps + 0.5f)) * alphaScale

            translate(left = depth, top = depth) {
                drawPath(invertedPath, neo.shadowDark.copy(alpha = layerAlpha))
            }
            translate(left = -depth, top = -depth) {
                drawPath(invertedPath, neo.shadowLight.copy(alpha = layerAlpha))
            }
        }
    }
}

@Composable
fun Modifier.neoRaised(
    shape: Shape,
    elevation: NeoElevation = NeoElevation.NORMAL,
    pressed: Boolean = false
): Modifier {
    val neo = LocalNeo.current
    val motionOn = rememberNeoMotionEnabled()
    val pressFraction by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = tween(durationMillis = if (motionOn) 220 else 0),
        label = "neoRaisedPress"
    )
    val smallInset = elevation == NeoElevation.TINY || elevation == NeoElevation.SMALL
    return this.drawWithContent {
        if (pressFraction < 0.99f) {
            drawNeoRaised(shape, elevation, neo, alphaScale = 1f - pressFraction)
        }
        drawContent()
        if (pressFraction > 0.01f) {
            drawNeoInset(shape, small = smallInset, neo = neo, alphaScale = pressFraction)
        }
    }
}

@Composable
fun Modifier.neoInset(
    shape: Shape,
    small: Boolean = false
): Modifier {
    val neo = LocalNeo.current
    // Digambar setelah drawContent agar tetap tampil walau pemanggil
    // menaruh .background() sesudah atau sebelum .neoInset().
    return this.drawWithContent {
        drawContent()
        drawNeoInset(shape, small = small, neo = neo, alphaScale = 1f)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NeoCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(22.dp),
    containerColor: Color? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val bg = containerColor ?: MaterialTheme.colorScheme.surface
    val interactive = onClick != null || onLongClick != null
    val cardModifier = if (interactive) {
        val interactionSource = remember { MutableInteractionSource() }
        val pressed by interactionSource.collectIsPressedAsState()
        val motionOn = rememberNeoMotionEnabled()
        val scale by animateFloatAsState(
            targetValue = if (pressed) 0.97f else 1f,
            animationSpec = tween(durationMillis = if (motionOn) 220 else 0),
            label = "neoCardScale"
        )
        // InteractionSource sendiri, bukan pressScale: detectTapGestures
        // menelan klik jika dipasangkan dengan clickable luar.
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .neoRaised(shape = shape, elevation = NeoElevation.NORMAL, pressed = pressed)
            .background(bg, shape)
            .clip(shape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick ?: {},
                onLongClick = onLongClick
            )
    } else {
        modifier
            .neoRaised(shape = shape, elevation = NeoElevation.NORMAL)
            .background(bg, shape)
            .clip(shape)
    }

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Column(modifier = cardModifier, content = content)
    }
}

@Composable
fun ClayAvatar(
    initials: String,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    seed: Int = 0,
    white: Boolean = false
) {
    val neo = LocalNeo.current
    val bg = if (white) {
        Color.White
    } else {
        neo.avatarPalette[seed.mod(neo.avatarPalette.size)]
    }
    // Di mode gelap accentText terang (~2:1 di putih), jadi digelapkan
    // agar inisial di avatar putih kartu aktif tetap lolos kontras >= 4.5:1.
    val ink = when {
        !white -> NeoPastelInk
        neo.dark -> lerp(neo.accentText, Color.Black, 0.58f)
        else -> neo.accentText
    }
    Box(
        modifier = modifier
            .size(size)
            .neoRaised(shape = CircleShape, elevation = NeoElevation.SMALL)
            .background(bg, CircleShape)
            .clip(CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials.take(2),
            color = ink,
            fontSize = (size.value * 0.33f).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun NeoIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false
) {
    val neo = LocalNeo.current
    val shape = RoundedCornerShape(16.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val motionOn = rememberNeoMotionEnabled()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = tween(durationMillis = if (motionOn) 220 else 0),
        label = "neoIconButtonScale"
    )
    val shadowMod = if (selected) {
        Modifier
            .background(MaterialTheme.colorScheme.surface, shape)
            .neoInset(shape = shape, small = true)
    } else {
        Modifier
            .neoRaised(shape = shape, elevation = NeoElevation.SMALL, pressed = pressed)
            .background(MaterialTheme.colorScheme.surface, shape)
    }

    Box(
        modifier = modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(shadowMod)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(22.dp),
            tint = if (selected) neo.accentText else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun NeoChip(
    text: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val neo = LocalNeo.current
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    // onPrimary = putih di terang, gelap di tema gelap agar kontras >= 4.5:1.
    val textColor = if (selected) MaterialTheme.colorScheme.onPrimary else neo.accentText

    if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        val pressed by interactionSource.collectIsPressedAsState()
        val motionOn = rememberNeoMotionEnabled()
        val scale by animateFloatAsState(
            targetValue = if (pressed) 0.97f else 1f,
            animationSpec = tween(durationMillis = if (motionOn) 220 else 0),
            label = "neoChipScale"
        )
        // Pembungkus transparan min 44dp menjaga target sentuh tanpa
        // membuat pil visual terlalu gemuk.
        Box(
            modifier = modifier
                .heightIn(min = 44.dp)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .neoRaised(shape = CircleShape, elevation = NeoElevation.TINY, pressed = pressed)
                    .background(bg, CircleShape)
                    .clip(CircleShape)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = text,
                    color = textColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    } else {
        Box(
            modifier = modifier
                .neoRaised(shape = CircleShape, elevation = NeoElevation.TINY)
                .background(bg, CircleShape)
                .clip(CircleShape)
                .padding(horizontal = 12.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                color = textColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun SegmentedTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val neo = LocalNeo.current
    val motionOn = rememberNeoMotionEnabled()
    val duration = if (motionOn) 300 else 0
    val containerShape = RoundedCornerShape(22.dp)
    val tabShape = RoundedCornerShape(16.dp)

    Box(modifier = modifier.fillMaxWidth()) {
        // Baki cekung dipisah di belakang Row agar bayangan inset baki
        // tidak menimpa pil tab aktif yang timbul.
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(MaterialTheme.colorScheme.surface, containerShape)
                .neoInset(shape = containerShape)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEachIndexed { index, label ->
                val active = index == selectedIndex
                val tabBg by animateColorAsState(
                    targetValue = if (active) MaterialTheme.colorScheme.surface else Color.Transparent,
                    animationSpec = tween(durationMillis = duration),
                    label = "segmentedTabBg"
                )
                val textColor by animateColorAsState(
                    targetValue = if (active) neo.accentText else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(durationMillis = duration),
                    label = "segmentedTabText"
                )
                val interactionSource = remember { MutableInteractionSource() }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .then(
                            if (active) Modifier.neoRaised(shape = tabShape, elevation = NeoElevation.SMALL)
                            else Modifier
                        )
                        .background(tabBg, tabShape)
                        .clip(tabShape)
                        .selectable(
                            selected = active,
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelect(index) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = textColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Immutable
data class NeoTab(val icon: ImageVector, val label: String)

@Composable
fun BottomTabBar(
    items: List<NeoTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val neo = LocalNeo.current
    val motionOn = rememberNeoMotionEnabled()
    val duration = if (motionOn) 300 else 0
    val barShape = RoundedCornerShape(28.dp)
    val itemShape = RoundedCornerShape(18.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .neoRaised(shape = barShape, elevation = NeoElevation.NORMAL)
            .background(MaterialTheme.colorScheme.surface, barShape)
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEachIndexed { index, tab ->
            val active = index == selectedIndex
            val tint by animateColorAsState(
                targetValue = if (active) neo.accentText else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(durationMillis = duration),
                label = "bottomTabTint"
            )
            val interactionSource = remember { MutableInteractionSource() }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .then(
                        if (active) {
                            Modifier
                                .background(MaterialTheme.colorScheme.surface, itemShape)
                                .neoInset(shape = itemShape, small = true)
                        } else {
                            Modifier
                        }
                    )
                    .clip(itemShape)
                    .selectable(
                        selected = active,
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Tab,
                        onClick = { onSelect(index) }
                    )
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = tint
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = tab.label,
                    color = tint,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun NeoToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    val motionOn = rememberNeoMotionEnabled()
    val duration = if (motionOn) 300 else 0
    val trackShape = RoundedCornerShape(16.dp)
    val trackColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        animationSpec = tween(durationMillis = duration),
        label = "neoToggleTrack"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) Color.White else MaterialTheme.colorScheme.surface,
        animationSpec = tween(durationMillis = duration),
        label = "neoToggleThumb"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 28.dp else 4.dp,
        animationSpec = tween(durationMillis = duration),
        label = "neoToggleOffset"
    )
    val interactionSource = remember { MutableInteractionSource() }

    // Area sentuh diperluas ke 64x44dp sementara jalur visual tetap 56x32dp.
    Box(
        modifier = modifier
            .size(width = 64.dp, height = 44.dp)
            .semantics {
                if (contentDescription != null) {
                    this.contentDescription = contentDescription
                }
            }
            .toggleable(
                value = checked,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Switch,
                onValueChange = onCheckedChange
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.size(width = 56.dp, height = 32.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(trackColor, trackShape)
                    .then(if (!checked) Modifier.neoInset(shape = trackShape) else Modifier)
            )
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(24.dp)
                    .neoRaised(shape = CircleShape, elevation = NeoElevation.TINY)
                    .background(thumbColor, CircleShape)
            )
        }
    }
}

@Composable
fun NeoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true
) {
    val fieldShape = RoundedCornerShape(20.dp)
    val textColor = MaterialTheme.colorScheme.onSurface
    val placeholderColor = MaterialTheme.colorScheme.onSurfaceVariant

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        textStyle = TextStyle(
            color = textColor,
            fontSize = 16.sp
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .background(MaterialTheme.colorScheme.surface, fieldShape)
                    .neoInset(shape = fieldShape)
                    .padding(
                        horizontal = 18.dp,
                        vertical = if (singleLine) 0.dp else 14.dp
                    ),
                contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        color = placeholderColor,
                        fontSize = 16.sp,
                        maxLines = if (singleLine) 1 else Int.MAX_VALUE
                    )
                }
                innerTextField()
            }
        }
    )
}

@Composable
fun RadioIndicator(
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    val motionOn = rememberNeoMotionEnabled()
    val duration = if (motionOn) 300 else 0
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        animationSpec = tween(durationMillis = duration),
        label = "radioBg"
    )
    val dotScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = duration),
        label = "radioDot"
    )

    Box(
        modifier = modifier
            .size(24.dp)
            .background(bg, CircleShape)
            .then(if (!selected) Modifier.neoInset(shape = CircleShape, small = true) else Modifier)
            .clip(CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (dotScale > 0.01f) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .graphicsLayer {
                        scaleX = dotScale
                        scaleY = dotScale
                    }
                    .background(MaterialTheme.colorScheme.onPrimary, CircleShape)
            )
        }
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    textColor: Color? = null
) {
    val shape = RoundedCornerShape(20.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val motionOn = rememberNeoMotionEnabled()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = tween(durationMillis = if (motionOn) 220 else 0),
        label = "secondaryButtonScale"
    )

    Box(
        modifier = modifier
            .heightIn(min = 54.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .neoRaised(shape = shape, elevation = NeoElevation.SMALL, pressed = pressed)
            .background(MaterialTheme.colorScheme.surface, shape)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor ?: MaterialTheme.colorScheme.onSurface,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Ikon garis 24x24 (stroke 2, ujung/sudut bulat) sesuai spesifikasi desain.
 * Stroke memakai Color.Black sebagai placeholder karena Icon(tint = ...)
 * menimpanya lewat ColorFilter saat dirender.
 */
object NeoIcons {
    val User: ImageVector by lazy {
        strokeIcon("NeoUser") {
            addCircle(12f, 8f, 4f)
            moveTo(4f, 21f)
            curveTo(4f, 17f, 8f, 15f, 12f, 15f)
            curveTo(16f, 15f, 20f, 17f, 20f, 21f)
        }
    }

    val Bell: ImageVector by lazy {
        strokeIcon("NeoBell") {
            moveTo(6f, 16f)
            lineTo(6f, 11f)
            arcTo(6f, 6f, 0f, false, true, 18f, 11f)
            lineTo(18f, 16f)
            lineTo(20f, 18f)
            lineTo(4f, 18f)
            close()
            moveTo(10f, 21f)
            lineTo(14f, 21f)
        }
    }

    val Shield: ImageVector by lazy {
        strokeIcon("NeoShield") {
            moveTo(12f, 3f)
            lineTo(20f, 6f)
            lineTo(20f, 12f)
            curveTo(20f, 17f, 16f, 20f, 12f, 21f)
            curveTo(8f, 20f, 4f, 17f, 4f, 12f)
            lineTo(4f, 6f)
            close()
        }
    }

    val Settings: ImageVector by lazy {
        strokeIcon("NeoSettings") {
            moveTo(4f, 7f)
            lineTo(20f, 7f)
            moveTo(4f, 17f)
            lineTo(20f, 17f)
            addCircle(9f, 7f, 2.5f)
            addCircle(15f, 17f, 2.5f)
        }
    }

    val Help: ImageVector by lazy {
        strokeIcon("NeoHelp") {
            addCircle(12f, 12f, 9f)
            moveTo(9.5f, 9.5f)
            arcTo(2.5f, 2.5f, 0f, false, true, 14.5f, 10f)
            curveTo(14.5f, 11.5f, 12f, 12f, 12f, 13.5f)
            moveTo(12f, 17f)
            lineTo(12.01f, 17f)
        }
    }

    val Menu: ImageVector by lazy {
        strokeIcon("NeoMenu") {
            moveTo(4f, 7f)
            lineTo(20f, 7f)
            moveTo(4f, 12f)
            lineTo(14f, 12f)
            moveTo(4f, 17f)
            lineTo(20f, 17f)
        }
    }

    val Back: ImageVector by lazy {
        strokeIcon("NeoBack") {
            moveTo(15f, 5f)
            lineTo(8f, 12f)
            lineTo(15f, 19f)
        }
    }

    val Plus: ImageVector by lazy {
        strokeIcon("NeoPlus") {
            moveTo(12f, 5f)
            lineTo(12f, 19f)
            moveTo(5f, 12f)
            lineTo(19f, 12f)
        }
    }

    val Group: ImageVector by lazy {
        strokeIcon("NeoGroup") {
            addCircle(9f, 8f, 3.5f)
            moveTo(2.5f, 20f)
            curveTo(2.5f, 16.5f, 5.5f, 15f, 9f, 15f)
            curveTo(12.5f, 15f, 15.5f, 16.5f, 15.5f, 20f)
            moveTo(16f, 5.2f)
            arcTo(3.5f, 3.5f, 0f, false, true, 16f, 11.8f)
            moveTo(17.5f, 15.3f)
            curveTo(19.8f, 15.7f, 21.5f, 17.2f, 21.5f, 20f)
        }
    }

    private fun strokeIcon(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block
            )
        }.build()

    private fun PathBuilder.addCircle(cx: Float, cy: Float, r: Float) {
        moveTo(cx + r, cy)
        arcTo(r, r, 0f, false, true, cx - r, cy)
        arcTo(r, r, 0f, false, true, cx + r, cy)
        close()
    }
}
