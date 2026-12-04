package com.mca.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Glassmorphism primitives (v1.5.2).
 *
 * Glass = translucent surface + 1dp white border + soft shadow, 20-24dp
 * corners. No backdrop blur: Compose has no cheap backdrop blur
 * (Modifier.blur is API 31+ and expensive), so the "frosted" feel
 * comes from the translucent surface over the aurora blobs behind it.
 * One accent only (AppAccent via colorScheme.primary) — no new accent
 * colors are introduced here.
 */

/** Glass surface: white 72% on light, white 10% on dark (over navy #0A1730). */
@Composable
fun glassContainerColor(): Color =
    if (isSystemInDarkTheme()) Color.White.copy(alpha = 0.10f)
    else Color.White.copy(alpha = 0.72f)

/** Glass edge: 1dp white at 22% alpha, both themes. */
fun glassBorderColor(): Color = Color.White.copy(alpha = 0.22f)

/** Glass card: translucent surface + white border, no elevation. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(20.dp),
    onClick: (() -> Unit)? = null,
    // ColumnScope receiver: Card's content slot requires it, and a plain
    // () -> Unit value cannot be passed where it is expected (run #128).
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = CardDefaults.cardColors(containerColor = glassContainerColor())
    val border = androidx.compose.foundation.BorderStroke(1.dp, glassBorderColor())
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            colors = colors,
            border = border,
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            content = content
        )
    } else {
        Card(
            modifier = modifier,
            shape = shape,
            colors = colors,
            border = border,
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            content = content
        )
    }
}

/**
 * Aurora gradient: the user's primary, then cyan, then violet.
 * The primary anchors it to the chosen AppAccent; cyan + violet
 * are the fixed aurora stops (blue mascot identity, brief §2).
 */
@Composable
fun auroraBrush(): Brush {
    val primary = MaterialTheme.colorScheme.primary
    return Brush.horizontalGradient(
        listOf(primary, Color(0xFF22D3EE), Color(0xFF8B5CF6))
    )
}

/**
 * Aurora glow button (v1.5.2 §7): the ONE primary-button style.
 * Gradient background following AppAccent, white text, pill 24dp,
 * soft colored shadow (the glow — no heavy black shadow), press
 * scale 0.97. Apply to primary actions only (Add Account, main
 * dialog actions, main performance action); secondary stays glass.
 */
@Composable
fun AuroraButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val primary = MaterialTheme.colorScheme.primary
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .shadow(
                elevation = 12.dp,
                shape = RoundedCornerShape(24.dp),
                spotColor = primary.copy(alpha = 0.45f)
            )
            .background(auroraBrush(), RoundedCornerShape(24.dp))
            .pressScale(),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = Color.White,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = Color.White.copy(alpha = 0.6f)
        ),
        shape = RoundedCornerShape(24.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = 20.dp,
            vertical = 12.dp
        )
    ) {
        Text(text, color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * Aurora background blobs (v1.5.2 §2): three soft radial-gradient
 * blobs — blue top-left, cyan top-right, violet bottom — drawn with
 * Canvas so no blur modifier is needed. Static (calm): the motion
 * budget lives on the loading screen and the mascot, not here.
 */
@Composable
fun AuroraBlobs(modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val alpha = if (dark) 0.28f else 0.38f
    Canvas(modifier = modifier.fillMaxSize()) {
        auroraBlob(
            center = Offset(size.width * 0.12f, size.height * 0.06f),
            radius = size.width * 0.55f,
            color = Color(0xFF2B6BFF),
            alpha = alpha
        )
        auroraBlob(
            center = Offset(size.width * 0.92f, size.height * 0.10f),
            radius = size.width * 0.45f,
            color = Color(0xFF22D3EE),
            alpha = alpha * 0.8f
        )
        auroraBlob(
            center = Offset(size.width * 0.55f, size.height * 0.96f),
            radius = size.width * 0.6f,
            color = Color(0xFF8B5CF6),
            alpha = alpha * 0.7f
        )
    }
}

private fun DrawScope.auroraBlob(
    center: Offset,
    radius: Float,
    color: Color,
    alpha: Float
) {
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to color.copy(alpha = alpha),
            1.0f to color.copy(alpha = 0f),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}

/** Glass pill container for the floating bottom navigation (§4). */
@Composable
fun GlassPill(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .shadow(
                elevation = 16.dp,
                shape = RoundedCornerShape(28.dp),
                spotColor = Color.Black.copy(alpha = 0.25f)
            )
            .background(glassContainerColor(), RoundedCornerShape(28.dp))
            .border(1.dp, glassBorderColor(), RoundedCornerShape(28.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        content = content
    )
}
