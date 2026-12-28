package app.hod.ui.glass

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.shadow.Shadow as SoftShadow
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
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
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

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
    val edge = remember(shape, dark, tinted) { Rim(shape, dark, tinted) }
    val light = remember(dark, tinted) {
        // Light pools at the top of the pane.
        Brush.verticalGradient(0f to Color.White.copy(alpha = if (tinted) 0.20f else if (dark) 0.08f else 0.30f), 0.55f to Color.Transparent)
    }
    if (tinted) {
        // Hardly anything shows through a coloured pane, so there is nothing to blur and bend behind it.
        val soft = if (shadow) Modifier.dropShadow(shape, SoftShadow(14.dp, Color.Black.copy(alpha = if (dark) 0.28f else 0.09f), offset = DpOffset(0.dp, 3.dp))) else Modifier
        return this.then(soft).background(tint.copy(alpha = body.alpha.coerceAtLeast(0.88f)), shape).background(light, shape).drawWithContent {
            drawContent()
            edge.draw(this)
        }
    }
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
            drawRect(light)
        },
        onDrawFront = { edge.draw(this) },
    )
}

/**
 * The two-part edge: a hairline that is darkest at the sides, and light on the top
 * and bottom. The outline is worked out once per size, not once per frame.
 */
class Rim(private val shape: Shape, private val dark: Boolean, tinted: Boolean = false) {
    private var size = Size.Unspecified
    private var way: LayoutDirection? = null
    private var outline: Outline? = null
    private val side: Brush = Color.Black.copy(alpha = if (tinted) 0.10f else 0.13f).let { Brush.verticalGradient(listOf(it.copy(alpha = 0.05f), it, it, it.copy(alpha = 0.09f))) }
    private val light: Brush = Brush.verticalGradient(
        0f to Color.White.copy(alpha = if (tinted) 0.55f else if (dark) 0.42f else 0.95f),
        0.30f to Color.White.copy(alpha = if (dark) 0.07f else 0f),
        0.72f to Color.White.copy(alpha = if (dark) 0.05f else 0f),
        1f to Color.White.copy(alpha = if (tinted) 0.22f else if (dark) 0.20f else 0.70f),
    )

    fun outline(scope: DrawScope): Outline {
        outline?.let { if (size == scope.size && way == scope.layoutDirection) return it }
        size = scope.size
        way = scope.layoutDirection
        return shape.createOutline(scope.size, scope.layoutDirection, scope).also { outline = it }
    }

    fun draw(scope: DrawScope) = with(scope) {
        val around = outline(this)
        val hair = 1.dp.toPx()
        if (!dark) drawOutline(around, side, style = Stroke(hair))
        drawOutline(around, light, style = Stroke(hair * 1.6f))
    }
}

/** The edge of a coloured surface, laid over whatever the element draws. */
fun Modifier.rim(shape: Shape): Modifier = drawWithCache {
    val edge = Rim(shape, dark = true, tinted = true)
    onDrawWithContent {
        drawContent()
        edge.draw(this)
    }
}

/** Glass for controls that sit on a coloured card, where there is nothing worth refracting. */
fun Modifier.paneOnColor(shape: Shape = CircleShape, strength: Float = 0.22f): Modifier =
    background(Color.White.copy(alpha = strength), shape).rim(shape)

/** Presses sink a little and spring back; [scale] is how far. */
@Composable
fun Modifier.tap(
    enabled: Boolean = true,
    scale: Float = 0.965f,
    role: Role? = Role.Button,
    label: String? = null,
    onLong: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    val haptics = rememberHaptics()
    return this.then(SinkElement(source, if (enabled) scale else 1f)).then(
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

/** The sinking itself, which goes straight to the layer: a press recomposes nothing. */
private data class SinkElement(val source: InteractionSource, val scale: Float) : ModifierNodeElement<SinkNode>() {
    override fun create() = SinkNode(source, scale)
    override fun update(node: SinkNode) = node.update(source, scale)
    override fun InspectorInfo.inspectableProperties() { name = "sink" }
}

private class SinkNode(private var source: InteractionSource, private var scale: Float) : Modifier.Node(), LayoutModifierNode {
    private val amount = Animatable(1f)
    private var job: Job? = null
    private val sink: GraphicsLayerScope.() -> Unit = {
        scaleX = amount.value
        scaleY = amount.value
    }

    override fun onAttach() = watch()

    fun update(source: InteractionSource, scale: Float) {
        this.scale = scale
        if (source == this.source) return
        this.source = source
        watch()
    }

    private fun watch() {
        job?.cancel()
        job = coroutineScope.launch {
            var held = 0
            source.interactions.collect {
                when (it) {
                    is PressInteraction.Press -> held++
                    is PressInteraction.Release, is PressInteraction.Cancel -> held = (held - 1).coerceAtLeast(0)
                    else -> return@collect
                }
                val to = if (held > 0) scale else 1f
                launch { amount.animateTo(to, spring(dampingRatio = 0.55f, stiffness = 520f)) }
            }
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) { placeable.placeWithLayer(0, 0, layerBlock = sink) }
    }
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

/**
 * A vivid card: a hue with light pooling at the top and depth at the bottom.
 *
 * It fills its shape instead of cutting it out of a rectangle: clipping to a
 * smooth corner costs the GPU a mask in every frame. A large card is painted into
 * a texture once and laid down from there, so that neither scrolling nor the
 * seconds running on it paint three gradients again.
 */
fun Modifier.vivid(top: Color, bottom: Color, shape: Shape = CardShape): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val coats = vividCoats(top, bottom, size, layoutDirection)
    val edge = Rim(shape, dark = true, tinted = true)
    if (Build.VERSION.SDK_INT >= 29 && size.minDimension >= 88.dp.toPx()) {
        // The light on the edge reaches a little beyond it.
        val room = 2.dp.roundToPx()
        val whole = IntSize(size.width.roundToInt() + 2 * room, size.height.roundToInt() + 2 * room)
        val card = obtainGraphicsLayer().apply {
            compositingStrategy = CompositingStrategy.Offscreen
            topLeft = IntOffset(-room, -room)
            record(size = whole) {
                inset(room.toFloat()) {
                    coats.forEach { drawOutline(outline, it) }
                    edge.draw(this)
                }
            }
        }
        onDrawWithContent {
            drawLayer(card)
            drawContent()
        }
    } else onDrawWithContent {
        coats.forEach { drawOutline(outline, it) }
        drawContent()
        edge.draw(this)
    }
}

private fun vividCoats(top: Color, bottom: Color, size: Size, way: LayoutDirection): List<Brush> {
    val m = maxOf(size.width, size.height)
    val start = if (way == LayoutDirection.Rtl) size.width * 0.88f else size.width * 0.12f
    return listOf(
        Brush.verticalGradient(listOf(top, bottom)),
        Brush.radialGradient(listOf(Color.White.copy(alpha = 0.28f), Color.Transparent), Offset(start, -m * 0.06f), m * 0.72f),
        Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.16f), Color.Transparent), Offset(size.width - start, size.height + m * 0.05f), m * 0.62f),
    )
}

fun DrawScope.vividFill(top: Color, bottom: Color) = vividCoats(top, bottom, size, layoutDirection).forEach { drawRect(it) }
