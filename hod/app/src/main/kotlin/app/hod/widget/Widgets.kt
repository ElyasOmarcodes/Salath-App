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
import app.hod.domain.Milestones
import app.hod.domain.Palette
import app.hod.domain.Quote
import app.hod.domain.Quotes
import app.hod.domain.weekIndex
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min

/** What a tap on part of a widget does. */
sealed interface Tap {
    data object App : Tap
    data class Open(val habitId: Long) : Tap
    data class Toggle(val habitId: Long) : Tap
    data class Sos(val habitId: Long) : Tap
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
    /** [stillClock] draws the seconds into the bitmap, for previews that have no Chronometer. */
    fun paint(
        context: Context, kind: WidgetKind, config: WidgetConfig, data: WidgetData,
        widthDp: Float, heightDp: Float, density: Float, radius: Float, systemDark: Boolean, stillClock: Boolean = false,
    ): Painted {
        val state = data.habit(config.habitId)
        val hue = when (kind) {
            WidgetKind.COURAGE -> Palette.hue(((data.quoteSlot + config.quoteShift) % Palette.hues.size).toInt())
            WidgetKind.TODAY, WidgetKind.RINGS -> Palette.hue(0)
            else -> Palette.hue(state?.habit?.color ?: 0)
        }
        val skin = Skin(config.style ?: kind.defaultStyle, hue, systemDark)
        val zones = mutableListOf<Zone>()
        var clock: Clock? = null
        var description = kind.title(data.strings)
        val bitmap = Pen.draw(context, widthDp, heightDp, density, skin, data.strings.rtl, radius) {
            background()
            val s = data.strings
            if (state == null && kind != WidgetKind.COURAGE) {
                empty(s)
            } else when (kind) {
                WidgetKind.COUNTER -> counter(state!!, s)
                WidgetKind.LIVE -> clock = live(state!!, s, zones)
                WidgetKind.COURAGE -> description = courage(data, config, s, zones)
                WidgetKind.TODAY -> today(data, s, zones)
                WidgetKind.JOURNEY -> journey(state!!, s)
                WidgetKind.RINGS -> rings(data, s)
                WidgetKind.WEEK -> week(state!!, s, zones)
                WidgetKind.PILL -> clock = pill(state!!, s)
            }
            if (kind.needsHabit && state != null) description = "${state.habit.name}: ${s.days(state.days)}"
            if (stillClock) clock?.let { c ->
                val x = when (c.side) { Side.LEFT -> c.rect.left; Side.RIGHT -> c.rect.right; Side.CENTER -> c.rect.centerX() }
                val text = s.hms(c.elapsedToday / 1000)
                text(text, x, digitBaseline("0", c.rect.centerY(), c.size, 500), c.size, 500, c.color, c.side)
            }
        }
        val root = when {
            kind.needsHabit && state != null -> Tap.Open(state.habit.id)
            else -> Tap.App
        }
        return Painted(bitmap, clock, zones, root, description)
    }

    private fun Pen.empty(s: Strings) {
        val size = min(h * 0.34f, 44f)
        val cy = h / 2 - 10
        fill(RectF(w / 2 - size / 2, cy - size / 2, w / 2 + size / 2, cy + size / 2), size / 2, skin.track)
        icon(R.drawable.ib_plus, RectF(w / 2 - size / 4, cy - size / 4, w / 2 + size / 4, cy + size / 4), skin.ink)
        if (h > 70) text(s.noHabitWidget, w / 2, cy + size / 2 + 20, 12.5f, 600, skin.soft, Side.CENTER, w - 24)
    }

    // ------------------------------------------------------------------ 2 × 2

    private fun Pen.counter(x: HabitState, s: Strings) {
        val showName = h >= 120
        val foot = if (showName) 24f else 0f
        val d = min(w - 28, h - 26 - foot)
        val stroke = d * 0.085f
        val cx = w / 2
        val cy = 13 + d / 2 + (h - 26 - foot - d) / 2
        val r = d / 2 - stroke / 2
        val from = if (skin.vivid) Color.WHITE else skin.hue.top
        val to = if (skin.vivid) Color.WHITE else skin.hue.bottom.let { if (skin.onLight) it else skin.hue.dark }
        ring(cx, cy, r, stroke, x.fraction, from, to, skin.track)

        val inner = (r - stroke / 2) * 2
        val iconSize = inner * 0.17f
        icon(habit(x), RectF(cx - iconSize / 2, cy - inner * 0.40f, cx + iconSize / 2, cy - inner * 0.40f + iconSize), skin.accent)
        val n = s.num(x.days)
        val size = fit(n, inner * 0.74f, inner * 0.46f, 800)
        text(n, cx, digitBaseline(n, cy + inner * 0.015f, size, 800), size, 800, skin.ink, Side.CENTER)
        text(s.daysWord(x.days), cx, cy + inner * 0.35f, inner * 0.135f, 600, skin.soft, Side.CENTER)
        if (showName) text(x.habit.name, cx, h - 15, 12.5f, 650, skin.ink, Side.CENTER, w - 28)
    }

