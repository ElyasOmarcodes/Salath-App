package app.hod.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.RectF
import android.graphics.Shader
import app.hod.R
import app.hod.core.Strings
import app.hod.domain.CellState
import app.hod.domain.DAY_MS
import app.hod.domain.DayMark
import app.hod.domain.HabitState
import app.hod.domain.Hue
import app.hod.domain.Milestones
import app.hod.domain.Palette
import app.hod.domain.Quote
import app.hod.domain.Quotes
import app.hod.domain.epochDay
import app.hod.domain.weekIndex
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sqrt

/** What a tap on part of a widget does. */
sealed interface Tap {
    data object App : Tap
    data class Open(val habitId: Long) : Tap
    data class Toggle(val habitId: Long) : Tap
    data class Sos(val habitId: Long) : Tap
    /** The goal is met; ask where to go next. */
    data class Next(val habitId: Long) : Tap
    data object NextQuote : Tap
}

/** A tappable rectangle, in dp. */
class Zone(val rect: RectF, val tap: Tap, val label: String)

/**
 * The live seconds. A Chronometer owned by the launcher draws them over the
 * bitmap, so they keep ticking even when this app's process is gone.
 */
class Clock(val rect: RectF, val size: Float, val color: Int, val side: Side, val elapsedToday: Long)

class Painted(
    val bitmap: Bitmap,
    val clock: Clock?,
    val zones: List<Zone>,
    val root: Tap,
    val description: String,
)

/** Everything a widget may show, gathered once per refresh. */
class WidgetData(
    val states: List<HabitState>,
    val strings: Strings,
    val now: Long,
    val today: Long,
    val quoteSlot: Long,
    val name: String = "",
) {
    fun habit(id: Long): HabitState? = states.firstOrNull { it.habit.id == id } ?: states.firstOrNull { it.isQuit } ?: states.firstOrNull()

    /** The same data a moment later; null once the day has turned and it has to be read anew. */
    fun at(time: Long): WidgetData? {
        val x = states.firstOrNull() ?: return WidgetData(states, strings, time, today, quoteSlot, name)
        if (time < now || epochDay(time, x.zone) != today || time - now > HOUR_MS) return null
        val later = states.map { it.copy(now = time) }
        // A habit being quit may have completed a day in between.
        if (later.any { it.isQuit && it.elapsedMs / DAY_MS != it.days.toLong() }) return null
        return WidgetData(later, strings, time, today, quoteSlot, name)
    }

    /** Everything that can be seen on a widget of this kind; equal prints mean equal pictures. */
    fun fingerprint(kind: WidgetKind, config: WidgetConfig): Any {
        // The rings creep forward all day; a step too small to see is not a change.
        fun print(x: HabitState) = listOf(x.habit, x.days, x.streak, x.record, x.todayCount, (x.fraction * 400).toInt(), (x.todayFraction * 200).toInt())
        val words = listOf(strings.lang, strings.num(1), strings.date(today), name)
        return words + when (kind) {
            WidgetKind.COURAGE -> listOf(quoteSlot + config.quoteShift)
            WidgetKind.TODAY, WidgetKind.RINGS -> states.map(::print)
            WidgetKind.WEEK, WidgetKind.JOURNEY -> listOf(habit(config.habitId)?.let { print(it) + it.entries + it.attempts })
            else -> listOf(habit(config.habitId)?.let(::print))
        }
    }

    private companion object {
        const val HOUR_MS = 3_600_000L
    }
}

data class WidgetConfig(val habitId: Long = 0, val style: WidgetStyle? = null, val quoteShift: Int = 0)

enum class WidgetKind(val wCells: Int, val hCells: Int, val previewW: Int, val previewH: Int, val defaultStyle: WidgetStyle, val needsHabit: Boolean) {
    COUNTER(2, 2, 158, 158, WidgetStyle.VIVID, true),
    LIVE(4, 2, 338, 158, WidgetStyle.VIVID, true),
    COURAGE(4, 2, 338, 158, WidgetStyle.VIVID, false),
    TODAY(4, 3, 338, 250, WidgetStyle.AUTO, false),
    JOURNEY(4, 3, 338, 250, WidgetStyle.AUTO, true),
    RINGS(2, 2, 158, 158, WidgetStyle.AUTO, false),
    WEEK(4, 1, 338, 78, WidgetStyle.AUTO, true),
    PILL(2, 1, 158, 78, WidgetStyle.VIVID, true),
    ;

    fun title(s: Strings) = when (this) {
        COUNTER -> s.wCounter; LIVE -> s.wLive; COURAGE -> s.wCourage; TODAY -> s.wToday
        JOURNEY -> s.wJourney; RINGS -> s.wRings; WEEK -> s.wWeek; PILL -> s.wPill
    }

    fun about(s: Strings) = when (this) {
        COUNTER -> s.wCounterD; LIVE -> s.wLiveD; COURAGE -> s.wCourageD; TODAY -> s.wTodayD
        JOURNEY -> s.wJourneyD; RINGS -> s.wRingsD; WEEK -> s.wWeekD; PILL -> s.wPillD
    }
}

object WidgetPainter {
    /**
     * Paints one widget at exactly the size it was given.
     *
     * With [layered] the surface comes separately, so that while the launcher is
     * still stretching the old picture to a new size only the plain surface
     * stretches and the content keeps its proportions. [stillClock] draws the
     * seconds into the picture, for places that have no Chronometer.
     */
    fun paint(
        context: Context, kind: WidgetKind, config: WidgetConfig, data: WidgetData,
        widthDp: Float, heightDp: Float, density: Float, radius: Float, systemDark: Boolean,
        stillClock: Boolean = false, layered: Boolean = false,
    ): Painted {
        val state = data.habit(config.habitId)
        val hue = when (kind) {
            WidgetKind.COURAGE -> Palette.hue(((data.quoteSlot + config.quoteShift) % Palette.hues.size).toInt())
            WidgetKind.TODAY, WidgetKind.RINGS -> Palette.hue(0)
            else -> Palette.hue(state?.habit?.color ?: 0)
        }
        val skin = Skin(config.style ?: kind.defaultStyle, hue, systemDark)
        val s = data.strings
        val zones = mutableListOf<Zone>()
        var clock: Clock? = null
        var description = kind.title(s)
        val bitmap = Pen.draw(context, widthDp, heightDp, density, skin, s.rtl, radius) {
            if (!layered) background()
            if (state == null && kind != WidgetKind.COURAGE) {
                empty(s)
            } else when (kind) {
                WidgetKind.COUNTER -> counter(state!!, s)
                WidgetKind.LIVE, WidgetKind.PILL -> clock = live(state!!, s, zones)
                WidgetKind.COURAGE -> description = courage(data, config, s, zones)
                WidgetKind.TODAY -> today(data, s, zones)
                WidgetKind.JOURNEY -> journey(state!!, s)
                WidgetKind.RINGS -> rings(data, s)
                WidgetKind.WEEK -> week(state!!, s, zones)
            }
            if (kind.needsHabit && state != null) description = "${state.habit.name}: ${s.days(state.days)}"
            if (stillClock) clock?.let { c ->
                val x = when (c.side) { Side.LEFT -> c.rect.left; Side.RIGHT -> c.rect.right; Side.CENTER -> c.rect.centerX() }
                val text = s.hms(c.elapsedToday / 1000)
                text(text, x, digitBaseline("0", c.rect.centerY(), c.size, 500), c.size, 500, c.color, c.side)
            }
        }
        val root = when {
            kind.needsHabit && state != null -> if (state.choosing) Tap.Next(state.habit.id) else Tap.Open(state.habit.id)
            else -> Tap.App
        }
        return Painted(bitmap, clock, zones, root, description)
    }

