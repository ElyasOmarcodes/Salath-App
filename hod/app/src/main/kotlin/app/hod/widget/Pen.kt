package app.hod.widget

import android.content.Context
import android.graphics.Bitmap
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
import kotlin.math.cos
import kotlin.math.sin

fun Int.alpha(a: Float): Int = ColorUtils.setAlphaComponent(this, (a * 255).toInt().coerceIn(0, 255))

enum class WidgetStyle { AUTO, VIVID, GLASS, LIGHT, DARK }

/** The inks and the surface a widget is painted with. */
class Skin(style: WidgetStyle, val hue: Hue, systemDark: Boolean) {
    val style = if (style == WidgetStyle.AUTO) (if (systemDark) WidgetStyle.DARK else WidgetStyle.LIGHT) else style
    val onLight = this.style == WidgetStyle.LIGHT
    val ink = if (onLight) 0xFF0B0B10.toInt() else Color.WHITE
    val soft = ink.alpha(if (onLight) 0.62f else 0.78f)
    val faint = ink.alpha(if (onLight) 0.38f else 0.52f)
    val track = ink.alpha(if (onLight) 0.09f else 0.18f)
    /** Progress marks: white on colour, the habit's own hue on neutral surfaces. */
    val accent = when (this.style) {
        WidgetStyle.VIVID -> Color.WHITE
        WidgetStyle.LIGHT -> hue.light
        else -> hue.dark
    }
    val onAccent = when (this.style) {
        WidgetStyle.VIVID -> hue.bottom
        else -> Color.WHITE
    }
    val vivid = this.style == WidgetStyle.VIVID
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
    private val face: Typeface = typeface(context)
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

    fun background() {
        val r = RectF(0f, 0f, w, h)
        when (skin.style) {
            WidgetStyle.VIVID -> {
                fill(r, radius, LinearGradient(0f, 0f, 0f, h, skin.hue.top, skin.hue.bottom, Shader.TileMode.CLAMP))
                glow(r, sx(w * 0.12f), -h * 0.1f, maxOf(w, h) * 0.75f, Color.WHITE.alpha(0.26f))
                glow(r, sx(w), h * 1.1f, maxOf(w, h) * 0.6f, Color.BLACK.alpha(0.14f))
            }
            WidgetStyle.GLASS -> {
                fill(r, radius, LinearGradient(0f, 0f, 0f, h, intArrayOf(0x5C2A2A34, 0x73202028, 0x8018181E.toInt()), null, Shader.TileMode.CLAMP))
                glow(r, sx(w * 0.15f), 0f, w * 0.7f, Color.WHITE.alpha(0.16f))
            }
            WidgetStyle.LIGHT -> {
                fill(r, radius, LinearGradient(0f, 0f, 0f, h, 0xFFFFFFFF.toInt(), 0xFFF4F4F8.toInt(), Shader.TileMode.CLAMP))
                glow(r, sx(0f), 0f, maxOf(w, h) * 0.7f, skin.hue.top.alpha(0.10f))
            }
            else -> {
                fill(r, radius, LinearGradient(0f, 0f, 0f, h, 0xFF232327.toInt(), 0xFF151517.toInt(), Shader.TileMode.CLAMP))
                glow(r, sx(0f), 0f, maxOf(w, h) * 0.75f, skin.hue.top.alpha(0.22f))
            }
        }
        rim(r, radius)
    }

    /** The bright top and bottom edge that makes a surface read as glass. */
    private fun rim(r: RectF, radius: Float) {
        val strength = when (skin.style) {
            WidgetStyle.LIGHT -> 0f
            WidgetStyle.GLASS -> 0.62f
            WidgetStyle.VIVID -> 0.42f
            else -> 0.20f
        }
        if (strength == 0f) return
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(Color.WHITE.alpha(strength), Color.WHITE.alpha(strength * 0.18f), Color.WHITE.alpha(strength * 0.14f), Color.WHITE.alpha(strength * 0.55f)),
            floatArrayOf(0f, 0.28f, 0.72f, 1f), Shader.TileMode.CLAMP,
        )
        val inset = RectF(r).apply { inset(0.5f, 0.5f) }
        canvas.drawRoundRect(inset, radius - 0.5f, radius - 0.5f, paint)
    }

    private fun glow(clip: RectF, cx: Float, cy: Float, r: Float, color: Int) {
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
        icon(habitIcon(name), RectF(r).apply { inset(pad, pad) }, Color.WHITE)
    }

    // endregion
    // region Text

    private fun textPaint(size: Float, weight: Int, color: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = face
        fontVariationSettings = "'wght' $weight"
        textSize = size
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
