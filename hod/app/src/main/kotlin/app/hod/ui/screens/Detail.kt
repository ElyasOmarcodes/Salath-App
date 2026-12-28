package app.hod.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.hod.R
import app.hod.core.habitIcon
import app.hod.domain.CellState
import app.hod.domain.DAY_MS
import app.hod.domain.DayMark
import app.hod.domain.HabitState
import app.hod.domain.JourneyCell
import app.hod.domain.Milestones
import app.hod.domain.NextStage
import app.hod.domain.Palette
import app.hod.domain.epochDay
import app.hod.domain.smokingRecovery
import app.hod.domain.weekIndex
import app.hod.ui.AppModel
import app.hod.ui.components.Bar
import app.hod.ui.components.BigButton
import app.hod.ui.components.Card
import app.hod.ui.components.Cell
import app.hod.ui.components.CheckRing
import app.hod.ui.components.Gap
import app.hod.ui.components.GlassButton
import app.hod.ui.components.Glyph
import app.hod.ui.components.Group
import app.hod.ui.components.Gutter
import app.hod.ui.components.LiveClock
import app.hod.ui.components.Page
import app.hod.ui.components.Ring
import app.hod.ui.components.Rolling
import app.hod.ui.components.SoftButton
import app.hod.ui.components.block
import app.hod.ui.components.rememberSeconds
import app.hod.ui.components.section
import app.hod.ui.glass.glass
import app.hod.ui.glass.tap
import app.hod.ui.glass.vivid
import app.hod.ui.theme.Hod
import app.hod.ui.theme.LocalSettings
import app.hod.ui.theme.Txt
import app.hod.ui.theme.Type
import app.hod.ui.theme.mark
import app.hod.ui.theme.rememberHaptics
import kotlin.math.ceil

@Composable
fun DetailScreen(model: AppModel, x: HabitState, open: (String) -> Unit, onBack: () -> Unit) {
    val s = Hod.s
    val c = Hod.colors
    val hue = Palette.hue(x.habit.color)
    val mark = hue.mark(c.dark)
    val haptics = rememberHaptics()
    var menu by remember { mutableStateOf(false) }
    var slipping by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var raising by remember { mutableStateOf(false) }

    Page(
        title = x.habit.name, onBack = onBack, bottom = 32.dp,
        subtitle = if (x.habit.archived) s.archived else null,
        glow = Triple(Color(hue.top), Color(hue.bottom), Color(hue.top)),
        actions = {
            GlassButton(R.drawable.ib_pencil_simple, s.edit) { open("edit/${x.habit.id}") }
            GlassButton(R.drawable.ib_dots_three, s.more) { menu = !menu }
        },
        floating = {
            Menu(
                menu, { menu = false },
                listOfNotNull(
                    MenuItem(s.changeGoal, R.drawable.ic_target) { raising = true },
                    if (x.habit.endless) null else MenuItem(s.endless, R.drawable.ib_infinity) { haptics.success(); model.goEndless(x.habit.id) },
                    MenuItem(if (x.habit.archived) s.unarchive else s.archive, R.drawable.ib_archive) { model.archive(x.habit.id, !x.habit.archived) },
                    MenuItem(s.delete, R.drawable.ib_trash, c.red) { deleting = true },
                ),
            )
        },
    ) {
        block("hero") { Hero(x, onTap = { if (x.todayCount + 1 >= x.habit.target && !x.doneToday) haptics.success(); model.tap(x.habit.id, x.today) }, onSos = { open("sos/${x.habit.id}") }) }
        if (x.choosing) block("raise", top = 14.dp) { NextCard(x, { open("next/${x.habit.id}") }) { goal -> haptics.success(); model.setGoal(x.habit.id, goal) } }
        block("rank", top = 14.dp) { RankStrip(x) { open("stages/${x.habit.id}") } }
        block("stats", top = 14.dp) { Stats(x) }
        if (x.habit.why.isNotBlank()) {
            block("why", top = 14.dp) {
                Card {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Glyph(R.drawable.ic_heart, 17.dp, mark)
                            Txt(s.myWhy, Type.sub, Modifier.padding(start = 7.dp), c.soft)
                        }
                        Gap(5.dp)
                        Txt(x.habit.why, Type.head)
                    }
                }
            }
        }
        section(s.journey)
        block("map") { JourneyCard(x) }
        section(s.milestones)
        item("medals") {
            val all = remember(x.goal, x.target, x.reached) { Milestones.forGoal(x.goal).filter { it <= maxOf(x.goal, x.target, 40) || it <= x.reached } }
            val list = rememberLazyListState((all.indexOfFirst { it > x.days } - 1).coerceAtLeast(0))
            LazyRow(state = list, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Gutter), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(all) { d -> Medal(d, x.reached >= d, medalHue(d)) }
            }
        }
        if (x.isQuit && (x.habit.icon == "cigarette_slash" || x.habit.icon == "cigarette")) {
            section(s.recovery)
            block("recovery") { Recovery(x, mark) }
        }
        section(s.calendar)
        block("calendar") { MonthCard(x) { day -> haptics.tick(); model.tap(x.habit.id, day) } }
        if (x.attempts.isNotEmpty()) {
            section(s.history)
            block("history") {
                Group(inset = 16.dp, rows = x.attempts.take(20).map { a ->
                    {
                        val days = ((a.endAt - a.startAt) / DAY_MS).toInt()
                        Cell(s.days(days), subtitle = listOf(s.date(epochDay(a.endAt, x.zone)), a.trigger).filter { it.isNotBlank() }.joinToString(" • "))
                    }
                })
            }
        }
        if (x.isQuit && !x.habit.archived) {
            block("slip", top = 26.dp) { SoftButton(s.islipped, icon = R.drawable.ib_arrow_counter_clockwise) { slipping = true } }
        }
    }

    if (slipping) SlipSheet(x, { slipping = false }) { at, trigger -> model.slip(x.habit.id, at, trigger) }
    if (deleting) ConfirmSheet(s.deleteTitle, s.deleteBody, s.delete, { deleting = false }) { onBack(); model.delete(x.habit.id) }
    if (raising) GoalSheet(if (x.goal > x.days) x.goal else NextStage.big(x.days), { raising = false }, from = x.days + 1) { model.setGoal(x.habit.id, it) }
}