    /** Only what lies behind the content. Its gradients are soft, so it can be small and be scaled up. */
    fun surface(
        context: Context, kind: WidgetKind, config: WidgetConfig, data: WidgetData,
        widthDp: Float, heightDp: Float, density: Float, radius: Float, systemDark: Boolean, square: Boolean,
    ): Bitmap {
        val hue = when (kind) {
            WidgetKind.COURAGE -> Palette.hue(((data.quoteSlot + config.quoteShift) % Palette.hues.size).toInt())
            WidgetKind.TODAY, WidgetKind.RINGS -> Palette.hue(0)
            else -> Palette.hue(data.habit(config.habitId)?.habit?.color ?: 0)
        }
        return Pen.draw(context, widthDp, heightDp, density, Skin(config.style ?: kind.defaultStyle, hue, systemDark), data.strings.rtl, radius) { background(square) }
    }

    // region Forms

    /**
     * What kind of space a widget has been given. A cell of a home screen is
     * about 60 to 90 dp wide and 60 to 120 dp high, so below [CELL] there is room
     * for one thing only.
     */
    private enum class Form { TINY, ROW, COLUMN, SQUARE, WIDE }

    private const val CELL = 112f

    private val Pen.form
        get() = when {
            w < CELL && h < CELL * 1.12f -> Form.TINY
            h < CELL && w >= CELL -> Form.ROW
            w < CELL -> Form.COLUMN
            w < 225 -> Form.SQUARE
            else -> Form.WIDE
        }

    /** Room at the edge: tight on small widgets, but never so tight that the corners bite. */
    private val Pen.edge get() = (min(w, h) * 0.105f).coerceIn(8f, 17f)

    /** A line of centred text. */
    private fun Pen.middle(text: String, baseline: Float, size: Float, weight: Int, color: Int, cx: Float = w / 2, room: Float = w - edge * 1.4f) =
        text(text, cx, baseline, size, weight, color, Side.CENTER, room)

    /** A number, its word under it, both sized to a circle or box of [d]. */
    private fun Pen.count(x: HabitState, s: Strings, cx: Float, cy: Float, d: Float) {
        val n = s.num(x.days)
        val word = d >= 40
        val size = fit(n, d * 0.86f, d * (if (word) 0.56f else 0.66f), 800)
        text(n, cx, digitBaseline(n, if (word) cy - d * 0.08f else cy, size, 800), size, 800, skin.ink, Side.CENTER, d * 1.2f)
        if (word) text(s.daysWord(x.days), cx, cy + d * 0.40f, (d * 0.18f).coerceIn(8.5f, 20f), 600, skin.soft, Side.CENTER, d)
    }

    private fun Pen.empty(s: Strings) {
        val size = min(min(w, h) * 0.42f, 44f)
        val words = h > 78 && w > 78
        val cy = if (words) h / 2 - 10 else h / 2
        fill(RectF(w / 2 - size / 2, cy - size / 2, w / 2 + size / 2, cy + size / 2), size / 2, skin.track)
        icon(R.drawable.ib_plus, RectF(w / 2 - size / 4, cy - size / 4, w / 2 + size / 4, cy + size / 4), skin.ink)
        if (words) middle(s.noHabitWidget, cy + size / 2 + 20, min(12.5f, w * 0.11f), 600, skin.soft)
    }

    /** A round check: an outline that fills with progress, then turns solid. */
    private fun Pen.tick(cx: Float, cy: Float, r: Float, x: HabitState, color: Int) {
        val c = if (skin.vivid) Color.WHITE else color
        if (x.doneToday) {
            fill(RectF(cx - r, cy - r, cx + r, cy + r), r, c)
            check(cx, cy, r * 0.95f, if (skin.vivid) skin.onAccent else Color.WHITE)
        } else {
            val width = (r * 0.18f).coerceIn(2.2f, 5f)
            ring(cx, cy, r - width / 2, width, x.todayFraction, c, c, skin.ink.alpha(0.22f))
        }
    }

    private fun mark(skin: Skin, hue: Hue) = if (skin.vivid) Color.WHITE else if (skin.onLight) hue.light else hue.dark

    /** The place for the live seconds. "00:00:00" is about 4.4 times as wide as it is high. */
    private fun Pen.clock(x: HabitState, box: RectF, size: Float, side: Side, color: Int = skin.ink) =
        Clock(box, min(size, box.width() / 4.45f), color, side, x.elapsedMs % DAY_MS)

    // endregion
    // region The day counter: a ring with the days inside

    private fun Pen.counter(x: HabitState, s: Strings) {
        val pad = edge
        // Beside the ring when the space lies down, under it otherwise.
        if (w > h * 1.45f) {
            val d = min(h - pad * 2, w * 0.46f)
            dial(x, s, sx(pad + d / 2), h / 2, d)
            val from = pad + d + pad * 0.9f
            val room = w - from - pad
            if (room < 34) return
            val lines = listOf(x.habit.name to 0, s.lead(x) to 1, s.ahead(x) to 2).take(when { h < 52 -> 1; h < 76 -> 2; else -> 3 })
            val big = (h * 0.115f).coerceIn(12.5f, 21f)
            val small = (big * 0.80f).coerceIn(10f, 15f)
            val gap = (h * 0.055f).coerceIn(3f, 11f)
            val total = big * 1.15f + (lines.size - 1) * (small * 1.25f + gap)
            var y = h / 2 - total / 2 + big * 0.95f
            lines.forEach { (text, k) ->
                if (k > 0) y += small * 1.25f + gap
                text(text, sx(from), y, if (k == 0) big else small, if (k == 0) 750 else 550, if (k == 0) skin.ink else skin.soft, start, room)
            }
            return
        }
        val spare = h - w
        val lines = when {
            w < 62 -> if (spare > 22) 1 else 0
            spare > 70 -> 3
            spare > 46 -> 2
            spare > 14 || h >= 124 -> 1
            else -> 0
        }
        val size = (w * 0.083f).coerceIn(9.5f, 15f)
        val line = size * 1.62f
        val d = min(w - pad * 2, h - pad * 2 - lines * line)
        val top = (h - d - lines * line) / 2
        dial(x, s, w / 2, top + d / 2, d)
        listOf(x.habit.name, s.lead(x), s.ahead(x)).take(lines).forEachIndexed { i, text ->
            middle(text, top + d + line * (i + 0.92f), if (i == 0) size else size * 0.9f, if (i == 0) 650 else 550, if (i == 0) skin.ink else skin.soft)
        }
    }

