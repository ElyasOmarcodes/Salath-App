package app.hod.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hod.R
import app.hod.core.habitIcon
import app.hod.data.Settings
import app.hod.domain.DAY_MS
import app.hod.domain.DayMark
import app.hod.domain.HabitState
import app.hod.domain.Milestones
import app.hod.domain.Palette
import app.hod.domain.Quotes
import app.hod.domain.isScheduled
import app.hod.domain.weekIndex
import app.hod.ui.AppModel
import app.hod.ui.components.Bar
import app.hod.ui.components.BigButton
import app.hod.ui.components.Card
import app.hod.ui.components.CheckRing
import app.hod.ui.components.Gap
import app.hod.ui.components.GlassButton
import app.hod.ui.components.Glyph
import app.hod.ui.components.Group
import app.hod.ui.components.IconTile
import app.hod.ui.components.Page
import app.hod.ui.components.Ring
import app.hod.ui.components.Rolling
import app.hod.ui.components.rememberBaseline
import app.hod.ui.components.block
import app.hod.ui.components.rememberSeconds
import app.hod.ui.components.section
import app.hod.ui.glass.paneOnColor
import app.hod.ui.glass.tap
import app.hod.ui.glass.vivid
import app.hod.ui.theme.Hod
import app.hod.ui.theme.LocalInk
import app.hod.ui.theme.Txt
import app.hod.ui.theme.Type
import app.hod.ui.theme.mark
import app.hod.ui.theme.rememberHaptics
import app.hod.widget.Widgets
import java.time.LocalTime

/** Average completion across everything that asked for something that day; null when nothing did. */
fun dayFraction(states: List<HabitState>, day: Long): Float? {
    val parts = states.mapNotNull { x ->
        when {
            day > x.today -> null
            x.isQuit -> when (x.mark(day)) { DayMark.DONE -> 1f; DayMark.MISSED -> 0f; else -> null }
            day < x.startDay || !x.habit.isScheduled(day) -> null
            else -> ((x.entries[day] ?: 0).toFloat() / x.habit.target).coerceAtMost(1f)
        }
    }
    return if (parts.isEmpty()) null else parts.average().toFloat()
}

