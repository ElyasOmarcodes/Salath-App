package app.hod.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.hod.R
import app.hod.core.habitIcon
import app.hod.domain.Badge
import app.hod.domain.HabitState
import app.hod.domain.Milestones
import app.hod.domain.Palette
import app.hod.domain.dayFraction
import app.hod.domain.weekIndex
import app.hod.ui.components.Bar
import app.hod.ui.components.Card
import app.hod.ui.components.Gap
import app.hod.ui.components.Group
import app.hod.ui.components.Gutter
import app.hod.ui.components.IconTile
import app.hod.ui.components.Page
import app.hod.ui.components.block
import app.hod.ui.components.section
import app.hod.ui.glass.tap
import app.hod.ui.theme.Hod
import app.hod.ui.theme.LocalSettings
import app.hod.ui.theme.Txt
import app.hod.ui.theme.Type
import app.hod.ui.theme.mark
import app.hod.ui.theme.rememberHaptics

@Composable
fun ProgressScreen(states: List<HabitState>, badges: List<Badge>, bottom: Dp, open: (String) -> Unit) {
    val s = Hod.s
    val c = Hod.colors
    Page(s.progress, bottom = bottom, glow = Triple(Color(0xFF3FC463), Color(0xFF3D9BFF), Color(0xFF7C6CFF))) {
        if (states.isEmpty()) {
            block { Card { Txt(s.noData, Type.call, Modifier.fillMaxWidth().padding(vertical = 14.dp), c.soft, TextAlign.Center) } }
            return@Page
        }
        val today = states.first().today
        block("tiles") {
            val saved = states.sumOf { it.saved }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(12.dp)) {
                    StatTile(R.drawable.ic_flag, s.totalDays, s.num(states.sumOf { it.totalCleanDays }), c.accent, Modifier.weight(1f).fillMaxHeight())
                    StatTile(R.drawable.ic_crown, s.best, s.days(states.maxOf { it.best }), Color(0xFFE0A100), Modifier.weight(1f).fillMaxHeight())
                }
                Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(12.dp)) {
                    StatTile(R.drawable.ic_shield_check, s.winsLabel, s.num(states.sumOf { it.wins }), c.green, Modifier.weight(1f).fillMaxHeight())
                    if (saved > 0) StatTile(R.drawable.ic_coins, s.saved, "${s.money(saved)} ${LocalSettings.current.currency}", c.green, Modifier.weight(1f).fillMaxHeight())
                    else StatTile(R.drawable.ic_trophy, s.badges, s.num(badges.size), c.orange, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
        section(s.thisWeek)
        block("week") { WeekBars(states, today) }
        block("challenge", top = 12.dp) { WeekCard(states, today) }
        section(s.consistency) { Txt(s.last17, Type.note, color = c.soft) }
        block("heat") { HeatMap(states, today) }
        section(s.badges)
        item("badges") {
            val earned = remember(badges) { badges.map { it.days }.toSet() }
            val shown = Milestones.all.filter { it in earned } + Milestones.all.filter { it !in earned }
            LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Gutter), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(shown) { d -> Medal(d, d in earned, medalHue(d)) }
            }
        }
        section(s.perHabit)
        block("habits") {
            Group(inset = 68.dp, rows = states.map { x ->
                {
                    val hue = Palette.hue(x.habit.color)
                    Row(Modifier.fillMaxWidth().tap(scale = 0.985f) { open("habit/${x.habit.id}") }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconTile(habitIcon(x.habit.icon), hue, 40.dp)
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Row {
                                Txt(x.habit.name, Type.head, Modifier.weight(1f), maxLines = 1)
                                Txt("${s.num(x.days)} / ${s.num(x.target)}".let { "\u2066$it\u2069" }, Type.sub, color = c.soft)
                            }
                            Gap(5.dp)
                            Bar(x.fraction, hue.mark(c.dark), c.fill, height = 7.dp)
                        }
                    }
                }
            })
        }
    }
}