    /** The ring itself; it sheds the icon first and the word next as it gets smaller. */
    private fun Pen.dial(x: HabitState, s: Strings, cx: Float, cy: Float, d: Float) {
        val stroke = (d * 0.085f).coerceAtLeast(3.6f)
        val r = d / 2 - stroke / 2
        ring(cx, cy, r, stroke, x.fraction, skin.from, skin.to, skin.track)
        val inner = (r - stroke / 2) * 2
        if (inner < 78) return count(x, s, cx, cy, inner * 0.80f)
        val iconSize = inner * 0.17f
        icon(habit(x), RectF(cx - iconSize / 2, cy - inner * 0.40f, cx + iconSize / 2, cy - inner * 0.40f + iconSize), skin.accent)
        val n = s.num(x.days)
        val size = fit(n, inner * 0.74f, inner * 0.46f, 800)
        text(n, cx, digitBaseline(n, cy + inner * 0.015f, size, 800), size, 800, skin.ink, Side.CENTER)
        text(s.daysWord(x.days), cx, cy + inner * 0.35f, inner * 0.135f, 600, skin.soft, Side.CENTER)
    }

    // endregion
    // region The live clock, from one cell to the whole width

    private fun Pen.live(x: HabitState, s: Strings, zones: MutableList<Zone>): Clock? = when (form) {
        Form.TINY -> liveTiny(x, s)
        Form.ROW -> liveRow(x, s)
        Form.COLUMN -> liveColumn(x, s, zones)
        Form.SQUARE -> liveSquare(x, s, zones)
        Form.WIDE -> liveWide(x, s, zones)
    }

    private fun Pen.pace(x: HabitState, s: Strings) = if (x.streak > 0) s.streak(x.streak) else s.noStreak

    private fun Pen.liveTiny(x: HabitState, s: Strings): Clock? {
        val seconds = x.isQuit && h >= 56
        val size = min(w / 5.1f, h * 0.17f).coerceAtMost(17f)
        val foot = if (seconds) size * 1.5f else 0f
        val bar = h >= 84
        val room = h - edge * 2 - foot - (if (bar) 9 else 0)
        count(x, s, w / 2, edge + room / 2 + room * 0.02f, min(room * 1.06f, w - edge * 1.2f))
        val y = h - edge - (if (bar) 9 else 0) - foot
        if (bar) bar(RectF(edge + 3, h - edge - 5, w - edge - 3, h - edge), x.fraction, skin.accent, skin.track)
        return if (seconds) clock(x, RectF(3f, y, w - 3, y + foot), size, Side.CENTER, skin.soft) else null
    }

    private fun Pen.liveRow(x: HabitState, s: Strings): Clock? {
        val pad = edge.coerceAtLeast(10f)
        val wide = w >= 225
        val t = min(h - pad * 2, if (wide) 46f else 40f)
        val bar = h >= 88
        val cy = if (bar) (h - 12) / 2 else h / 2
        val tile = w >= 104
        if (tile) this.tile(x.habit.icon, startRect(pad, cy - t / 2, t, t))
        val from = if (tile) pad + t + 10 else pad
        if (bar) bar(RectF(pad, h - pad - 3, w - pad, h - pad + 3), x.fraction, skin.accent, skin.track)

        val n = s.num(x.days)
        val low = h < 50
        val right = if (wide || low) w * 0.36f else 0f
        val room = w - from - pad - right
        val size = fit(n, room * 0.62f, (h * 0.32f).coerceIn(17f, 34f), 800)
        // One line when it is low, two when there is height for them.
        val y = if (low) cy else cy - size * 0.34f
        val nw = text(n, sx(from), digitBaseline(n, y, size, 800), size, 800, skin.ink)
        text(s.daysWord(x.days), sx(from + nw + 5), y + size * 0.32f, (size * 0.44f).coerceIn(10f, 15f), 650, skin.soft, start, room - nw - 5)
        val under = y + size * 0.62f
        val small = (size * 0.44f).coerceIn(10f, 14f)
        if (wide || low) {
            if (!low) text(if (wide) x.habit.name else pace(x, s), sx(from), under + small * 0.95f, small, 600, skin.soft, start, room)
            if (x.isQuit) return clock(x, endRect(pad, cy - 20, right, 40f), (h * 0.27f).coerceIn(14f, 26f), end)
            if (!low || wide) text(pace(x, s), sx(w - pad), cy + 4.5f, 12.5f, 600, skin.soft, end, right)
            return null
        }
        if (x.isQuit) {
            val c = (size * 0.60f).coerceIn(12f, 17f)
            return clock(x, startRect(from, under - c * 0.1f, w - from - 6, c * 1.5f), c, start, skin.soft)
        }
        text(pace(x, s), sx(from), under + small * 0.95f, small, 550, skin.soft, start, room)
        return null
    }

    private fun Pen.liveColumn(x: HabitState, s: Strings, zones: MutableList<Zone>): Clock? {
        val pad = edge
        val t = min(w * 0.42f, 36f)
        tile(x.habit.icon, RectF(w / 2 - t / 2, pad + 3, w / 2 + t / 2, pad + 3 + t))
        var top = pad + 3 + t
        if (h >= 200) {
            middle(x.habit.name, top + 17, 11f, 650, skin.ink)
            top += 20
        }
        val sos = x.isQuit && h >= 210
        val r = 17f
        var bottom = h - pad - 5
        bar(RectF(pad + 2, bottom - 3, w - pad - 2, bottom + 3), x.fraction, skin.accent, skin.track)
        bottom -= 10
        if (sos) {
            val cy = bottom - r
            fill(RectF(w / 2 - r, cy - r, w / 2 + r, cy + r), r, if (skin.vivid) Color.WHITE.alpha(0.22f) else skin.track)
            icon(R.drawable.ic_lifebuoy, RectF(w / 2 - 9, cy - 9, w / 2 + 9, cy + 9), skin.ink)
            zones += Zone(RectF(0f, cy - r - 5, w, cy + r + 5), Tap.Sos(x.habit.id), s.sos)
            bottom -= r * 2 + 5
        }
        val size = min(w / 5.1f, 17f)
        val foot = size * 1.7f
        val room = bottom - top - foot
        count(x, s, w / 2, top + room / 2, min(room * 0.98f, w - pad * 1.2f))
        if (x.isQuit) return clock(x, RectF(3f, bottom - foot, w - 3, bottom), size, Side.CENTER, skin.soft)
        middle(pace(x, s), bottom - foot * 0.35f, 10.5f, 550, skin.soft)
        return null
    }

