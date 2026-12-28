package app.hod.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.hod.ui.theme.Hod
import app.hod.ui.theme.LocalInk
import app.hod.ui.theme.Txt
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

/** Epoch millis that advance once a second, on the second. */
@Composable
fun rememberSeconds(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000 - now % 1000)
        }
    }
    return now
}

/**
 * Digits that roll when they change, always laid out left to right.
 *
 * Pashto digits differ a lot in width, so each keeps its own. The running
 * seconds sit in a slot of fixed width, which holds everything before them still.
 */
@Composable
fun Rolling(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = LocalInk.current) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val local = text.any { it in '۰'..'۹' }
    val seconds = if (':' in text) 2 else 0
    val slot = remember(style, density, local, seconds) {
        with(density) { (if (local) '۰'..'۹' else '0'..'9').maxOf { measurer.measure("$it", style).size.width } * seconds }
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(modifier.clearAndSetSemantics { contentDescription = text }, verticalAlignment = Alignment.CenterVertically) {
            val lead = text.dropLast(seconds)
            // Keyed from the right, so that 9 turning into 10 rolls the last digit.
            lead.forEachIndexed { i, ch -> key(lead.length - i) { Rolled(ch, style, color) } }
            if (seconds > 0) Row(Modifier.width(with(density) { slot.toDp() })) { text.takeLast(seconds).forEach { Rolled(it, style, color) } }
        }
    }
}

@Composable
private fun Rolled(ch: Char, style: TextStyle, color: Color) {
    if (!ch.isDigit()) return Txt(ch.toString(), style, color = color)
    AnimatedContent(
        ch, contentAlignment = Alignment.Center, label = "digit",
        transitionSpec = {
            (slideInVertically(spring(0.8f, 500f)) { -it / 2 } + fadeIn(tween(160))) togetherWith
                (slideOutVertically(spring(0.9f, 500f)) { it / 2 } + fadeOut(tween(120))) using SizeTransform(clip = false)
        },
    ) { Txt(it.toString(), style, color = color) }
}

/** Where [style] puts its baseline, for lining rolling digits up with words. */
@Composable
fun rememberBaseline(style: TextStyle): Int {
    val measurer = rememberTextMeasurer()
    return remember(style, LocalDensity.current) { measurer.measure("0", style).firstBaseline.toInt() }
}

/** A progress ring that grows into place and follows the reading direction. */
@Composable
fun Ring(
    fraction: Float, from: Color, to: Color, modifier: Modifier = Modifier, stroke: Dp = 14.dp, track: Color = Hod.colors.fill,
    animate: Boolean = true, content: @Composable () -> Unit = {},
) {
    val shown = remember { Animatable(if (animate) 0f else fraction) }
    LaunchedEffect(fraction) { shown.animateTo(fraction, spring(dampingRatio = 0.82f, stiffness = 60f)) }
    val label = Hod.s.percent(fraction)
    Box(modifier.semantics { contentDescription = label }, Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) { ring(shown.value, from, to, stroke.toPx(), track) }
        content()
    }
}

fun DrawScope.ring(fraction: Float, from: Color, to: Color, stroke: Float, track: Color, inset: Float = 0f) {
    val r = size.minDimension / 2 - stroke / 2 - inset
    if (r <= 0) return
    drawCircle(track, r, style = Stroke(stroke))
    if (fraction <= 0.003f) return
    val mirror = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
    val sweep = 360f * fraction.coerceIn(0f, 1f)
    val box = Size(r * 2, r * 2)
    val at = Offset(center.x - r, center.y - r)
    // Drawn clockwise and mirrored, so one gradient serves both directions.
    withMirror(mirror) {
        rotate(-90f) {
            if (sweep >= 359.5f) drawCircle(Brush.sweepGradient(listOf(from, to, from), center), r, style = Stroke(stroke))
            else {
                val lead = Math.toDegrees((stroke / 2 / r).toDouble()).toFloat()
                rotate(-lead) {
                    val end = ((sweep + 2 * lead) / 360f).coerceIn(0.02f, 1f)
                    drawArc(
                        Brush.sweepGradient(0f to from, end to to, 1f to to, center = center),
                        lead, sweep, false, at, box, style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                }
            }
        }
    }
}

private inline fun DrawScope.withMirror(sign: Float, block: DrawScope.() -> Unit) {
    drawContext.canvas.save()
    if (sign < 0) {
        drawContext.canvas.translate(size.width, 0f)
        drawContext.canvas.scale(-1f, 1f)
    }
    block()
    drawContext.canvas.restore()
}

@Composable
fun Bar(fraction: Float, color: Color, track: Color, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    val shown by animateFloatAsState(fraction.coerceIn(0f, 1f), spring(0.85f, 90f), label = "bar")
    val label = Hod.s.percent(fraction)
    Canvas(modifier.fillMaxWidth().height(height).semantics { contentDescription = label }) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = r)
        if (shown > 0) {
            val w = (size.width * shown).coerceIn(size.height, size.width)
            val x = if (layoutDirection == LayoutDirection.Rtl) size.width - w else 0f
            drawRoundRect(color, Offset(x, 0f), Size(w, size.height), r)
        }
    }
}

