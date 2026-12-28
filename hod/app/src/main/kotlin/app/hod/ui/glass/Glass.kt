package app.hod.ui.glass

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import app.hod.ui.theme.LocalColors
import app.hod.ui.theme.LocalSettings
import app.hod.ui.theme.rememberHaptics
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.RoundedRectangle

/** What the glass on this screen looks through to. */
val LocalBackdrop = staticCompositionLocalOf<Backdrop> { emptyBackdrop() }

/** Cards use a continuous corner; glass uses circular ones so its edge light can follow them. */
val CardShape: Shape = RoundedRectangle(26.dp)
fun smooth(radius: Dp): Shape = RoundedRectangle(radius)

/**
 * Liquid Glass as iOS 27 draws it: light frost, a lens at the rim, a thin dark
 * edge with a highlight along the top and bottom, and barely a shadow.
 *
 * The user's clarity setting moves it from ultra clear to fully tinted.
 */
@Composable
fun Modifier.glass(
    shape: Shape = CircleShape,
    tint: Color = Color.Unspecified,
    backdrop: Backdrop = LocalBackdrop.current,
    refraction: Dp = 14.dp,
    shadow: Boolean = true,
): Modifier {
    val colors = LocalColors.current
    val level = LocalSettings.current.glass
    val dark = colors.dark
    // Without blur, clear glass over text is unreadable, so older phones get a denser pane.
    val frosted = Build.VERSION.SDK_INT >= 31
    val body = when {
        tint != Color.Unspecified -> tint.copy(alpha = if (frosted) lerp(0.72f, 0.96f, level) else 0.96f)
        dark -> Color(0xFF26262B).copy(alpha = if (frosted) lerp(0.30f, 0.90f, level) else 0.95f)
        else -> Color.White.copy(alpha = if (frosted) lerp(0.28f, 0.90f, level) else 0.95f)
    }
    val tinted = tint != Color.Unspecified
    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            colorControls(brightness = if (dark) -0.02f else 0.04f, saturation = 1.6f)
            blur(lerp(3f, 12f, level).dp.toPx())
            lens(refraction.toPx(), refraction.toPx() * 1.8f, depthEffect = true)
        },
        highlight = null,
        shadow = if (shadow) ({ Shadow(radius = 14.dp, offset = DpOffset(0.dp, 3.dp), color = Color.Black.copy(alpha = if (dark) 0.28f else 0.09f)) }) else null,
        onDrawSurface = {
            drawRect(body)
            // Light pools at the top of the pane.
            drawRect(Brush.verticalGradient(0f to Color.White.copy(alpha = if (tinted) 0.20f else if (dark) 0.08f else 0.30f), 0.55f to Color.Transparent))
        },
        onDrawFront = { rim(shape, dark, tinted) },
    )
}

/** The two-part edge: a hairline that is darkest at the sides, and light on the top and bottom. */
fun DrawScope.rim(shape: Shape, dark: Boolean, tinted: Boolean = false) {
    val outline = shape.createOutline(size, layoutDirection, this)
    val hair = 1.dp.toPx()
    if (!dark) {
        val edge = Color.Black.copy(alpha = if (tinted) 0.10f else 0.13f)
        drawOutline(outline, Brush.verticalGradient(listOf(edge.copy(alpha = 0.05f), edge, edge, edge.copy(alpha = 0.09f))), style = Stroke(hair))
    }
    val top = if (tinted) 0.55f else if (dark) 0.42f else 0.95f
    val bottom = if (tinted) 0.22f else if (dark) 0.20f else 0.70f
    drawOutline(
        outline,
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = top), 0.30f to Color.White.copy(alpha = if (dark) 0.07f else 0f),
            0.72f to Color.White.copy(alpha = if (dark) 0.05f else 0f), 1f to Color.White.copy(alpha = bottom),
        ),
        style = Stroke(hair * 1.6f),
        blendMode = BlendMode.SrcOver,
    )
}

/** Glass for controls that sit on a coloured card, where there is nothing worth refracting. */
fun Modifier.paneOnColor(shape: Shape = CircleShape, strength: Float = 0.22f): Modifier = clip(shape).drawWithContent {
    drawRect(Color.White.copy(alpha = strength))
    drawContent()
    rim(shape, dark = true, tinted = true)
}

/** Presses sink a little and spring back; [scale] is how far. */
fun Modifier.tap(
    enabled: Boolean = true,
    scale: Float = 0.965f,
    role: Role? = Role.Button,
    label: String? = null,
    onLong: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val haptics = rememberHaptics()
    val amount by animateFloatAsState(if (pressed && enabled) scale else 1f, spring(dampingRatio = 0.55f, stiffness = 520f), label = "press")
    graphicsLayer {
        scaleX = amount
        scaleY = amount
    }.then(
        if (onLong != null) {
            Modifier.combinedClickable(
                interactionSource = source, indication = null, enabled = enabled, role = role, onClickLabel = label,
                onLongClick = { haptics.heavy(); onLong() }, onClick = { haptics.tap(); onClick() },
            )
        } else {
            Modifier.clickable(source, indication = null, enabled = enabled, role = role, onClickLabel = label) { haptics.tap(); onClick() }
        },
    )
}

/** The soft colour that lives behind the top of every page and gives the glass something to bend. */
fun DrawScope.aurora(a: Color, b: Color, c: Color, strength: Float) {
    val w = size.width
    fun blob(color: Color, x: Float, y: Float, r: Float, alpha: Float) {
        val center = Offset(w * x, w * y)
        drawCircle(
            Brush.radialGradient(0f to color.copy(alpha = alpha * strength), 0.5f to color.copy(alpha = alpha * strength * 0.42f), 1f to color.copy(alpha = 0f), center = center, radius = w * r),
            radius = w * r, center = center,
        )
    }
    blob(a, 0.12f, 0.02f, 0.85f, 0.55f)
    blob(b, 0.92f, 0.06f, 0.75f, 0.50f)
    blob(c, 0.55f, 0.42f, 0.60f, 0.20f)
}

/** A vivid card: a hue with light pooling at the top and depth at the bottom. */
fun Modifier.vivid(top: Color, bottom: Color, shape: Shape = CardShape): Modifier = clip(shape).drawWithContent {
    vividFill(top, bottom)
    drawContent()
    rim(shape, dark = true, tinted = true)
}

fun DrawScope.vividFill(top: Color, bottom: Color) {
    drawRect(Brush.verticalGradient(listOf(top, bottom)))
    val m = maxOf(size.width, size.height)
    val start = if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl) size.width * 0.88f else size.width * 0.12f
    val end = size.width - start
    drawRect(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.28f), Color.Transparent), Offset(start, -m * 0.06f), m * 0.72f))
    drawRect(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.16f), Color.Transparent), Offset(end, size.height + m * 0.05f), m * 0.62f))
}