    private fun Pen.liveSquare(x: HabitState, s: Strings, zones: MutableList<Zone>): Clock? {
        val pad = edge
        val t = (h * 0.18f).coerceIn(24f, 34f)
        val sos = x.isQuit && w >= 150 && h >= 140
        tile(x.habit.icon, startRect(pad, pad, t, t))
        text(x.habit.name, sx(pad + t + 8), pad + t * 0.66f, (t * 0.45f).coerceIn(11.5f, 15f), 700, skin.ink, start, w - pad * 2 - t - 8 - (if (sos) t + 4 else 0f))
        if (sos) {
            val b = endRect(pad - 2, pad - 1, t + 2, t + 2)
            fill(b, t / 2 + 1, if (skin.vivid) Color.WHITE.alpha(0.22f) else skin.track)
            icon(R.drawable.ic_lifebuoy, RectF(b).apply { inset(t * 0.25f, t * 0.25f) }, skin.ink)
            zones += Zone(RectF(b).apply { inset(-5f, -5f) }, Tap.Sos(x.habit.id), s.sos)
        }
        val lines = when { h >= 236 -> 2; h >= 172 -> 1; else -> 0 }
        val barY = h - pad - 7 - lines * 18
        bar(RectF(pad, barY, w - pad, barY + 7), x.fraction, skin.accent, skin.track)
        if (lines > 0) text(s.ahead(x), sx(pad), h - pad - 1 - (lines - 1) * 18, 11.5f, 550, skin.soft, start, w - pad * 2)
        if (lines > 1) text(s.lead(x), sx(pad), h - pad - 1, 11.5f, 550, skin.soft, start, w - pad * 2)

        val top = pad + t + 4
        val room = barY - top - 6
        val small = min((w - pad * 2) / 5.4f, room * 0.27f).coerceIn(12f, 27f)
        val n = s.num(x.days)
        val size = fit(n, w * 0.52f, (room - small * 1.35f) * 0.98f, 800)
        val block = size * 0.86f + small * 1.35f
        val y0 = top + (room - block) / 2
        val nw = text(n, sx(pad), digitBaseline(n, y0 + size * 0.43f, size, 800), size, 800, skin.ink)
        text(s.daysWord(x.days), sx(pad + nw + 6), y0 + size * 0.80f, (size * 0.30f).coerceIn(10.5f, 18f), 650, skin.soft, start, w - pad * 2 - nw - 6)
        val y1 = y0 + size * 0.88f
        if (x.isQuit) return clock(x, startRect(pad, y1, w - pad * 2, small * 1.45f), small, start)
        text(pace(x, s), sx(pad), y1 + small * 1.0f, min(small, 14f), 600, skin.soft, start, w - pad * 2)
        return null
    }

    private fun Pen.liveWide(x: HabitState, s: Strings, zones: MutableList<Zone>): Clock? {
        val pad = 17f
        val tall = h >= 200
        val tileSize = if (tall) 38f else if (h < 130) 27f else 30f
        val top = if (h < 130) 12f else 15f
        tile(x.habit.icon, startRect(pad, top, tileSize, tileSize))

        val sosW = if (x.isQuit) tileSize + 4 else 0f
        text(x.habit.name, sx(pad + tileSize + 9), top + tileSize * 0.68f, if (tall) 18f else 15f, 700, skin.ink, start, w - pad * 2 - tileSize - 14 - sosW - 6)
        if (sosW > 0) {
            val r = endRect(pad - 3, top - 2, sosW, sosW)
            fill(r, sosW / 2, if (skin.vivid) Color.WHITE.alpha(0.22f) else skin.track)
            icon(R.drawable.ic_lifebuoy, RectF(r).apply { inset(sosW * 0.25f, sosW * 0.25f) }, skin.ink)
            zones += Zone(RectF(r).apply { inset(-5f, -5f) }, Tap.Sos(x.habit.id), s.sos)
        }

        val barH = if (tall) 10f else 8f
        val footY = h - 15f
        val showFoot = h >= 132
        val barY = if (showFoot) footY - 24 else h - 21f
        val midTop = top + tileSize + 2
        val cy = (midTop + barY) / 2

        val n = s.num(x.days)
        val numberMax = (barY - midTop) * 0.92f
        val number = fit(n, w * 0.34f, min(numberMax, if (tall) 118f else 74f), 800)
        val nw = text(n, sx(pad), digitBaseline(n, cy, number, 800), number, 800, skin.ink)
        text(s.daysWord(x.days), sx(pad + nw + 7), cy + number * 0.33f, (number * 0.27f).coerceIn(11f, 22f), 650, skin.soft)

        // Seconds for a habit being quit; the running streak for one being built.
        var clock: Clock? = null
        if (x.isQuit) {
            val size = min(w * 0.092f, number * 0.56f).coerceAtLeast(16f)
            clock = clock(x, endRect(pad, cy + number * 0.33f - size * 1.2f, w * 0.46f, size * 1.5f), size, end)
        } else {
            text(pace(x, s), sx(w - pad), cy + number * 0.33f, if (tall) 16f else 13.5f, 600, skin.soft, end, w * 0.42f)
        }

        bar(RectF(pad, barY, w - pad, barY + barH), x.fraction, skin.accent, skin.track)
        if (showFoot) {
            text(s.lead(x), sx(pad), footY, 11.5f, 550, skin.soft, start, w * 0.55f)
            text(s.ahead(x), sx(w - pad), footY, 11.5f, 550, skin.soft, end, w * 0.36f)
        }
        return clock
    }

    // endregion
    // region Words of courage

    private fun Pen.courage(data: WidgetData, config: WidgetConfig, s: Strings, zones: MutableList<Zone>): String {
        val q: Quote = Quotes.at(data.quoteSlot + config.quoteShift)
        val pad = edge.coerceAtLeast(10f)
        // The words grow with the space they have.
        val most = (sqrt(w * h) / 9.8f).coerceIn(12f, 32f)
        val button = if (h >= CELL && w >= CELL) 30f else 0f
        if (button == 0f) {
            // No room for a button: the whole widget turns the page.
            val side = if (w >= 200) 26f else 0f
            paragraph(s.quote(q), if (rtl) RectF(pad + side, pad * 0.6f, w - pad, h - pad * 0.6f) else RectF(pad, pad * 0.6f, w - pad - side, h - pad * 0.6f), most, 8f, 700, skin.ink, center = w < CELL, maxLines = 14)
            if (side > 0) icon(R.drawable.ib_arrows_clockwise, endRect(pad, h / 2 - 7.5f, 15f, 15f), skin.soft)
            zones += Zone(RectF(0f, 0f, w, h), Tap.NextQuote, s.next)
            return s.quote(q)
        }
        val mark = if (h >= 136) 26f else 0f
        if (mark > 0) icon(R.drawable.ic_quotes, startRect(pad - 2, 11f, mark, mark), skin.ink.alpha(if (skin.onLight) 0.20f else 0.42f))
        val foot = 40f
        paragraph(s.quote(q), RectF(pad, if (mark > 0) 34f else 10f, w - pad, h - foot), most, 9.5f, 700, skin.ink, maxLines = 12)
        val source = s.source(q) ?: (s.app + (if (data.name.isBlank()) "" else " • " + data.name))
        text(source, sx(pad), h - 17, 11.5f, 550, skin.soft, start, w - pad * 2 - 40)
        val b = endRect(pad - 5, h - 41, button, button)
        fill(b, 15f, if (skin.vivid) Color.WHITE.alpha(0.22f) else skin.track)
        icon(R.drawable.ib_arrows_clockwise, RectF(b).apply { inset(7.5f, 7.5f) }, skin.ink)
        zones += Zone(RectF(b).apply { inset(-7f, -7f) }, Tap.NextQuote, s.next)
        return s.quote(q)
    }