@Composable
private fun Hero(x: HabitState, onTap: () -> Unit, onSos: () -> Unit) {
    val s = Hod.s
    val hue = Palette.hue(x.habit.color)
    val white = Color.White
    Column(
        Modifier.fillMaxWidth().vivid(Color(hue.top), Color(hue.bottom)).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val now = rememberSeconds()
        val clean by remember(x.habit.startAt) { derivedStateOf { ((now.value - x.habit.startAt).coerceAtLeast(0) / DAY_MS).toInt() } }
        val days = if (x.isQuit) clean else x.days
        Ring(x.fraction, white, white, Modifier.size(212.dp), 15.dp, white.copy(alpha = 0.22f)) {
            Column(Modifier.offset(y = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Glyph(habitIcon(x.habit.icon), 24.dp, white.copy(alpha = 0.9f))
                Rolling(s.num(days), Type.number(if (days >= 1000) 50 else 66), color = white)
                // The digits' line leaves room for descenders they do not have.
                Txt(s.ofDays(x.target), Type.sub, Modifier.offset(y = (-9).dp), white.copy(alpha = 0.85f))
            }
        }
        Gap(12.dp)
        if (x.isQuit) LiveClock(x.habit.startAt, now, Type.number(34), color = white)
        else Txt(if (x.streak > 0) s.streak(x.streak) else s.noStreak, Type.title2, color = white)
        Gap(4.dp)
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Txt(s.started(x.startDay), Type.note, color = white.copy(alpha = 0.85f))
            Txt(s.ends(x.endDay), Type.note, color = white.copy(alpha = 0.85f))
        }
        Gap(14.dp)
        if (x.isQuit) BigButton(s.sos, icon = R.drawable.ic_lifebuoy, color = white, ink = Color(hue.bottom), onClick = onSos)
        else if (x.scheduledToday) {
            val text = when {
                x.doneToday -> s.undo
                x.habit.target > 1 -> s.countOf(x.todayCount, x.habit.target, x.habit.unit)
                else -> s.markDone
            }
            BigButton(text, icon = if (x.doneToday) R.drawable.ib_arrow_counter_clockwise else if (x.habit.target > 1) R.drawable.ib_plus else R.drawable.ib_check, color = white, ink = Color(hue.bottom), onClick = onTap)
        } else Txt(s.restDay, Type.sub, color = white)
    }
}