    // ------------------------------------------------------------------ 4 × 2

    private fun Pen.live(x: HabitState, s: Strings, zones: MutableList<Zone>): Clock? {
        val pad = 17f
        val tileSize = 30f
        val top = 15f
        tile(x.habit.icon, startRect(pad, top, tileSize, tileSize))

        val sosW = if (x.isQuit && w >= 220) 34f else 0f
        text(x.habit.name, sx(pad + tileSize + 9), top + 20.5f, 15f, 700, skin.ink, start, w - pad * 2 - tileSize - 14 - sosW - 6)
        if (sosW > 0) {
            val r = endRect(pad - 3, top - 2, sosW, sosW)
            fill(r, sosW / 2, if (skin.vivid) Color.WHITE.alpha(0.22f) else skin.track)
            icon(R.drawable.ic_lifebuoy, RectF(r).apply { inset(8.5f, 8.5f) }, skin.ink)
            zones += Zone(RectF(r).apply { inset(-5f, -5f) }, Tap.Sos(x.habit.id), s.sos)
        }

        val barH = 8f
        val footY = h - 15f
        val showFoot = h >= 132
        val barY = if (showFoot) footY - 24 else h - 24f
        val midTop = top + tileSize + 2
        val cy = (midTop + barY) / 2

        val n = s.num(x.days)
        val numberMax = (barY - midTop) * 0.92f
        val number = fit(n, w * 0.34f, min(numberMax, 74f), 800)
        val nw = text(n, sx(pad), digitBaseline(n, cy, number, 800), number, 800, skin.ink)
        text(s.daysWord(x.days), sx(pad + nw + 7), cy + number * 0.33f, (number * 0.27f).coerceIn(11f, 17f), 650, skin.soft)

        // Seconds for a habit being quit; the running streak for one being built.
        var clock: Clock? = null
        if (x.isQuit) {
            val size = min(w * 0.092f, number * 0.56f).coerceAtLeast(16f)
            val box = endRect(pad, cy + number * 0.33f - size * 1.2f, w * 0.46f, size * 1.5f)
            clock = Clock(box, size, skin.ink, end, x.elapsedMs % DAY_MS)
        } else {
            val line = if (x.streak > 0) s.streak(x.streak) else s.noStreak
            text(line, sx(w - pad), cy + number * 0.33f, 13.5f, 600, skin.soft, end, w * 0.42f)
        }

        bar(RectF(pad, barY, w - pad, barY + barH), x.fraction, skin.accent, skin.track)
        if (showFoot) {
            text(s.nextStop(x.nextMilestone), sx(pad), footY, 11.5f, 550, skin.soft, start, w * 0.55f)
            text(if (x.goalReached) s.goalReached else s.daysLeft(x.remaining), sx(w - pad), footY, 11.5f, 550, skin.soft, end, w * 0.36f)
        }
        return clock
    }

    private fun Pen.courage(data: WidgetData, config: WidgetConfig, s: Strings, zones: MutableList<Zone>): String {
        val q: Quote = Quotes.at(data.quoteSlot + config.quoteShift)
        val pad = 18f
        icon(R.drawable.ic_quotes, startRect(pad - 2, 11f, 26f, 26f), skin.ink.alpha(if (skin.onLight) 0.20f else 0.42f))
        val foot = 40f
        paragraph(s.quote(q), RectF(pad, 34f, w - pad, h - foot), 23f, 12f, 700, skin.ink, maxLines = 6)
        val source = s.source(q) ?: (s.app + (if (data.name.isBlank()) "" else " • " + data.name))
        text(source, sx(pad), h - 17, 11.5f, 550, skin.soft, start, w - pad * 2 - 48)
        val b = endRect(pad - 5, h - 41, 30f, 30f)
        fill(b, 15f, if (skin.vivid) Color.WHITE.alpha(0.22f) else skin.track)
        icon(R.drawable.ib_arrows_clockwise, RectF(b).apply { inset(7.5f, 7.5f) }, skin.ink)
        zones += Zone(RectF(b).apply { inset(-7f, -7f) }, Tap.NextQuote, s.next)
        return s.quote(q)
    }