    // endregion
    // region Today: a list, a set of icons, or a single ring

    private fun Pen.today(data: WidgetData, s: Strings, zones: MutableList<Zone>) {
        val due = data.states.filter { it.scheduledToday }
        // Unfinished work first; what is already behind you can wait below.
        val order = due.sortedBy { if (it.isQuit) 1 else if (it.doneToday) 2 else 0 }
        val build = due.filter { !it.isQuit }
        val done = build.count { it.doneToday }
        when {
            form == Form.TINY -> score(done, build.size, due, s)
            w >= 186 && h >= 128 -> list(data, order, done, build.size, s, zones)
            else -> icons(order, done, build.size, s, zones)
        }
    }

    private fun Pen.score(done: Int, all: Int, due: List<HabitState>, s: Strings) {
        val words = h - w > 14 && h > 72
        val d = min(w - edge * 2, h - edge * 2 - (if (words) 15 else 0))
        val cy = if (words) h / 2 - 8 else h / 2
        val stroke = (d * 0.11f).coerceAtLeast(4f)
        val part = if (all > 0) done / all.toFloat() else due.map { it.todayFraction }.average().toFloat().takeIf { !it.isNaN() } ?: 0f
        ring(w / 2, cy, d / 2 - stroke / 2, stroke, part, skin.from, skin.to, skin.track)
        if (all in 1..done) check(w / 2, cy, d * 0.46f, skin.accent, d * 0.075f)
        else {
            val text = if (all > 0) "\u2066${s.num(done)}/${s.num(all)}\u2069" else s.percent(part)
            val size = fit(text, d * 0.64f, d * 0.34f, 800)
            text(text, w / 2, digitBaseline(text, cy, size, 800), size, 800, skin.ink, Side.CENTER)
        }
        if (words) middle(s.today, cy + d / 2 + 14, 10.5f, 650, skin.soft)
    }

    /** One round button per habit, as many as there is room for. */
    private fun Pen.icons(order: List<HabitState>, done: Int, all: Int, s: Strings, zones: MutableList<Zone>) {
        val pad = edge * 0.8f
        val head = if (w >= CELL && h >= 128) 26f else 0f
        if (head > 0) {
            text(s.today, sx(pad + 4), pad + 16, 15f, 800, skin.ink)
            if (all > 0) text("\u2066${s.num(done)}/${s.num(all)}\u2069", sx(w - pad - 4), pad + 15.5f, 13f, 700, skin.soft, end)
        }
        val area = RectF(pad, pad + head, w - pad, h - pad)
        // Fewer, larger buttons beat many that no finger can hit.
        var n = order.size.coerceAtMost(MAX_ZONES)
        var cells = grid(n, area.width(), area.height(), 74f)
        while (n > 1 && cells.second < 40) { n--; cells = grid(n, area.width(), area.height(), 74f) }
        val (cols, size) = cells
        val rows = ceil(n / cols.toFloat()).toInt()
        val cw = min(area.width() / cols, size * 1.35f)
        val ch = min(area.height() / rows, size * 1.35f)
        val left = area.centerX() - cw * cols / 2
        val top = area.centerY() - ch * rows / 2
        order.take(n).forEachIndexed { i, x ->
            val inRow = if (i / cols == rows - 1) n - (rows - 1) * cols else cols
            val shift = (cols - inRow) * cw / 2
            val col = (i % cols).let { if (rtl) inRow - 1 - it else it }
            val cx = left + shift + col * cw + cw / 2
            val cy = top + (i / cols) * ch + ch / 2
            val hue = Palette.hue(x.habit.color)
            val color = mark(skin, hue)
            val r = size * 0.44f
            val stroke = (r * 0.16f).coerceIn(2.4f, 5f)
            ring(cx, cy, r - stroke / 2, stroke, if (x.isQuit) x.todayFraction else if (x.doneToday) 1f else x.todayFraction, color, color, skin.track)
            val inner = r - stroke - r * 0.10f
            val full = x.isQuit || x.doneToday
            val disc = RectF(cx - inner, cy - inner, cx + inner, cy + inner)
            if (full && !skin.vivid) fill(disc, inner, LinearGradient(0f, disc.top, 0f, disc.bottom, hue.top, hue.bottom, Shader.TileMode.CLAMP))
            else fill(disc, inner, if (full) Color.WHITE else skin.track)
            val g = inner * 0.56f
            val ink = if (full) (if (skin.vivid) skin.onAccent else Color.WHITE) else color
            if (!x.isQuit && x.doneToday) check(cx, cy, inner * 1.05f, ink)
            else icon(habit(x), RectF(cx - g, cy - g, cx + g, cy + g), ink)
            val zone = RectF(cx - cw / 2, cy - ch / 2, cx + cw / 2, cy + ch / 2)
            zones += if (x.isQuit) Zone(zone, Tap.Open(x.habit.id), x.habit.name) else Zone(zone, Tap.Toggle(x.habit.id), "${s.markDone}: ${x.habit.name}")
        }
    }