@Composable
private fun Stats(x: HabitState) {
    val s = Hod.s
    val c = Hod.colors
    val tiles = buildList {
        if (!x.isQuit) add(Triple(R.drawable.ic_fire, s.streakLabel, s.days(x.streak)) to c.orange)
        add(Triple(R.drawable.ic_crown, s.best, s.days(x.best)) to Color(0xFFE0A100))
        if (x.isQuit) add(Triple(R.drawable.ic_shield_check, s.winsLabel, s.num(x.wins)) to c.green)
        if (x.isQuit && x.habit.costPerDay > 0) add(Triple(R.drawable.ic_coins, s.saved, "${s.money(x.saved)} ${LocalSettings.current.currency}") to c.green)
        if (x.isQuit) add(Triple(R.drawable.ic_flag, s.totalDays, s.days(x.totalCleanDays)) to c.accent)
        if (!x.isQuit) add(Triple(R.drawable.ic_chart_line_up, s.rate30, s.percent(rate(x, 30))) to c.accent)
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        tiles.chunked(2).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(12.dp)) {
                row.forEach { (t, color) -> StatTile(t.first, t.second, t.third, color, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

/** Share of scheduled days completed over the last [span] days; today counts only once done. */
fun rate(x: HabitState, span: Int): Float {
    val days = (maxOf(x.startDay, x.today - span + 1)..x.today).map { x.mark(it) }.filter { it == DayMark.DONE || it == DayMark.MISSED || it == DayMark.PARTIAL }
    return if (days.isEmpty()) 0f else days.count { it == DayMark.DONE }.toFloat() / days.size
}

@Composable
fun StatTile(icon: Int, label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(modifier, 15.dp) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Glyph(icon, 17.dp, color)
                Txt(label, Type.note, Modifier.padding(start = 6.dp), Hod.colors.soft, maxLines = 1)
            }
            Gap(3.dp)
            Txt(value, Type.title, maxLines = 1)
        }
    }
}

// region Journey map

@Composable
private fun JourneyCard(x: HabitState) {
    val s = Hod.s
    val c = Hod.colors
    val hue = Palette.hue(x.habit.color)
    val cells = x.journey
    var picked by remember(x.habit.id) { mutableIntStateOf(-1) }
    Card {
        Column {
            val at = cells.getOrNull(picked) ?: cells.firstOrNull { it.state == CellState.TODAY } ?: cells.last()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Txt(s.dayN(at.index + 1), Type.head)
                    Txt(s.fullDate(at.day), Type.note, color = c.soft)
                }
                Txt(
                    when (at.state) { CellState.DONE -> s.legendDone; CellState.MISSED -> s.legendMissed; CellState.TODAY -> s.legendToday; else -> s.legendFuture },
                    Type.sub, color = c.soft,
                )
            }
            Gap(12.dp)
            JourneyGrid(cells, Color(hue.top), Color(hue.bottom), hue.mark(c.dark), if (x.isQuit) x.todayFraction else 0f, picked) { picked = if (picked == it) -1 else it }
            if (!x.isQuit) {
                Gap(10.dp)
                Txt(s.missedNote, Type.note, color = c.soft)
            }
        }
    }
}

@Composable
private fun JourneyGrid(cells: List<JourneyCell>, top: Color, bottom: Color, mark: Color, today: Float, picked: Int, onPick: (Int) -> Unit) {
    val c = Hod.colors
    val s = Hod.s
    val cols = when { cells.size <= 21 -> 7; cells.size <= 120 -> 10; else -> 15 }
    val rows = ceil(cells.size / cols.toFloat()).toInt()
    val rtl = s.rtl
    val spoken = s.doneOf(cells.count { it.state == CellState.DONE }, cells.size)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val size = maxWidth / cols
        Canvas(
            Modifier.fillMaxWidth().height(size * rows).semantics { contentDescription = spoken }
                .pointerInput(cells.size, cols) {
                    detectTapGestures { p ->
                        val cell = this.size.width / cols.toFloat()
                        val col = (p.x / cell).toInt().coerceIn(0, cols - 1).let { if (rtl) cols - 1 - it else it }
                        val i = (p.y / cell).toInt() * cols + col
                        if (i in cells.indices) onPick(i)
                    }
                },
        ) {
            val u = this.size.width / cols
            val gap = u * 0.09f
            val radius = CornerRadius(u * 0.27f)
            cells.forEachIndexed { i, cell ->
                val col = (i % cols).let { if (layoutDirection == LayoutDirection.Rtl) cols - 1 - it else it }
                val at = Offset(col * u + gap, i / cols * u + gap)
                val box = Size(u - gap * 2, u - gap * 2)
                when (cell.state) {
                    CellState.DONE -> {
                        drawRoundRect(Brush.verticalGradient(listOf(top, bottom), at.y, at.y + box.height), at, box, radius)
                    }
                    CellState.TODAY -> {
                        drawRoundRect(c.fill, at, box, radius)
                        if (today > 0) clipRect(at.x, at.y + box.height * (1 - today), at.x + box.width, at.y + box.height) { drawRoundRect(mark.copy(alpha = 0.5f), at, box, radius) }
                        outline(mark, at, box, radius, 2.dp.toPx())
                    }
                    CellState.MISSED -> {
                        drawRoundRect(c.fill, at, box, radius)
                        drawCircle(c.faint, u * 0.07f, Offset(at.x + box.width / 2, at.y + box.height / 2))
                    }
                    CellState.FUTURE -> drawRoundRect(c.fill, at, box, radius)
                }
                if (i == picked) outline(c.ink, at, box, radius, 2.dp.toPx())
            }
        }
    }
}