/** One bar per day of the present week. Touching a bar moves the reading above to it. */
@Composable
private fun WeekBars(states: List<HabitState>, today: Long) {
    val s = Hod.s
    val c = Hod.colors
    val haptics = rememberHaptics()
    val first = today - weekIndex(today)
    val values = remember(states, today) { List(7) { dayFraction(states, first + it) } }
    var picked by remember(today) { mutableIntStateOf(weekIndex(today)) }
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, spring(0.8f, 70f)) }
    val known = values.filterNotNull()
    val average = if (known.isEmpty()) 0f else known.average().toFloat()
    Card {
        Column {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Txt(s.fullDate(first + picked), Type.note, color = c.soft)
                    Txt(values[picked]?.let(s::percent) ?: "—", Type.title)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Txt(s.average, Type.note, color = c.soft)
                    Txt(s.percent(average), Type.title2, color = c.soft)
                }
            }
            Gap(12.dp)
            val spoken = values.mapIndexed { i, v -> "${s.weekday(i)} ${v?.let(s::percent) ?: "—"}" }.joinToString("، ")
            Canvas(
                Modifier.fillMaxWidth().height(132.dp).semantics { contentDescription = spoken }
                    .pointerInput(s.rtl) {
                        detectTapGestures { p ->
                            val i = (p.x / (size.width / 7f)).toInt().coerceIn(0, 6).let { if (s.rtl) 6 - it else it }
                            if (first + i <= today) { picked = i; haptics.tick() }
                        }
                    },
            ) {
                val slot = size.width / 7
                val w = minOf(slot * 0.46f, 24.dp.toPx())
                val r = CornerRadius(4.dp.toPx())
                // A quiet line at each half; the bars carry the reading.
                for (g in 0..2) drawLine(c.line, Offset(0f, size.height * g / 2), Offset(size.width, size.height * g / 2), 0.7.dp.toPx())
                values.forEachIndexed { i, v ->
                    val slotAt = if (layoutDirection == LayoutDirection.Rtl) 6 - i else i
                    val x = slot * slotAt + (slot - w) / 2
                    val h = size.height * (v ?: 0f) * grow.value
                    if (h < 1f) return@forEachIndexed
                    val color = c.accent.copy(alpha = if (i == picked) 1f else 0.42f)
                    // Rounded at the reading, square where it stands on the baseline.
                    val bar = Path().apply { addRoundRect(RoundRect(Rect(Offset(x, size.height - h), Size(w, h)), topLeft = r, topRight = r)) }
                    drawPath(bar, color)
                }
            }
            Gap(6.dp)
            Row { for (i in 0..6) Txt(s.weekdayShort(i), Type.note, Modifier.weight(1f), if (i == picked) c.ink else c.soft, TextAlign.Center) }
        }
    }
}

/** Seventeen weeks of days, one hue from faint to full. */
@Composable
private fun HeatMap(states: List<HabitState>, today: Long) {
    val s = Hod.s
    val c = Hod.colors
    val weeks = 17
    val first = today - weekIndex(today) - (weeks - 1) * 7L
    val values = remember(states, today) { List(weeks * 7) { dayFraction(states, first + it) } }
    var picked by remember { mutableStateOf<Int?>(null) }
    fun shade(v: Float) = c.accent.copy(alpha = when { v <= 0f -> 0f; v < 0.34f -> 0.26f; v < 0.67f -> 0.48f; v < 1f -> 0.72f; else -> 1f })
    Card {
        Column {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val u = maxWidth / weeks
                Canvas(
                    Modifier.fillMaxWidth().height(u * 7).semantics { contentDescription = s.consistency }
                        .pointerInput(s.rtl) {
                            detectTapGestures { p ->
                                val cell = size.width / weeks.toFloat()
                                val w = (p.x / cell).toInt().coerceIn(0, weeks - 1).let { if (s.rtl) weeks - 1 - it else it }
                                val i = w * 7 + (p.y / cell).toInt().coerceIn(0, 6)
                                picked = if (picked == i || first + i > today) null else i
                            }
                        },
                ) {
                    val cell = size.width / weeks
                    val gap = 1.5.dp.toPx()
                    val r = CornerRadius(cell * 0.26f)
                    values.forEachIndexed { i, v ->
                        if (first + i > today) return@forEachIndexed
                        val w = (i / 7).let { if (layoutDirection == LayoutDirection.Rtl) weeks - 1 - it else it }
                        val at = Offset(w * cell + gap, i % 7 * cell + gap)
                        val box = Size(cell - gap * 2, cell - gap * 2)
                        drawRoundRect(c.fill, at, box, r)
                        if (v != null && v > 0) drawRoundRect(shade(v), at, box, r)
                        if (i == picked) drawRoundRect(c.ink, at, box, r, androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
                    }
                }
            }
            Gap(10.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                val i = picked
                Txt(if (i != null) s.date(first + i, year = false) + " • " + (values[i]?.let(s::percent) ?: "—") else "", Type.note, Modifier.weight(1f), c.ink)
                Txt(s.less, Type.note, Modifier.padding(horizontal = 5.dp), c.soft)
                Canvas(Modifier.size(64.dp, 11.dp)) {
                    listOf(0f, 0.2f, 0.5f, 0.8f, 1f).forEachIndexed { k, v ->
                        val at = if (layoutDirection == LayoutDirection.Rtl) 4 - k else k
                        val w = size.width / 5
                        val box = Size(w - 2.dp.toPx(), size.height)
                        drawRoundRect(c.fill, Offset(at * w, 0f), box, CornerRadius(3.dp.toPx()))
                        drawRoundRect(shade(v), Offset(at * w, 0f), box, CornerRadius(3.dp.toPx()))
                    }
                }
                Txt(s.moreWord, Type.note, Modifier.padding(horizontal = 5.dp), c.soft)
            }
        }
    }
}