    private fun Pen.list(data: WidgetData, order: List<HabitState>, done: Int, all: Int, s: Strings, zones: MutableList<Zone>) {
        val pad = 16f
        val head = if (h >= 164) 55f else 34f
        if (head > 40) {
            text(s.today, sx(pad), 28.5f, 20f, 800, skin.ink)
            text(s.weekday(data.today) + (if (s.rtl) "، " else ", ") + s.date(data.today, year = false), sx(pad), 47f, 11f, 550, skin.soft, start, w * 0.6f)
        } else text(s.today, sx(pad), 25f, 15f, 800, skin.ink)
        if (all > 0) {
            val r = if (head > 40) 13.5f else 8.5f
            val cx = sx(w - pad - r - 1)
            val cy = if (head > 40) 28f else 19.5f
            ring(cx, cy, r, r * 0.37f, done.toFloat() / all, skin.accent, skin.accent, skin.track)
            text("${s.num(done)}/${s.num(all)}", sx(w - pad - r * 2 - 9), cy + 5, 13.5f, 700, skin.ink, end)
        }

        val columns = if (w >= 440 && order.size > 3) 2 else 1
        val rowH = if (h < 200) 38f else 42f
        val fits = floor((h - head - 6) / rowH).toInt().coerceIn(1, MAX_ROWS)
        val shown = order.take((fits * columns).coerceAtMost(MAX_ZONES))
        val perColumn = ceil(shown.size / columns.toFloat()).toInt()
        val step = (h - head - 8) / fits.coerceAtMost(maxOf(perColumn, 1)).coerceAtLeast(min(fits, 3))
        val cw = w / columns
        shown.forEachIndexed { i, x ->
            val y = head + i % perColumn * step
            val cy = y + step / 2
            val x0 = i / perColumn * cw
            fun ax(v: Float) = sx(x0 + v)
            if (i % perColumn > 0) fill(RectF(min(ax(pad + 40), ax(cw - pad)), y - 0.4f, maxOf(ax(pad + 40), ax(cw - pad)), y + 0.4f), 0f, skin.track)
            val hue = Palette.hue(x.habit.color)
            tile(x.habit.icon, startRect(x0 + pad, cy - 15, 30f, 30f), hue)
            val room = cw - pad * 2 - 40 - 44
            val ink = if (!x.isQuit && x.doneToday) skin.faint else skin.ink
            text(x.habit.name, ax(pad + 40), cy - 1.5f, 13.5f, 650, ink, start, room - (if (x.isQuit) 26 else 0))
            val sub = when {
                x.isQuit -> if (x.choosing) s.pickNext else s.lead(x)
                x.habit.target > 1 -> s.countOf(x.todayCount, x.habit.target, x.habit.unit)
                x.choosing -> s.pickNext
                x.streak > 0 -> s.streak(x.streak)
                else -> s.noStreak
            }
            text(sub, ax(pad + 40), cy + 13.5f, 10.8f, 500, skin.soft, start, room - (if (x.isQuit) 26 else 0))
            fun span(a: Float, b: Float) = RectF(min(ax(a), ax(b)), y, maxOf(ax(a), ax(b)), y + step)
            if (x.isQuit) {
                val n = s.num(x.days)
                val nw = text(n, ax(cw - pad), digitBaseline(n, cy - 3, 19f, 800), 19f, 800, skin.ink, end)
                text(s.daysWord(x.days), ax(cw - pad - nw / 2), cy + 14.5f, 9f, 600, skin.soft, Side.CENTER)
                zones += Zone(span(0f, cw), Tap.Open(x.habit.id), x.habit.name)
            } else {
                tick(ax(cw - pad - 14), cy, 14f, x, mark(skin, hue))
                zones += Zone(span(cw - pad - 44, cw), Tap.Toggle(x.habit.id), "${s.markDone}: ${x.habit.name}")
            }
        }
    }

    // endregion
    // region The journey map

    private fun Pen.journey(x: HabitState, s: Strings) {
        val pad = edge.coerceAtLeast(9.5f)
        // Isolated left-to-right so that "12 / 40" keeps its order inside Pashto text.
        val count = "\u2066${s.num(x.days)} / ${s.num(x.target)}\u2069"
        when (form) {
            Form.TINY -> map(x, RectF(pad, pad, w - pad, h - pad))
            Form.ROW -> {
                val side = if (w >= 150) min(h * 0.72f, 62f) else 0f
                if (side > 0) {
                    val cx = sx(pad + side / 2)
                    count(x, s, cx, h / 2, min(side, h - pad * 1.6f))
                }
                val from = if (side > 0) pad + side + 9 else pad
                map(x, startRect(from, pad, w - from - pad, h - pad * 2))
            }
            Form.COLUMN -> {
                val d = min(w - pad * 1.6f, h * 0.32f)
                count(x, s, w / 2, pad + d / 2, d)
                map(x, RectF(pad, pad + d + 8, w - pad, h - pad))
            }
            Form.SQUARE -> {
                val t = 26f
                tile(x.habit.icon, startRect(pad, pad, t, t))
                val cw = text(count, sx(w - pad), pad + 18.5f, 14.5f, 800, skin.ink, end)
                if (w - pad * 2 - t - 8 - cw > 44) text(x.habit.name, sx(pad + t + 8), pad + 17.5f, 12.5f, 700, skin.ink, start, w - pad * 2 - t - 14 - cw)
                val foot = if (h >= 210) 20f else 0f
                map(x, RectF(pad, pad + t + 9, w - pad, h - pad - foot))
                if (foot > 0) text(s.ahead(x), sx(pad), h - pad, 11.5f, 550, skin.soft, start, w - pad * 2)
            }
            Form.WIDE -> if (h < 158) {
                // Too low for a header above the map, so it stands beside it.
                val side = min(w * 0.36f, 132f)
                tile(x.habit.icon, startRect(pad, pad, 30f, 30f))
                text(x.habit.name, sx(pad), pad + 48, 13.5f, 700, skin.ink, start, side)
                text(count, sx(pad), pad + 68, 15f, 800, skin.ink, start, side)
                if (h >= 128) text(s.ahead(x), sx(pad), pad + 86, 11f, 550, skin.soft, start, side)
                map(x, startRect(pad + side + 10, pad, w - pad * 2 - side - 10, h - pad * 2))
            } else {
                val p = 16f
                tile(x.habit.icon, startRect(p, 14f, 30f, 30f))
                val cw = text(count, sx(w - p), 34f, 16f, 800, skin.ink, end)
                text(x.habit.name, sx(p + 39), 28f, 14.5f, 700, skin.ink, start, w - p * 2 - 39 - cw - 10)
                text(s.ahead(x), sx(p + 39), 42.5f, 11f, 550, skin.soft, start, w * 0.5f)
                map(x, RectF(p, 55f, w - p, h - p))
            }
        }
    }