@Composable
fun TodayScreen(model: AppModel, states: List<HabitState>, settings: Settings, bottom: Dp, open: (String) -> Unit) {
    val s = Hod.s
    val c = Hod.colors
    val today = states.firstOrNull()?.today ?: java.time.LocalDate.now().toEpochDay()
    var picked by rememberSaveable { mutableStateOf<Long?>(null) }
    val day = picked?.coerceAtMost(today) ?: today
    val haptics = rememberHaptics()
    var quoteShift by rememberSaveable { mutableIntStateOf(0) }

    val quits = states.filter { it.isQuit }
    val builds = states.filter { !it.isQuit && it.habit.isScheduled(day) && day >= it.startDay }

    Page(
        title = s.hello(settings.name, LocalTime.now().hour),
        subtitle = s.fullDate(today),
        bottom = bottom,
        actions = { GlassButton(R.drawable.ib_plus, s.add, tint = c.accent) { open("edit/0") } },
    ) {
        if (states.isEmpty()) {
            block("empty") { EmptyState { open("edit/0") } }
        } else {
            item("week") { WeekStrip(states, today, day) { picked = if (it == today) null else it; haptics.tick() } }
        }
        block("quote", top = 14.dp) {
            val slot = Widgets.quoteSlot(System.currentTimeMillis(), settings.quoteHours) + quoteShift
            QuoteCard(slot) { quoteShift++ }
        }
        if (quits.isNotEmpty()) {
            section(s.quitting)
            quits.forEachIndexed { i, x ->
                block("q${x.habit.id}", top = if (i > 0) 12.dp else 0.dp) {
                    QuitCard(x, onOpen = { open("habit/${x.habit.id}") }, onSos = { open("sos/${x.habit.id}") })
                }
            }
        }
        if (builds.isNotEmpty()) {
            section(s.building) {
                val done = builds.count { (it.entries[day] ?: 0) >= it.habit.target }
                Txt(if (day != today) s.weekday(day) else s.doneOf(done, builds.size), Type.sub, color = if (day != today) c.accent else c.soft)
            }
            block("builds") {
                Group(inset = 71.dp, rows = builds.map { x ->
                    { BuildRow(x, day, { open("habit/${x.habit.id}") }) {
                        val filled = (x.entries[day] ?: 0) + 1 >= x.habit.target && (x.entries[day] ?: 0) < x.habit.target
                        if (filled) haptics.success()
                        model.tap(x.habit.id, day)
                    } }
                })
            }
            if (day == today && builds.all { it.doneToday }) {
                block("done", top = 14.dp) {
                    Row(Modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterVertically) {
                        Glyph(R.drawable.ic_seal_check, 20.dp, c.green)
                        Txt(s.allDone, Type.sub, Modifier.padding(start = 8.dp), c.soft)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState(onAdd: () -> Unit) {
    val s = Hod.s
    Card(padding = 24.dp) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            IconTile(R.drawable.ic_mountains, Palette.hue(0), 76.dp)
            Gap(16.dp)
            Txt(s.emptyTitle, Type.title2, align = TextAlign.Center)
            Gap(6.dp)
            Txt(s.emptyBody, Type.call, color = Hod.colors.soft, align = TextAlign.Center)
            Gap(18.dp)
            BigButton(s.addFirst, icon = R.drawable.ib_plus, onClick = onAdd)
        }
    }
}

/** Twelve weeks, one page each; the present week is the last page. */
@Composable
private fun WeekStrip(states: List<HabitState>, today: Long, selected: Long, onPick: (Long) -> Unit) {
    val s = Hod.s
    val c = Hod.colors
    val weeks = 12
    val pager = rememberPagerState(weeks - 1) { weeks }
    HorizontalPager(pager, Modifier.widthIn(max = 640.dp).fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp)) { page ->
        val first = today - weekIndex(today) - (weeks - 1 - page) * 7L
        Row(Modifier.fillMaxWidth()) {
            for (i in 0..6) {
                val day = first + i
                val future = day > today
                val fraction = remember(states, day) { dayFraction(states, day) }
                val isSelected = day == selected
                val spoken = s.fullDate(day)
                Column(
                    Modifier.weight(1f).tap(enabled = !future, scale = 0.9f) { onPick(day) }
                        .semantics(mergeDescendants = true) { contentDescription = spoken; fraction?.let { stateDescription = s.percent(it) } }
                        .padding(horizontal = 2.dp).clip(CircleShape)
                        .background(if (isSelected) c.card.copy(alpha = if (c.dark) 0.9f else 0.92f) else Color.Transparent)
                        .padding(vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Txt(s.weekdayShort(i), Type.note, color = if (day == today) c.accent else c.soft)
                    Gap(5.dp)
                    Ring(
                        fraction ?: 0f, c.accent, c.accent, Modifier.size(37.dp), 3.5.dp,
                        track = if (future) Color.Transparent else c.fill,
                    ) { Txt(s.dayOfMonth(day), Type.sub, color = if (future) c.faint else c.ink) }
                }
            }
        }
    }
}

@Composable
fun QuoteCard(slot: Long, onNext: () -> Unit) {
    val s = Hod.s
    val q = Quotes.at(slot)
    val hue = Palette.hue(Math.floorMod(slot, Palette.hues.size))
    Column(
        Modifier.fillMaxWidth().tap(scale = 0.985f, label = s.next, onClick = onNext).vivid(Color(hue.top), Color(hue.bottom))
            .animateContentSize().padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        CompositionLocalProvider(LocalInk provides Color.White) {
            Glyph(R.drawable.ic_quotes, 24.dp, Color.White.copy(alpha = 0.5f))
            Gap(4.dp)
            Txt(s.quote(q), Type.title2)
            Gap(8.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt(s.source(q) ?: s.courage, Type.note, Modifier.weight(1f), Color.White.copy(alpha = 0.8f))
                Glyph(R.drawable.ib_arrows_clockwise, 15.dp, Color.White.copy(alpha = 0.8f))
            }
        }
    }
}

/** Seconds, minutes and hours since the last completed day, with the day count beside them. */
@Composable
fun LiveDays(x: HabitState, big: Int, small: Int, ink: Color = Color.White) {
    val s = Hod.s
    val now = rememberSeconds()
    val elapsed = (now - x.habit.startAt).coerceAtLeast(0)
    val days = (elapsed / DAY_MS).toInt()
    CompositionLocalProvider(LocalInk provides ink) {
        val dayBase = rememberBaseline(Type.number(big))
        val clockBase = rememberBaseline(Type.number(small))
        Row(Modifier.fillMaxWidth()) {
            Rolling(s.num(days), Type.number(big), Modifier.alignBy { dayBase })
            Txt(s.daysWord(days), Type.title2, Modifier.weight(1f).padding(start = 8.dp).alignByBaseline(), ink.copy(alpha = 0.85f))
            Rolling(s.hms(elapsed % DAY_MS / 1000), Type.number(small), Modifier.alignBy { clockBase })
        }
    }
}

@Composable
fun QuitCard(x: HabitState, onOpen: () -> Unit, onSos: () -> Unit) {
    val s = Hod.s
    val hue = Palette.hue(x.habit.color)
    val white = Color.White
    Column(
        Modifier.fillMaxWidth().tap(scale = 0.98f, onClick = onOpen).vivid(Color(hue.top), Color(hue.bottom)).padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).paneOnColor(app.hod.ui.glass.smooth(12.dp)), Alignment.Center) { Glyph(habitIcon(x.habit.icon), 23.dp, white) }
            Txt(x.habit.name, Type.head, Modifier.weight(1f).padding(horizontal = 12.dp), white, maxLines = 1)
            Row(
                Modifier.tap(scale = 1.06f, onClick = onSos).heightIn(min = 40.dp).paneOnColor().padding(horizontal = 13.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Glyph(R.drawable.ic_lifebuoy, 18.dp, white)
                Txt(s.sos, Type.sub, Modifier.padding(start = 6.dp), white, maxLines = 1)
            }
        }
        Gap(4.dp)
        LiveDays(x, 62, 27)
        Bar(x.fraction, white, white.copy(alpha = 0.24f))
        Gap(9.dp)
        Row {
            Txt(s.nextStop(x.nextMilestone), Type.sub, Modifier.weight(1f), white.copy(alpha = 0.88f), maxLines = 1)
            Txt(if (x.goalReached) s.goalReached else s.daysLeft(x.remaining), Type.sub, color = white.copy(alpha = 0.88f), maxLines = 1)
        }
    }
}

@Composable
private fun BuildRow(x: HabitState, day: Long, onOpen: () -> Unit, onTap: () -> Unit) {
    val s = Hod.s
    val c = Hod.colors
    val hue = Palette.hue(x.habit.color)
    val count = x.entries[day] ?: 0
    val done = count >= x.habit.target
    Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).tap(scale = 0.985f, onClick = onOpen).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(habitIcon(x.habit.icon), hue, 43.dp)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Txt(x.habit.name, Type.head, color = if (done) c.soft else c.ink, maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (x.habit.target > 1) {
                        Txt(s.countOf(count, x.habit.target, x.habit.unit), Type.note, color = c.soft, maxLines = 1)
                    } else if (x.streak > 0) {
                        Glyph(R.drawable.ic_fire, 14.dp, c.orange)
                        Txt(s.streak(x.streak), Type.note, Modifier.padding(start = 4.dp), c.soft, maxLines = 1)
                    } else {
                        Txt(s.noStreak, Type.note, color = c.soft, maxLines = 1)
                    }
                }
            }
        }
        val label = if (done) "${s.undo}: ${x.habit.name}" else "${s.markDone}: ${x.habit.name}"
        Box(
            Modifier.tap(scale = 0.86f, label = label, onClick = onTap).semantics { contentDescription = label }.size(54.dp),
            Alignment.Center,
        ) { CheckRing(count.toFloat() / x.habit.target, done, hue.mark(c.dark), plus = x.habit.target > 1) }
    }
}

/** A round medal for a milestone: vivid once earned, quiet until then. */
@Composable
fun Medal(days: Int, earned: Boolean, hueIndex: Int, size: Dp = 84.dp) {
    val s = Hod.s
    val c = Hod.colors
    val hue = Palette.hue(hueIndex)
    Column(Modifier.widthIn(min = size + 12.dp, max = size + 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val body = Modifier.size(size)
        Box(if (earned) body.vivid(Color(hue.top), Color(hue.bottom), CircleShape) else body.clip(CircleShape).background(c.fill), Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val ink = if (earned) Color.White else c.faint
                Glyph(if (earned) R.drawable.ic_trophy else R.drawable.ic_lock, size * 0.20f, ink.copy(alpha = if (earned) 0.85f else ink.alpha))
                Txt(s.num(days), Type.number((size.value * 0.30f).toInt()), color = ink)
            }
        }
        Gap(6.dp)
        Txt(s.milestone(days), Type.note, color = if (earned) c.ink else c.soft, align = TextAlign.Center, maxLines = 1)
    }
}

fun medalHue(days: Int): Int = Milestones.all.indexOf(days).let { if (it < 0) 0 else it }
