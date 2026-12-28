package app.hod.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import androidx.annotation.DrawableRes
import androidx.core.graphics.ColorUtils
import app.hod.R
import app.hod.core.habitIcon
import app.hod.domain.Hue
import app.hod.domain.Reward
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

fun Int.alpha(a: Float): Int = ColorUtils.setAlphaComponent(this, (a * 255).toInt().coerceIn(0, 255))

enum class WidgetStyle(val reward: Reward? = null) {
    AUTO, VIVID, GLASS, LIGHT, DARK,
    SUNSET(Reward.SUNSET), AURORA(Reward.AURORA), GOLD(Reward.GOLD), STARS(Reward.STARS),
}

private val gold = Hue(0xFFF9DC9A.toInt(), 0xFFC78A22.toInt(), 0xFFB67A12.toInt(), 0xFFF3C767.toInt())

/** The inks and the surface a widget is painted with. */
class Skin(style: WidgetStyle, hue: Hue, systemDark: Boolean) {
    val style = if (style == WidgetStyle.AUTO) (if (systemDark) WidgetStyle.DARK else WidgetStyle.LIGHT) else style
    val hue = if (style == WidgetStyle.GOLD) gold else hue
    val onLight = this.style == WidgetStyle.LIGHT
    val ink = if (onLight) 0xFF0B0B10.toInt() else Color.WHITE
    val soft = ink.alpha(if (onLight) 0.62f else 0.78f)
    val faint = ink.alpha(if (onLight) 0.38f else 0.52f)
    val track = ink.alpha(if (onLight) 0.09f else 0.18f)
    /** Progress marks: white on colour, the habit's own hue on neutral surfaces. */
    val accent = when (this.style) {
        WidgetStyle.VIVID, WidgetStyle.SUNSET -> Color.WHITE
        WidgetStyle.LIGHT -> this.hue.light
        else -> this.hue.dark
    }
    val onAccent = when (this.style) {
        WidgetStyle.VIVID -> hue.bottom
        WidgetStyle.SUNSET -> 0xFFB02A5B.toInt()
        WidgetStyle.GOLD -> 0xFF2A1E08.toInt()
        else -> Color.WHITE
    }
    /** Colour lies behind everything, so marks are white and tiles are panes. */
    val vivid = this.style == WidgetStyle.VIVID || this.style == WidgetStyle.SUNSET
    /** Both ends of a ring's gradient. */
    val from = if (vivid) Color.WHITE else this.hue.top
    val to = if (vivid) Color.WHITE else if (onLight) this.hue.bottom else this.hue.dark
}

enum class Side { LEFT, RIGHT, CENTER }