    /** Long roads are drawn in weeks or months, so that a square never becomes a dot. */
    private fun Pen.map(x: HabitState, area: RectF) {
        val cells = x.journey
        if (cells.isEmpty()) return
        var step = 1
        var shape = grid(cells.size, area.width(), area.height(), 34f)
        for (k in intArrayOf(7, 30)) {
            if (shape.second >= 7.5f || cells.size / k < 4) break
            step = k
            shape = grid(ceil(cells.size / k.toFloat()).toInt(), area.width(), area.height(), 34f)
        }
        val groups = cells.chunked(step)
        val (cols, size) = shape
        val rows = ceil(groups.size / cols.toFloat()).toInt()
        val gap = size * 0.16f
        val top = area.top + (area.height() - rows * size) / 2
        val usedW = cols * size
        val left = area.left + (area.width() - usedW) / 2
        val accent = mark(skin, skin.hue)
        groups.forEachIndexed { i, g ->
            val col = i % cols
            val row = i / cols
            val cx = if (rtl) left + usedW - (col + 1) * size else left + col * size
            val r = RectF(cx + gap / 2, top + row * size + gap / 2, cx + size - gap / 2, top + (row + 1) * size - gap / 2)
            val corner = r.width() * 0.30f
            val done = g.count { it.state == CellState.DONE }
            when {
                g.any { it.state == CellState.TODAY } -> {
                    fill(r, corner, skin.track)
                    val f = if (step == 1) (if (x.isQuit) x.todayFraction else 0f) else done / g.size.toFloat()
                    if (f > 0) {
                        val level = RectF(r.left, r.bottom - r.height() * f, r.right, r.bottom)
                        canvas.save(); canvas.clipRect(level); fill(r, corner, accent.alpha(0.55f)); canvas.restore()
                    }
                    outline(r, corner, (size * 0.09f).coerceIn(1f, 2.4f), accent)
                }
                done == g.size -> fill(r, corner, if (skin.vivid) solid(accent, r) else LinearGradient(0f, r.top, 0f, r.bottom, skin.hue.top, if (skin.onLight) skin.hue.bottom else skin.hue.light, Shader.TileMode.CLAMP))
                done > 0 -> fill(r, corner, accent.alpha(0.25f + 0.6f * done / g.size))
                g.all { it.state == CellState.MISSED } -> {
                    fill(r, corner, skin.track)
                    val m = r.width() * 0.13f
                    fill(RectF(r.centerX() - m, r.centerY() - m, r.centerX() + m, r.centerY() + m), m, skin.faint)
                }
                else -> fill(r, corner, skin.track)
            }
        }
    }

    private fun solid(color: Int, r: RectF): Shader = LinearGradient(0f, r.top, 0f, r.bottom, color, color, Shader.TileMode.CLAMP)

    /** The column count that gives the largest square cells for [n] cells in the area. */
    private fun grid(n: Int, width: Float, height: Float, most: Float): Pair<Int, Float> {
        var best = 1 to 0f
        for (cols in 1..n) {
            val rows = ceil(n / cols.toFloat())
            val size = min(width / cols, height / rows)
            if (size > best.second) best = cols to size
        }
        return best.first to min(best.second, most)
    }

    // endregion
    // region Daily rings

    private fun Pen.rings(data: WidgetData, s: Strings) {
        val pad = edge
        val wide = w > h * 1.3f
        val tall = h > w * 1.2f
        val d = when {
            wide -> min(h - pad * 2, w * 0.46f)
            tall -> min(w - pad * 2, h * 0.62f)
            else -> min(w, h) - pad * 1.7f
        }
        val due = data.states.filter { it.scheduledToday }.sortedBy { it.isQuit }.take(if (d < 64) 3 else 4)
        if (due.isEmpty()) return empty(s)
        val build = due.filter { !it.isQuit }
        val room = h - pad * 2 - d
        val line = if (w < 225) 19f else 25f
        val names = if (tall) floor((room - 6) / line).toInt().coerceIn(0, due.size) else 0
        val cx = if (wide) sx(pad + d / 2) else w / 2
        val cy = if (tall) pad + d / 2 + (room - names * line) / 2 * (if (names > 0) 0.4f else 1f) else h / 2
        val stroke = d * (if (due.size > 3) 0.092f else 0.112f)
        due.forEachIndexed { i, x ->
            val r = d / 2 - stroke / 2 - i * (stroke + d * 0.018f)
            val hue = Palette.hue(x.habit.color)
            val (a, b) = if (skin.vivid) Color.WHITE to Color.WHITE else hue.top to (if (skin.onLight) hue.bottom else hue.dark)
            ring(cx, cy, r, stroke, x.todayFraction, a, b, if (skin.vivid) skin.track else mark(skin, hue).alpha(if (skin.onLight) 0.14f else 0.22f))
        }
        val hole = d - 2 * due.size * (stroke + d * 0.018f)
        val part = (build.ifEmpty { due }).map { it.todayFraction }.average().toFloat()
        if (hole > 24) {
            val label = s.percent(part)
            val size = fit(label, hole * 0.78f, hole * 0.40f, 800)
            text(label, cx, digitBaseline(label, cy, size, 800), size, 800, skin.ink, Side.CENTER)
        }
        fun legend(x0: Float, top: Float, step: Float, n: Int, size: Float) = due.take(n).forEachIndexed { i, x ->
            val y = top + step * i + step / 2
            val dot = size * 0.68f
            fill(startRect(x0, y - dot / 2, dot, dot), dot / 2, mark(skin, Palette.hue(x.habit.color)))
            text(x.habit.name, sx(x0 + dot + 6), y + size * 0.35f, size, 600, skin.ink, start, w - x0 - dot - 6 - pad * 0.7f)
        }
        if (wide) {
            val x0 = pad + d + pad
            if (w - x0 > 52) {
                val n = floor((h - pad) / 16f).toInt().coerceIn(1, due.size)
                val step = min((h - pad) / n, 40f)
                legend(x0, h / 2 - step * n / 2, step, n, (step * 0.42f).coerceIn(10.5f, 15f))
            }
        } else if (names > 0) {
            legend(if (w < 225) pad else pad * 2, cy + d / 2 + 8, line, names, if (w < CELL) 10f else if (w < 225) 12f else 14.5f)
        }
    }

    // endregion
    // region The week

    private fun Pen.week(x: HabitState, s: Strings, zones: MutableList<Zone>) = when (form) {
        Form.TINY -> weekTiny(x, s, zones)
        Form.COLUMN -> weekColumn(x, s, zones)
        Form.ROW -> weekRow(x, s, zones)
        else -> weekCard(x, s, zones)
    }

    /** The mark of one day, whatever its size. */
    private fun Pen.day(x: HabitState, day: Long, cx: Float, cy: Float, d: Float) {
        val r = RectF(cx - d / 2, cy - d / 2, cx + d / 2, cy + d / 2)
        when (x.mark(day)) {
            DayMark.DONE -> {
                fill(r, d / 2, skin.accent)
                check(cx, cy, d * 0.42f, if (skin.vivid) skin.onAccent else Color.WHITE)
            }
            DayMark.PARTIAL -> {
                val stroke = (d * 0.13f).coerceAtLeast(2f)
                ring(cx, cy, d / 2 - stroke / 2, stroke, (x.entries[day] ?: 0) / x.habit.target.toFloat(), skin.accent, skin.accent, skin.track)
            }
            DayMark.MISSED -> {
                fill(r, d / 2, skin.track)
                val m = d * 0.075f
                fill(RectF(cx - m, cy - m, cx + m, cy + m), m, skin.faint)
            }
            else -> if (day == x.today) outline(r, d / 2, 2f, skin.accent) else fill(r, d / 2, skin.track)
        }
    }

    private fun Pen.letter(x: HabitState, s: Strings, day: Long, cx: Float, baseline: Float, size: Float) {
        val today = day == x.today
        text(s.weekdayShort(weekIndex(day)), cx, baseline, size, if (today) 800 else 550, if (today) skin.ink else skin.soft, Side.CENTER)
    }