    // --------------------------------------------------------------- 4 × 3, 4

    private fun Pen.today(data: WidgetData, s: Strings, zones: MutableList<Zone>) {
        val pad = 16f
        val head = 55f
        val due = data.states.filter { it.scheduledToday }
        val build = due.filter { !it.isQuit }
        val done = build.count { it.doneToday }

        text(s.today, sx(pad), 28.5f, 20f, 800, skin.ink)
        text(s.weekday(data.today) + (if (s.rtl) "، " else ", ") + s.date(data.today, year = false), sx(pad), 47f, 11f, 550, skin.soft, start, w * 0.6f)
        if (build.isNotEmpty()) {
            val r = 13.5f
            val cx = sx(w - pad - r - 1)
            ring(cx, 28f, r, 5f, done.toFloat() / build.size, skin.accent, skin.accent, skin.track)
            text("${s.num(done)}/${s.num(build.size)}", sx(w - pad - r * 2 - 11), 33f, 13.5f, 700, skin.ink, end)
        }

        val rowH = 42f
        val fits = floor((h - head - 8) / rowH).toInt().coerceIn(1, MAX_ROWS)
        // Unfinished work first; what is already behind you can wait below.
        val order = due.sortedBy { if (it.isQuit) 1 else if (it.doneToday) 2 else 0 }.take(fits)
        val step = (h - head - 8) / fits.coerceAtMost(maxOf(order.size, 1)).coerceAtLeast(min(fits, 3))
        order.forEachIndexed { i, x ->
            val y = head + i * step
            val cy = y + step / 2
            if (i > 0) fill(RectF(if (rtl) pad else pad + 40, y - 0.4f, if (rtl) w - pad - 40 else w - pad, y + 0.4f), 0f, skin.track)
            val hue = Palette.hue(x.habit.color)
            tile(x.habit.icon, startRect(pad, cy - 15, 30f, 30f), hue)
            val room = w - pad * 2 - 40 - 44
            val ink = if (!x.isQuit && x.doneToday) skin.faint else skin.ink
            text(x.habit.name, sx(pad + 40), cy - 1.5f, 13.5f, 650, ink, start, room - (if (x.isQuit) 26 else 0))
            val sub = when {
                x.isQuit -> s.nextStop(x.nextMilestone)
                x.habit.target > 1 -> s.countOf(x.todayCount, x.habit.target, x.habit.unit)
                x.streak > 0 -> s.streak(x.streak)
                else -> s.noStreak
            }
            text(sub, sx(pad + 40), cy + 13.5f, 10.8f, 500, skin.soft, start, room - (if (x.isQuit) 26 else 0))
            if (x.isQuit) {
                val n = s.num(x.days)
                val nw = text(n, sx(w - pad), digitBaseline(n, cy - 3, 19f, 800), 19f, 800, skin.ink, end)
                text(s.daysWord(x.days), sx(w - pad - nw / 2), cy + 14.5f, 9f, 600, skin.soft, Side.CENTER)
                zones += Zone(RectF(0f, y, w, y + step), Tap.Open(x.habit.id), x.habit.name)
            } else {
                tick(sx(w - pad - 14), cy, 14f, x, hue.let { if (skin.onLight) it.light else it.dark })
                zones += Zone(if (rtl) RectF(0f, y, pad + 44, y + step) else RectF(w - pad - 44, y, w, y + step), Tap.Toggle(x.habit.id), "${s.markDone}: ${x.habit.name}")
            }
        }
    }

    /** A round check: an outline that fills with progress, then turns solid. */
    private fun Pen.tick(cx: Float, cy: Float, r: Float, x: HabitState, color: Int) {
        val c = if (skin.vivid) Color.WHITE else color
        if (x.doneToday) {
            fill(RectF(cx - r, cy - r, cx + r, cy + r), r, c)
            check(cx, cy, r * 0.95f, if (skin.vivid) skin.onAccent else Color.WHITE)
        } else {
            ring(cx, cy, r - 1.25f, 2.5f, x.todayFraction, c, c, skin.ink.alpha(0.22f))
            if (x.habit.target > 1 && x.todayCount > 0) return
        }
    }