private fun DrawScope.outline(color: Color, at: Offset, box: Size, r: CornerRadius, w: Float) =
    drawRoundRect(color, Offset(at.x + w / 2, at.y + w / 2), Size(box.width - w, box.height - w), CornerRadius(r.x - w / 2), Stroke(w))

// endregion

@Composable
private fun MonthCard(x: HabitState, onTap: (Long) -> Unit) {
    val s = Hod.s
    val c = Hod.colors
    val hue = Palette.hue(x.habit.color)
    val mark = hue.mark(c.dark)
    var offset by remember { mutableIntStateOf(0) }
    val (first, title, length) = s.month(x.today, offset)
    Card {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt(title, Type.head, Modifier.weight(1f))
                val (older, newer) = if (s.rtl) R.drawable.ib_caret_right to R.drawable.ib_caret_left else R.drawable.ib_caret_left to R.drawable.ib_caret_right
                Box(Modifier.tap(scale = 0.85f) { offset-- }.size(40.dp), Alignment.Center) { Glyph(older, 17.dp, c.accent, label = s.back) }
                Box(Modifier.tap(offset < 0, 0.85f) { offset++ }.size(40.dp), Alignment.Center) { Glyph(newer, 17.dp, if (offset < 0) c.accent else c.faint, label = s.next) }
            }
            Gap(6.dp)
            Row { for (i in 0..6) Txt(s.weekdayShort(i), Type.note, Modifier.weight(1f), c.soft, TextAlign.Center) }
            val lead = weekIndex(first)
            for (week in 0 until (lead + length + 6) / 7) {
                Row {
                    for (i in 0..6) {
                        val n = week * 7 + i - lead
                        if (n !in 0 until length) { Box(Modifier.weight(1f)); continue }
                        val day = first + n
                        val state = x.mark(day)
                        val editable = !x.isQuit && day in x.startDay..x.today
                        Box(Modifier.weight(1f).height(44.dp).then(if (editable) Modifier.tap(scale = 0.85f) { onTap(day) } else Modifier), Alignment.Center) {
                            val base = Modifier.size(36.dp)
                            Box(
                                when {
                                    state == DayMark.DONE -> base.background(mark, CircleShape)
                                    state == DayMark.PARTIAL -> base.background(mark.copy(alpha = 0.25f), CircleShape)
                                    state == DayMark.MISSED -> base.background(c.fill, CircleShape)
                                    else -> base
                                },
                                Alignment.Center,
                            ) {
                                if (day == x.today && state != DayMark.DONE) Canvas(Modifier.fillMaxSize()) { drawCircle(mark, size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx())) }
                                Txt(
                                    s.dayOfMonth(day), Type.sub,
                                    color = when (state) { DayMark.DONE -> Color.White; DayMark.FUTURE, DayMark.BEFORE, DayMark.OFF -> if (day == x.today) c.ink else c.faint; else -> c.ink },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Recovery(x: HabitState, mark: Color) {
    val s = Hod.s
    val c = Hod.colors
    val hours = x.elapsedMs / 3_600_000.0
    Group(footer = s.recoverySource, inset = 56.dp, rows = smokingRecovery.map { r ->
        {
            val f = (hours / r.hours).toFloat().coerceIn(0f, 1f)
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                CheckRing(f, f >= 1f, mark, size = 28.dp)
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Txt(s.text(r), Type.call, color = if (f >= 1f) c.ink else c.soft)
                    if (f < 1f) { Gap(6.dp); Bar(f, mark, c.fill, height = 5.dp) }
                }
            }
        }
    })
}

class MenuItem(val title: String, val icon: Int, val color: Color? = null, val run: () -> Unit)

/** A glass menu that unfolds from the button that opened it. */
@Composable
private fun Menu(shown: Boolean, close: () -> Unit, items: List<MenuItem>) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    if (shown) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { close() } })
    val corner = if (Hod.s.rtl) TransformOrigin(0.1f, 0f) else TransformOrigin(0.9f, 0f)
    Box(Modifier.fillMaxSize().padding(top = top + 58.dp, start = 14.dp, end = 14.dp), Alignment.TopEnd) {
        AnimatedVisibility(
            shown, enter = scaleIn(spring(0.72f, 520f), 0.3f, corner) + fadeIn(), exit = scaleOut(spring(1f, 700f), 0.3f, corner) + fadeOut(),
        ) {
            Column(Modifier.width(232.dp).glass(RoundedCornerShape(28.dp)).padding(vertical = 7.dp)) {
                items.forEach {
                    val ink = it.color ?: Hod.colors.ink
                    Row(
                        Modifier.fillMaxWidth().tap(scale = 0.97f) { close(); it.run() }.heightIn(min = 48.dp).padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Txt(it.title, Type.body, Modifier.weight(1f), ink)
                        Glyph(it.icon, 20.dp, ink)
                    }
                }
            }
        }
    }
}