    /** The button that marks today, or the count of a habit that is being quit. */
    private fun Pen.action(x: HabitState, s: Strings, cx: Float, cy: Float, r: Float, zone: RectF, zones: MutableList<Zone>) {
        if (x.isQuit) return count(x, s, cx, cy, r * 2.15f)
        tick(cx, cy, r, x, skin.accent)
        if (!x.doneToday) check(cx, cy, r * 0.84f, skin.soft, r * 0.137f)
        zones += Zone(zone, Tap.Toggle(x.habit.id), "${s.markDone}: ${x.habit.name}")
    }

    private fun Pen.weekTiny(x: HabitState, s: Strings, zones: MutableList<Zone>) {
        val words = h - w > 12 && h > 70 && !x.isQuit
        val r = min(w, h - (if (words) 18 else 0)) / 2 - edge * 0.9f
        val cy = if (words) h / 2 - 8 else h / 2
        action(x, s, w / 2, cy, r, RectF(0f, 0f, w, h), zones)
        if (words) middle(if (x.streak > 0) s.days(x.streak) else s.today, cy + r + 15, 10.5f, 650, skin.soft)
    }

    private fun Pen.weekRow(x: HabitState, s: Strings, zones: MutableList<Zone>) {
        val pad = edge.coerceIn(9f, 14f)
        val wide = w >= 225
        val letters = h >= 54
        val action = min(h - pad * 1.6f, 42f)
        var from = pad
        if (wide) {
            val t = min(h - pad * 2, 34f)
            tile(x.habit.icon, startRect(pad, h / 2 - t / 2, t, t))
            from += t + 10
        }
        val to = w - pad - action - 8
        val n = floor((to - from) / 19f).toInt().coerceIn(1, 7)
        val slot = (to - from) / n
        val d = min(slot - 4, h - (if (letters) 36f else pad * 1.6f)).coerceIn(11f, 30f)
        // All seven days from Saturday, or only the latest when there is no room for them.
        val first = if (n == 7) x.today - weekIndex(x.today) else x.today - n + 1
        for (i in 0 until n) {
            val cx = sx(from + slot * i + slot / 2)
            if (letters) letter(x, s, first + i, cx, h / 2 - d / 2 - 1.5f, 10f)
            day(x, first + i, cx, h / 2 + (if (letters) 7f else 0f), d)
        }
        val ax = sx(w - pad - action / 2)
        action(x, s, ax, h / 2, action * 0.45f, RectF(ax - action / 2 - 8, 0f, ax + action / 2 + 8, h), zones)
    }

    private fun Pen.weekColumn(x: HabitState, s: Strings, zones: MutableList<Zone>) {
        val pad = edge
        val r = min(w / 2 - pad * 1.2f, 24f)
        action(x, s, w / 2, pad + r + 2, r, RectF(0f, 0f, w, pad + r * 2 + 6), zones)
        val top = pad + r * 2 + 12
        val room = h - pad - top
        val n = floor(room / 19f).toInt().coerceIn(1, 7)
        val slot = min(room / n, 34f)
        val first = if (n == 7) x.today - weekIndex(x.today) else x.today - n + 1
        val d = (slot - 4).coerceAtMost(26f)
        val y0 = top + (room - slot * n) / 2
        for (i in 0 until n) {
            val cy = y0 + slot * i + slot / 2
            letter(x, s, first + i, sx(w / 2 - d * 0.62f - 4), cy + 3.8f, 10.5f)
            day(x, first + i, sx(w / 2 + d * 0.42f), cy, d)
        }
    }

    /** A card with a header; the more height it has, the more weeks it remembers. */
    private fun Pen.weekCard(x: HabitState, s: Strings, zones: MutableList<Zone>) {
        val pad = edge.coerceAtMost(15f)
        val r = (h * 0.12f).coerceIn(15f, 21f)
        val t = r * 1.75f
        val hy = pad + r
        tile(x.habit.icon, startRect(pad, hy - t / 2, t, t))
        val room = w - pad * 2 - t - 9 - r * 2 - 8
        val two = h >= 132
        text(x.habit.name, sx(pad + t + 9), if (two) hy - 1.5f else hy + 5, if (w < 170) 12.5f else 14.5f, 700, skin.ink, start, room)
        if (two) text(if (x.isQuit) s.lead(x) else pace(x, s), sx(pad + t + 9), hy + 14, 10.8f, 550, skin.soft, start, room)
        val ax = sx(w - pad - r)
        action(x, s, ax, hy, r, RectF(ax - r - 8, 0f, ax + r + 8, hy + r + 5), zones)

        val slot = (w - pad * 2) / 7
        val top = hy + r + 8
        val letters = 15f
        val area = h - pad - top - letters
        val rowMin = min(slot, 30f).coerceAtLeast(17f)
        val rows = floor(area / rowMin).toInt().coerceIn(1, 6)
        val rowH = min(area / rows, 40f)
        val d = min(slot - 4, rowH - 3).coerceIn(10f, 30f)
        val first = x.today - weekIndex(x.today)
        val y0 = top + (area - rowH * rows) / 2
        for (i in 0..6) letter(x, s, first + i, sx(pad + slot * i + slot / 2), y0 + 9, 10f)
        for (row in 0 until rows) for (i in 0..6) {
            val day = first - (rows - 1 - row) * 7 + i
            day(x, day, sx(pad + slot * i + slot / 2), y0 + letters + rowH * row + rowH / 2, d)
        }
    }

    // endregion

    private fun habit(x: HabitState) = app.hod.core.habitIcon(x.habit.icon)

    /** A milestone as a square picture to share. */
    fun poster(context: Context, x: HabitState, days: Int, s: Strings, size: Int = 1080): Bitmap {
        val skin = Skin(WidgetStyle.VIVID, Palette.hue(x.habit.color), false)
        val dp = 360f
        return Pen.draw(context, dp, dp, size / dp, skin, s.rtl, 0f) {
            background()
            ring(180f, 150f, 92f, 13f, (days.toFloat() / maxOf(x.goal, days)).coerceAtMost(1f), Color.WHITE, Color.WHITE, skin.track)
            icon(habit(x), RectF(166f, 78f, 194f, 106f), Color.WHITE)
            val n = s.num(days)
            val z = fit(n, 130f, 82f, 800)
            text(n, 180f, digitBaseline(n, 152f, z, 800), z, 800, Color.WHITE, Side.CENTER)
            text(s.daysWord(days), 180f, 214f, 20f, 650, skin.soft, Side.CENTER)
            text(x.habit.name, 180f, 282f, 23f, 750, Color.WHITE, Side.CENTER, 310f)
            text(if (days in Milestones.all) s.milestone(days) else s.celebrate, 180f, 310f, 15f, 550, skin.soft, Side.CENTER, 310f)
            text(s.app, 180f, 342f, 13f, 700, skin.faint, Side.CENTER)
        }
    }

    private const val MAX_ROWS = 8
    /** The layout carries this many tap zones. */
    private const val MAX_ZONES = 8
}