/** A canvas measured in dp, with the text and shape helpers the widgets share. */
class Pen(
    private val context: Context,
    val canvas: Canvas,
    val w: Float,
    val h: Float,
    val density: Float,
    val skin: Skin,
    val rtl: Boolean,
    val radius: Float,
) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val bounds = Rect()

    /** Where reading begins and ends. */
    val start = if (rtl) Side.RIGHT else Side.LEFT
    val end = if (rtl) Side.LEFT else Side.RIGHT

    /** Mirrors an x measured from the reading start. */
    fun sx(x: Float) = if (rtl) w - x else x

    fun startRect(x: Float, y: Float, width: Float, height: Float): RectF =
        if (rtl) RectF(w - x - width, y, w - x, y + height) else RectF(x, y, x + width, y + height)

    fun endRect(x: Float, y: Float, width: Float, height: Float): RectF =
        if (rtl) RectF(x, y, x + width, y + height) else RectF(w - x - width, y, w - x, y + height)

    // region Surface

    /** [square] leaves the corners to whoever clips the picture. */
    fun background(square: Boolean = false) {
        val r = RectF(0f, 0f, w, h)
        val radius = if (square) 0f else radius
        val m = maxOf(w, h)
        fun wash(vararg colors: Int, stops: FloatArray? = null) = fill(r, radius, LinearGradient(0f, 0f, 0f, h, colors, stops, Shader.TileMode.CLAMP))
        fun glow(cx: Float, cy: Float, size: Float, color: Int) = glow(r, radius, cx, cy, size, color)
        when (skin.style) {
            WidgetStyle.VIVID -> {
                wash(skin.hue.top, skin.hue.bottom)
                glow(sx(w * 0.12f), -h * 0.1f, m * 0.75f, Color.WHITE.alpha(0.26f))
                glow(sx(w), h * 1.1f, m * 0.6f, Color.BLACK.alpha(0.14f))
            }
            WidgetStyle.GLASS -> {
                wash(0x5C2A2A34, 0x73202028, 0x8018181E.toInt())
                glow(sx(w * 0.15f), 0f, w * 0.7f, Color.WHITE.alpha(0.16f))
            }
            WidgetStyle.LIGHT -> {
                wash(0xFFFFFFFF.toInt(), 0xFFF4F4F8.toInt())
                glow(sx(0f), 0f, m * 0.7f, skin.hue.top.alpha(0.10f))
            }
            WidgetStyle.SUNSET -> clipped(r, radius) {
                wash(0xFF32206B.toInt(), 0xFF8C3483.toInt(), 0xFFE2586C.toInt(), 0xFFFF9B5E.toInt(), stops = floatArrayOf(0f, 0.36f, 0.68f, 1f))
                glow(sx(w * 0.70f), h * 0.66f, m * 0.48f, 0x99FFE0A0.toInt())
                // The sun is half gone behind the hills, so that it never sits under a number.
                val sun = min(w, h) * 0.085f
                val sy = h * 0.70f
                fill(RectF(sx(w * 0.70f) - sun, sy - sun, sx(w * 0.70f) + sun, sy + sun), sun, 0x73FFE9B8)
                hills(0.70f, 0.13f, 0.0f, 0xB3602358.toInt())
                hills(0.80f, 0.12f, 2.1f, 0xE03A174A.toInt())
            }
            WidgetStyle.AURORA -> clipped(r, radius) {
                wash(0xFF071528.toInt(), 0xFF0A2C3C.toInt(), 0xFF07121F.toInt())
                stars(26, 0.6f)
                ribbon(0.52f, 0.50f, 0.3f, 0x8C3DF5A8.toInt())
                ribbon(0.66f, 0.42f, 1.9f, 0x6632D6E8)
                ribbon(0.40f, 0.36f, 3.6f, 0x669A6BFF)
                hills(0.84f, 0.09f, 1.2f, 0xCC040B14.toInt())
            }
            WidgetStyle.STARS -> clipped(r, radius) {
                wash(0xFF05060F.toInt(), 0xFF141440.toInt(), 0xFF33205C.toInt())
                glow(sx(w * 0.62f), h * 0.38f, m * 0.55f, 0x4D8C7BFF)
                glow(sx(w * 0.30f), h * 0.62f, m * 0.40f, 0x33FF8FC8)
                stars(70, 1f)
                hills(0.86f, 0.10f, 0.7f, 0xD9070716.toInt())
            }
            WidgetStyle.GOLD -> {
                wash(0xFF2B2210.toInt(), 0xFF181309.toInt(), 0xFF0E0B06.toInt())
                fill(r, radius, LinearGradient(sx(0f), 0f, sx(w), h, intArrayOf(0x00F9DC9A, 0x00F9DC9A, 0x2EF9DC9A, 0x00F9DC9A), floatArrayOf(0f, 0.30f, 0.46f, 0.64f), Shader.TileMode.CLAMP))
                glow(sx(w * 0.1f), -h * 0.05f, m * 0.6f, 0x40F3C767)
            }
            else -> {
                wash(0xFF232327.toInt(), 0xFF151517.toInt())
                glow(sx(0f), 0f, m * 0.75f, skin.hue.top.alpha(0.22f))
            }
        }
        rim(r, this.radius)
    }

    private inline fun clipped(r: RectF, radius: Float, block: () -> Unit) {
        canvas.save()
        if (radius > 0) canvas.clipPath(Path().apply { addRoundRect(r, radius, radius, Path.Direction.CW) })
        block()
        canvas.restore()
    }

    /** A line of hills whose tops lie around [y] of the height; never steeper than the width allows. */
    private fun hills(y: Float, most: Float, phase: Float, color: Int) {
        val rise = min(most, most * 0.95f * w / h)
        val path = Path().apply {
            moveTo(0f, h)
            val steps = 28
            for (i in 0..steps) {
                val t = i / steps.toFloat()
                val a = t * 6.2f + phase
                lineTo(t * w, h * (y - rise * (0.55f * sin(a) + 0.30f * sin(a * 2.3f + 1f) + 0.12f * sin(a * 5.1f))))
            }
            lineTo(w, h)
            close()
        }
        paint.reset()
        paint.isAntiAlias = true
        paint.color = color
        canvas.drawPath(path, paint)
    }

    private fun stars(count: Int, strength: Float) {
        val random = Random(11)
        paint.reset()
        paint.isAntiAlias = true
        repeat((count * (w * h / 40_000f).coerceIn(0.4f, 3f)).toInt()) {
            val x = random.nextFloat() * w
            val y = random.nextFloat() * h
            val size = 0.35f + random.nextFloat() * random.nextFloat() * 1.1f
            paint.color = Color.WHITE.alpha((0.35f + random.nextFloat() * 0.6f) * strength)
            canvas.drawCircle(x, y, size, paint)
        }
    }

    /** A curtain of northern light hanging from a wavy hem. */
    private fun ribbon(y: Float, height: Float, phase: Float, color: Int) {
        val steps = 40
        paint.reset()
        paint.isAntiAlias = true
        paint.maskFilter = BlurMaskFilter(min(w, h) * 0.035f, BlurMaskFilter.Blur.NORMAL)
        val wave = { t: Float -> h * (y + 0.10f * sin(t * 5f + phase) + 0.05f * sin(t * 11f + phase * 2)) }
        val path = Path().apply {
            moveTo(0f, wave(0f))
            for (i in 1..steps) lineTo(i * w / steps, wave(i / steps.toFloat()))
            for (i in steps downTo 0) lineTo(i * w / steps, wave(i / steps.toFloat()) - h * height)
            close()
        }
        paint.shader = LinearGradient(0f, h * (y - height), 0f, h * (y + 0.12f), color.alpha(0f), color, Shader.TileMode.CLAMP)
        canvas.drawPath(path, paint)
    }

    /** The bright top and bottom edge that makes a surface read as glass. */
    private fun rim(r: RectF, radius: Float) {
        val strength = when (skin.style) {
            WidgetStyle.LIGHT -> 0f
            WidgetStyle.GLASS -> 0.62f
            WidgetStyle.VIVID, WidgetStyle.SUNSET -> 0.42f
            WidgetStyle.GOLD -> 0.80f
            WidgetStyle.AURORA, WidgetStyle.STARS -> 0.30f
            else -> 0.20f
        }
        if (strength == 0f) return
        val light = if (skin.style == WidgetStyle.GOLD) 0xFFF3C767.toInt() else Color.WHITE
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(light.alpha(strength), light.alpha(strength * 0.18f), light.alpha(strength * 0.14f), light.alpha(strength * 0.55f)),
            floatArrayOf(0f, 0.28f, 0.72f, 1f), Shader.TileMode.CLAMP,
        )
        val inset = RectF(r).apply { inset(0.5f, 0.5f) }
        canvas.drawRoundRect(inset, radius - 0.5f, radius - 0.5f, paint)
    }

    private fun glow(clip: RectF, radius: Float, cx: Float, cy: Float, r: Float, color: Int) {
        paint.reset()
        paint.isAntiAlias = true
        paint.isDither = true
        paint.shader = RadialGradient(cx, cy, r, color, color.alpha(0f), Shader.TileMode.CLAMP)
        canvas.drawRoundRect(clip, radius, radius, paint)
    }

    fun fill(r: RectF, radius: Float, shader: Shader) {
        paint.reset()
        paint.isAntiAlias = true
        paint.isDither = true
        paint.shader = shader
        canvas.drawRoundRect(r, radius, radius, paint)
    }

    fun fill(r: RectF, radius: Float, color: Int) {
        paint.reset()
        paint.isAntiAlias = true
        paint.color = color
        canvas.drawRoundRect(r, radius, radius, paint)
    }

    fun outline(r: RectF, radius: Float, width: Float, color: Int) {
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width
        paint.color = color
        val i = RectF(r).apply { inset(width / 2, width / 2) }
        canvas.drawRoundRect(i, radius - width / 2, radius - width / 2, paint)
    }

    // endregion
    // region Marks

    /** A progress ring that starts at twelve o'clock and follows the reading direction. */
    fun ring(cx: Float, cy: Float, r: Float, width: Float, fraction: Float, from: Int, to: Int, track: Int) {
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width
        paint.color = track
        canvas.drawCircle(cx, cy, r, paint)
        if (fraction <= 0.002f) return
        val sweep = 360f * fraction.coerceIn(0f, 1f) * (if (rtl) -1 else 1)
        val box = RectF(cx - r, cy - r, cx + r, cy + r)
        paint.strokeCap = Paint.Cap.ROUND
        if (fraction >= 0.999f) {
            paint.color = to
            canvas.drawCircle(cx, cy, r, paint)
        } else if (from == to) {
            paint.color = to
            canvas.drawArc(box, -90f, sweep, false, paint)
        } else {
            val f = fraction.coerceIn(0.05f, 1f)
            // The gradient's seam sits behind the starting cap, half a stroke before it.
            val lead = Math.toDegrees((width / 2 / r).toDouble()).toFloat() / 360f
            val colors = if (rtl) intArrayOf(from, to, to, from) else intArrayOf(from, from, to, from)
            val stops = if (rtl) floatArrayOf(0f, (1f - f - lead).coerceAtLeast(0f), (1f - f - lead).coerceAtLeast(0f), 1f - lead)
            else floatArrayOf(0f, lead, (f + 2 * lead).coerceAtMost(1f), 1f)
            val shader = SweepGradient(cx, cy, colors, stops)
            val rotation = if (rtl) -90f + lead * 360f else -90f - lead * 360f
            shader.setLocalMatrix(Matrix().apply { setRotate(rotation, cx, cy) })
            // The track left its transparency behind; a shader is drawn through it.
            paint.color = to
            paint.shader = shader
            canvas.drawArc(box, -90f, sweep, false, paint)
            paint.shader = null
        }
        if (width < 8f || skin.vivid) return
        // A bright bead on the leading end, as on the activity rings.
        val a = Math.toRadians((-90f + sweep).toDouble())
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE.alpha(0.85f)
        canvas.drawCircle(cx + r * cos(a).toFloat(), cy + r * sin(a).toFloat(), width * 0.17f, paint)
    }

    fun bar(r: RectF, fraction: Float, color: Int, track: Int) {
        val radius = r.height() / 2
        fill(r, radius, track)
        if (fraction <= 0f) return
        val width = (r.width() * fraction).coerceIn(r.height(), r.width())
        val f = if (rtl) RectF(r.right - width, r.top, r.right, r.bottom) else RectF(r.left, r.top, r.left + width, r.bottom)
        fill(f, radius, color)
    }

    fun check(cx: Float, cy: Float, size: Float, color: Int, stroke: Float = size * 0.16f) {
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = color
        canvas.drawPath(
            Path().apply {
                moveTo(cx - size * 0.40f, cy + size * 0.02f)
                lineTo(cx - size * 0.10f, cy + size * 0.30f)
                lineTo(cx + size * 0.42f, cy - size * 0.30f)
            },
            paint,
        )
    }

    fun icon(@DrawableRes id: Int, r: RectF, color: Int) {
        val d = context.getDrawable(id)?.mutate() ?: return
        d.setTint(color)
        // Vector drawables rasterise at their bounds, so draw in pixels to stay sharp.
        canvas.save()
        canvas.scale(1 / density, 1 / density)
        d.setBounds((r.left * density).toInt(), (r.top * density).toInt(), (r.right * density).toInt(), (r.bottom * density).toInt())
        d.draw(canvas)
        canvas.restore()
    }

    /** The rounded tile a habit's icon sits on. */
    fun tile(name: String, r: RectF, hue: Hue = skin.hue) {
        val corner = r.width() * 0.30f
        if (skin.vivid) {
            fill(r, corner, Color.WHITE.alpha(0.22f))
        } else {
            fill(r, corner, LinearGradient(0f, r.top, 0f, r.bottom, hue.top, hue.bottom, Shader.TileMode.CLAMP))
        }
        val pad = r.width() * 0.21f
        icon(habitIcon(name), RectF(r).apply { inset(pad, pad) }, if (hue === gold) skin.onAccent else Color.WHITE)
    }

    // endregion
    // region Text

    /** Setting a variation builds a new font instance, so each weight keeps its paint. */
    private fun textPaint(size: Float, weight: Int, color: Int): TextPaint = paints.get()!!.getOrPut(weight) {
        TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = typeface(context)
            fontVariationSettings = "'wght' $weight"
        }
    }.apply {
        textSize = size
        textAlign = Paint.Align.LEFT
        this.color = color
    }

    fun measure(text: String, size: Float, weight: Int): Float = textPaint(size, weight, 0).measureText(text)

    /** One line, cut with an ellipsis at [maxWidth]. Returns the width drawn. */
    fun text(text: String, x: Float, baseline: Float, size: Float, weight: Int, color: Int, side: Side = start, maxWidth: Float = w): Float {
        val p = textPaint(size, weight, color)
        val line = TextUtils.ellipsize(text, p, maxWidth.coerceAtLeast(0f), TextUtils.TruncateAt.END).toString()
        p.textAlign = when (side) {
            Side.LEFT -> Paint.Align.LEFT
            Side.RIGHT -> Paint.Align.RIGHT
            Side.CENTER -> Paint.Align.CENTER
        }
        canvas.drawText(line, x, baseline, p)
        return p.measureText(line)
    }

    /** Baseline that centres digits of [size] on [cy]. */
    fun digitBaseline(text: String, cy: Float, size: Float, weight: Int): Float {
        // Bounds are whole pixels; measure large, then scale back down.
        val p = textPaint(size * 16, weight, 0)
        p.getTextBounds(text, 0, text.length, bounds)
        return cy - (bounds.top + bounds.bottom) / 32f
    }

    /** The largest size not above [max] at which [text] fits [width]. */
    fun fit(text: String, width: Float, max: Float, weight: Int): Float {
        val at = measure(text, max, weight)
        return if (at <= width) max else max * width / at
    }

    /** Wrapped text, shrunk until it fits, centred vertically in [r]. */
    fun paragraph(text: String, r: RectF, max: Float, min: Float, weight: Int, color: Int, center: Boolean = false, maxLines: Int = 8) {
        var size = max
        var layout = layout(text, r.width(), size, weight, color, center, maxLines)
        while (size > min && (layout.height > r.height() || layout.lineCount > maxLines || layout.getEllipsisCount(layout.lineCount - 1) > 0)) {
            size -= 0.5f
            layout = layout(text, r.width(), size, weight, color, center, maxLines)
        }
        val lines = (r.height() / (layout.height / layout.lineCount)).toInt().coerceAtLeast(1)
        if (layout.lineCount > lines) layout = layout(text, r.width(), size, weight, color, center, lines)
        canvas.save()
        canvas.translate(r.left, r.top + (r.height() - layout.height) / 2)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun layout(text: String, width: Float, size: Float, weight: Int, color: Int, center: Boolean, maxLines: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, textPaint(size, weight, color), width.toInt().coerceAtLeast(1))
            .setAlignment(if (center) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(if (rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
            .setLineSpacing(0f, 1.02f)
            .setIncludePad(false)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setEllipsizedWidth(width.toInt().coerceAtLeast(1))
            .build()

    // endregion

    companion object {
        private val paints = ThreadLocal.withInitial { HashMap<Int, TextPaint>() }
        @Volatile private var cached: Typeface? = null
        fun typeface(context: Context): Typeface =
            cached ?: context.resources.getFont(R.font.vazirmatn).also { cached = it }

        inline fun draw(
            context: Context, widthDp: Float, heightDp: Float, density: Float, skin: Skin, rtl: Boolean, radius: Float,
            block: Pen.() -> Unit,
        ): Bitmap {
            val bitmap = Bitmap.createBitmap((widthDp * density).toInt().coerceAtLeast(1), (heightDp * density).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.scale(density, density)
            Pen(context, canvas, widthDp, heightDp, density, skin, rtl, radius).block()
            return bitmap
        }
    }
}