/** The round check of a habit: progress as a ring, then a solid mark that pops in. */
@Composable
fun CheckRing(fraction: Float, done: Boolean, color: Color, modifier: Modifier = Modifier, size: Dp = 36.dp, plus: Boolean = false) {
    val c = Hod.colors
    val fill by animateFloatAsState(if (done) 1f else 0f, spring(0.55f, 380f), label = "check")
    val shown by animateFloatAsState(fraction, spring(0.8f, 160f), label = "part")
    Canvas(modifier.size(size)) {
        val stroke = this.size.minDimension * 0.085f
        ring(shown, color, color, stroke, c.faint.copy(alpha = 0.30f))
        if (fill > 0.01f) {
            drawCircle(color, this.size.minDimension / 2 * fill.coerceAtMost(1.08f))
            tick(Color.White, fill.coerceIn(0f, 1f))
        } else if (plus) {
            val a = this.size.minDimension * 0.17f
            drawLine(color, center.copy(x = center.x - a), center.copy(x = center.x + a), stroke, StrokeCap.Round)
            drawLine(color, center.copy(y = center.y - a), center.copy(y = center.y + a), stroke, StrokeCap.Round)
        }
    }
}

fun DrawScope.tick(color: Color, amount: Float = 1f, scale: Float = 1f) {
    val u = size.minDimension * 0.46f * scale
    val a = Offset(center.x - u * 0.40f, center.y + u * 0.03f)
    val b = Offset(center.x - u * 0.09f, center.y + u * 0.32f)
    val e = Offset(center.x + u * 0.43f, center.y - u * 0.30f)
    val path = Path().apply {
        moveTo(a.x, a.y)
        val first = (amount / 0.4f).coerceAtMost(1f)
        lineTo(a.x + (b.x - a.x) * first, a.y + (b.y - a.y) * first)
        if (amount > 0.4f) {
            val second = (amount - 0.4f) / 0.6f
            lineTo(b.x + (e.x - b.x) * second, b.y + (e.y - b.y) * second)
        }
    }
    drawPath(path, color, style = Stroke(u * 0.19f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** A burst of paper that falls once. */
@Composable
fun Confetti(colors: List<Color>, modifier: Modifier = Modifier) {
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) { time.animateTo(1f, tween(4200, easing = LinearEasing)) }
    val bits = remember {
        val r = Random(7)
        List(130) { floatArrayOf(r.nextFloat(), r.nextFloat(), r.nextFloat(), r.nextFloat(), r.nextFloat(), r.nextFloat()) }
    }
    Canvas(modifier.fillMaxSize()) {
        val t = time.value
        if (t >= 1f) return@Canvas
        bits.forEachIndexed { i, b ->
            val delay = b[4] * 0.12f
            val p = ((t - delay) / (1 - delay)).coerceIn(0f, 1f)
            if (p <= 0f) return@forEachIndexed
            val angle = (-PI / 2 + (b[0] - 0.5f) * 2.2f).toFloat()
            val speed = size.height * (0.55f + b[1] * 0.75f)
            val x = size.width * 0.5f + cos(angle) * speed * p * 0.9f + sin(p * 9 + b[3] * 6) * 14.dp.toPx()
            val y = size.height * 0.46f + sin(angle) * speed * p + size.height * 1.5f * p * p
            val w = (5 + b[2] * 6).dp.toPx()
            rotate(b[3] * 360 + p * 720 * (if (b[5] > 0.5f) 1 else -1), Offset(x, y)) {
                val flip = kotlin.math.abs(cos(p * 14 + b[5] * 6))
                drawRoundRect(
                    colors[i % colors.size].copy(alpha = (1.4f - p * 1.4f).coerceIn(0f, 1f)),
                    Offset(x - w / 2, y - w * 0.3f * flip), Size(w, w * 0.6f * flip + 1f), CornerRadius(1.5.dp.toPx()),
                )
            }
        }
    }
}

/** Lets content rise into place the first time it is shown. */
@Composable
fun Appear(index: Int = 0, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * 55L)
        a.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
    }
    Box(modifier.graphicsLayer { alpha = a.value; translationY = (1 - a.value) * 26.dp.toPx() }) { content() }
}