    private fun Pen.journey(x: HabitState, s: Strings) {
        val pad = 16f
        tile(x.habit.icon, startRect(pad, 14f, 30f, 30f))
        val count = "${s.num(x.days)} / ${s.num(x.goal)}"
        // Isolated left-to-right so that "12 / 40" keeps its order inside Pashto text.
        val cw = text("\u2066$count\u2069", sx(w - pad), 34f, 16f, 800, skin.ink, end)
        text(x.habit.name, sx(pad + 39), 28f, 14.5f, 700, skin.ink, start, w - pad * 2 - 39 - cw - 10)
        text(s.daysLeft(x.remaining), sx(pad + 39), 42.5f, 11f, 550, skin.soft, start, w * 0.5f)

        // Long roads are drawn in weeks or months so a square never becomes a dot.
        val cells = x.journey
        val area = RectF(pad, 55f, w - pad, h - pad)
        val step = when { cells.size <= 130 -> 1; cells.size <= 900 -> 7; else -> 30 }
        val groups = cells.chunked(step)
        val (cols, size) = grid(groups.size, area.width(), area.height())
        val rows = ceil(groups.size / cols.toFloat()).toInt()
        val gap = size * 0.16f
        val usedH = rows * size
        val top = area.top + (area.height() - usedH) / 2
        val usedW = cols * size
        val left = area.left + (area.width() - usedW) / 2
        val accent = if (skin.vivid) Color.WHITE else if (skin.onLight) skin.hue.light else skin.hue.dark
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
                done == g.size -> fill(r, corner, if (skin.vivid) solid(accent, r) else LinearGradient(0f, r.top, 0f, r.bottom, x.let { skin.hue.top }, skin.hue.bottom.let { if (skin.onLight) it else skin.hue.light }, Shader.TileMode.CLAMP))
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
    private fun grid(n: Int, width: Float, height: Float): Pair<Int, Float> {
        var best = 1 to 0f
        for (cols in 1..n) {
            val rows = ceil(n / cols.toFloat())
            val size = min(width / cols, height / rows)
            if (size > best.second) best = cols to size
        }
        return best.first to min(best.second, 34f)
    }

    // ------------------------------------------------------------------ 2 × 2

    private fun Pen.rings(data: WidgetData, s: Strings) {
        val due = data.states.filter { it.scheduledToday }.sortedBy { it.isQuit }.take(4)
        val build = due.filter { !it.isQuit }
        val wide = w > h * 1.5f
        val d = min(h - 28, if (wide) w * 0.42f else w - 28)
        val cy = h / 2
        val cx = if (wide) sx(16 + d / 2) else w / 2
        val stroke = d * (if (due.size > 3) 0.092f else 0.112f)
        due.forEachIndexed { i, x ->
            val r = d / 2 - stroke / 2 - i * (stroke + d * 0.018f)
            val hue = Palette.hue(x.habit.color)
            val (a, b) = if (skin.vivid) Color.WHITE to Color.WHITE else hue.top to (if (skin.onLight) hue.bottom else hue.dark)
            ring(cx, cy, r, stroke, x.todayFraction, a, b, if (skin.vivid) skin.track else (if (skin.onLight) hue.light else hue.dark).alpha(if (skin.onLight) 0.14f else 0.22f))
        }
        val hole = d - 2 * due.size * (stroke + d * 0.018f)
        val part = if (build.isEmpty()) due.map { it.todayFraction }.average().toFloat() else build.map { it.todayFraction }.average().toFloat()
        if (hole > 26) {
            val label = s.percent(part)
            val size = fit(label, hole * 0.78f, hole * 0.40f, 800)
            text(label, cx, digitBaseline(label, cy, size, 800), size, 800, skin.ink, Side.CENTER)
        }
        if (wide) {
            val x0 = 16 + d + 18
            val step = min((h - 24) / due.size, 34f)
            val top = h / 2 - step * due.size / 2
            due.forEachIndexed { i, x ->
                val y = top + step * i + step / 2
                val hue = Palette.hue(x.habit.color)
                fill(startRect(x0, y - 4.5f, 9f, 9f), 4.5f, if (skin.vivid) Color.WHITE else if (skin.onLight) hue.light else hue.dark)
                text(x.habit.name, sx(x0 + 16), y + 4.5f, 13f, 600, skin.ink, start, w - x0 - 16 - 14)
            }
        }
    }

    // ------------------------------------------------------------------ 4 × 1

    private fun Pen.week(x: HabitState, s: Strings, zones: MutableList<Zone>) {
        val pad = 14f
        val tall = h >= 100
        val cy = if (tall) h / 2 + 14 else h / 2
        var from = pad
        if (tall) {
            tile(x.habit.icon, startRect(pad, 12f, 28f, 28f))
            text(x.habit.name, sx(pad + 37), 31f, 14.5f, 700, skin.ink, start, w - pad * 2 - 37)
        } else {
            tile(x.habit.icon, startRect(pad, cy - 17, 34f, 34f))
            from += 34 + 12
        }
        val action = 42f
        val to = w - pad - action - 8
        val slot = (to - from) / 7
        val d = min(slot - 5, h - 38f).coerceIn(12f, 27f)
        val first = x.today - weekIndex(x.today)
        for (i in 0..6) {
            val day = first + i
            val px = sx(from + slot * i + slot / 2)
            val isToday = day == x.today
            text(s.weekdayShort(i), px, cy - d / 2 - 1.5f, 10f, if (isToday) 800 else 550, if (isToday) skin.ink else skin.soft, Side.CENTER)
            val r = RectF(px - d / 2, cy - d / 2 + 7, px + d / 2, cy + d / 2 + 7)
            when (x.mark(day)) {
                DayMark.DONE -> {
                    fill(r, d / 2, skin.accent)
                    check(r.centerX(), r.centerY(), d * 0.42f, if (skin.vivid) skin.onAccent else Color.WHITE)
                }
                DayMark.PARTIAL -> {
                    val f = (x.entries[day] ?: 0) / x.habit.target.toFloat()
                    ring(r.centerX(), r.centerY(), d / 2 - 1.5f, 3f, f, skin.accent, skin.accent, skin.track)
                }
                DayMark.MISSED -> {
                    fill(r, d / 2, skin.track)
                    fill(RectF(r.centerX() - 2, r.centerY() - 2, r.centerX() + 2, r.centerY() + 2), 2f, skin.faint)
                }
                else -> if (isToday) outline(r, d / 2, 2f, skin.accent) else fill(r, d / 2, skin.track)
            }
        }
        val ax = sx(w - pad - action / 2)
        if (x.isQuit) {
            val n = s.num(x.days)
            val size = fit(n, action, 25f, 800)
            text(n, ax, digitBaseline(n, cy - 5, size, 800), size, 800, skin.ink, Side.CENTER)
            text(s.daysWord(x.days), ax, cy + 18, 10f, 600, skin.soft, Side.CENTER)
        } else {
            tick(ax, cy, 19f, x, skin.accent)
            if (!x.doneToday) check(ax, cy, 16f, skin.soft, 2.6f)
            val z = RectF(ax - action / 2 - 8, 0f, ax + action / 2 + 8, h)
            zones += Zone(z, Tap.Toggle(x.habit.id), "${s.markDone}: ${x.habit.name}")
        }
    }

    // ------------------------------------------------------------------ 2 × 1

    private fun Pen.pill(x: HabitState, s: Strings): Clock? {
        val pad = 13f
        val t = min(h - 24, 40f)
        val cy = h / 2
        tile(x.habit.icon, startRect(pad, cy - t / 2, t, t))
        val from = pad + t + 10
        val n = s.num(x.days)
        val nw = text(n, sx(from), digitBaseline(n, cy - 9, 25f, 800), 25f, 800, skin.ink)
        text(s.daysWord(x.days), sx(from + nw + 4), cy - 1f, 11.5f, 650, skin.soft, start, w - from - nw - 8)
        if (!x.isQuit) {
            text(if (x.streak > 0) s.streak(x.streak) else s.noStreak, sx(from), cy + 20, 10.5f, 550, skin.soft, start, w - from - 8)
            return null
        }
        val box = startRect(from, cy + 5, w - from - 6, 22f)
        return Clock(box, 14.5f, skin.soft, start, x.elapsedMs % DAY_MS)
    }

    private fun habit(x: HabitState) = app.hod.core.habitIcon(x.habit.icon)

    /** A milestone as a square picture to share. */
    fun poster(context: Context, x: HabitState, days: Int, s: Strings, size: Int = 1080): Bitmap {
        val skin = Skin(WidgetStyle.VIVID, Palette.hue(x.habit.color), false)
        val dp = 360f
        return Pen.draw(context, dp, dp, size / dp, skin, s.rtl, 0f) {
            background()
            ring(180f, 150f, 92f, 13f, (days.toFloat() / x.goal).coerceAtMost(1f), Color.WHITE, Color.WHITE, skin.track)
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

    private const val MAX_ROWS = 7
}
