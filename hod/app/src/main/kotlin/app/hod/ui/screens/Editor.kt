package app.hod.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.hod.R
import app.hod.core.habitIcon
import app.hod.core.habitIcons
import app.hod.data.Settings
import app.hod.domain.EVERY_DAY
import app.hod.domain.Habit
import app.hod.domain.HabitType
import app.hod.domain.Palette
import app.hod.domain.Templates
import app.hod.domain.epochDay
import app.hod.ui.components.BigButton
import app.hod.ui.components.Card
import app.hod.ui.components.Cell
import app.hod.ui.components.Chip
import app.hod.ui.components.Field
import app.hod.ui.components.Gap
import app.hod.ui.components.Glyph
import app.hod.ui.components.GlassButton
import app.hod.ui.components.Group
import app.hod.ui.components.Gutter
import app.hod.ui.components.IconTile
import app.hod.ui.components.Page
import app.hod.ui.components.Segments
import app.hod.ui.components.Stepper
import app.hod.ui.components.block
import app.hod.ui.components.section
import app.hod.ui.glass.tap
import app.hod.ui.theme.Hod
import app.hod.ui.theme.LocalSettings
import app.hod.ui.theme.Txt
import app.hod.ui.theme.Type
import app.hod.ui.theme.brush
import app.hod.ui.theme.mark
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

fun freshHabit(type: HabitType): Habit {
    val now = System.currentTimeMillis()
    return Habit(name = "", type = type, icon = if (type == HabitType.QUIT) "prohibit" else "star", color = 0, startAt = now, createdAt = now, goalDays = 40)
}

private sealed interface Picker {
    data object Goal : Picker
    data object Date : Picker
    data object Time : Picker
    /** [index] is -1 for a new reminder. */
    data class Remind(val index: Int) : Picker
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(existing: Habit?, onSave: (Habit) -> Unit, onBack: () -> Unit) {
    val s = Hod.s
    val c = Hod.colors
    val settings: Settings = LocalSettings.current
    val focus = LocalFocusManager.current
    val zone = remember { ZoneId.systemDefault() }
    var h by remember { mutableStateOf(existing ?: freshHabit(HabitType.QUIT)) }
    var cost by remember { mutableStateOf(existing?.costPerDay?.takeIf { it > 0 }?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "") }
    var picker by remember { mutableStateOf<Picker?>(null) }
    var allIcons by remember { mutableStateOf(false) }
    val quit = h.type == HabitType.QUIT
    val hue = Palette.hue(h.color)
    val mark = hue.mark(c.dark)
    val ready = h.name.isNotBlank() && h.daysMask and EVERY_DAY != 0

    fun save() {
        focus.clearFocus()
        onSave(h.copy(name = h.name.trim(), why = h.why.trim(), unit = h.unit.trim(), costPerDay = parseNumber(cost)))
    }

    Page(
        title = if (existing == null) s.newHabit else s.editHabit, onBack = onBack, bottom = 40.dp,
        glow = Triple(Color(hue.top), Color(hue.bottom), Color(hue.top)),
        actions = { if (ready) GlassButton(R.drawable.ib_check, s.save, tint = Color(hue.bottom), onClick = ::save) },
    ) {
        if (existing == null) {
            block("type") {
                Segments(listOf(s.quitType, s.buildType), if (quit) 0 else 1) {
                    val type = if (it == 0) HabitType.QUIT else HabitType.BUILD
                    if (type != h.type) h = freshHabit(type).copy(why = h.why, reminders = h.reminders)
                }
            }
            item("templates") {
                val list = remember(h.type) { Templates.all.filter { it.type == h.type } }
                LazyRow(Modifier.padding(top = 14.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Gutter), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(list) { t ->
                        val chosen = h.name == s.name(t)
                        Column(
                            Modifier.width(104.dp).tap(scale = 0.95f) {
                                h = h.copy(name = s.name(t), icon = t.icon, color = t.color, goalDays = t.goal, target = t.target, unit = s.unit(t))
                            }.clip(app.hod.ui.glass.smooth(22.dp)).background(c.card)
                                .then(if (chosen) Modifier.border(2.dp, Palette.hue(t.color).mark(c.dark), app.hod.ui.glass.smooth(22.dp)) else Modifier)
                                .padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            IconTile(habitIcon(t.icon), Palette.hue(t.color), 42.dp)
                            Gap(7.dp)
                            Box(Modifier.fillMaxWidth(), Alignment.Center) { Txt(s.name(t) + "\n", Type.note, align = TextAlign.Center, maxLines = 2) }
                        }
                    }
                }
            }
        }
        block("name", top = 16.dp) {
            Card(padding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(habitIcon(h.icon), hue, 54.dp)
                    Field(h.name, { h = h.copy(name = it.take(60)) }, s.habitName, Modifier.padding(start = 15.dp))
                }
            }
        }
        section(s.look)
        block("look") {
            Card(padding = 16.dp) {
                Column {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
                        Palette.hues.forEachIndexed { i, x ->
                            Box(
                                Modifier.tap(scale = 0.88f, role = Role.RadioButton) { h = h.copy(color = i) }.size(38.dp)
                                    .semantics { contentDescription = s.num(i + 1); toggleableState = if (h.color == i) ToggleableState.On else ToggleableState.Off }
                                    .then(if (h.color == i) Modifier.border(2.5.dp, x.mark(c.dark), CircleShape) else Modifier).padding(5.dp)
                                    .clip(CircleShape).background(x.brush),
                            )
                        }
                    }
                    Gap(12.dp)
                    val names = habitIcons.keys.toList()
                    val shown = if (allIcons) names else (listOf(h.icon) + names.filter { it != h.icon }).take(13)
                    val perRow = 7
                    (shown + (if (allIcons) emptyList() else listOf("…"))).chunked(perRow).forEach { row ->
                        Row {
                            row.forEach { name ->
                                val on = name == h.icon
                                Box(
                                    Modifier.weight(1f).aspectRatio(1f).padding(3.dp).tap(scale = 0.88f) { if (name == "…") allIcons = true else h = h.copy(icon = name) }
                                        .clip(app.hod.ui.glass.smooth(13.dp)).background(if (on) mark else c.fill)
                                        .semantics { contentDescription = name },
                                    Alignment.Center,
                                ) { Glyph(if (name == "…") R.drawable.ib_dots_three else habitIcon(name), 23.dp, if (on) Color.White else c.soft) }
                            }
                            repeat(perRow - row.size) { Box(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
        section(s.howLong)
        block("goal") {
            Card(padding = 16.dp) {
                Column {
                    val presets = listOf(7, 21, 30, 40, 66, 90, 100, 365)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        presets.forEach { d -> Chip(s.days(d), h.goalDays == d, color = mark) { h = h.copy(goalDays = d) } }
                        val other = h.goalDays !in presets
                        Chip(if (other) s.days(h.goalDays) else s.custom, other, color = mark) { picker = Picker.Goal }
                    }
                    Gap(10.dp)
                    Txt(s.goalHint, Type.note, color = c.soft)
                }
            }
        }
        section(s.startedAt)
        block("start") {
            Group(inset = 16.dp, rows = buildList {
                add { Cell(s.startDate, value = s.date(epochDay(h.startAt, zone)), chevron = true, onClick = { picker = Picker.Date }) }
                if (quit) add { Cell(s.startTime, value = s.time(Instant.ofEpochMilli(h.startAt).atZone(zone).toLocalTime()), chevron = true, onClick = { picker = Picker.Time }) }
            })
        }
        if (!quit) {
            section(s.whichDays)
            block("days") {
                Card(padding = 14.dp) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        for (i in 0..6) {
                            val on = h.daysMask and (1 shl i) != 0
                            Box(
                                Modifier.tap(scale = 0.88f, role = Role.Checkbox) { h = h.copy(daysMask = h.daysMask xor (1 shl i)) }.size(41.dp).clip(CircleShape)
                                    .background(if (on) mark else c.fill)
                                    .semantics { contentDescription = s.weekday(i); toggleableState = if (on) ToggleableState.On else ToggleableState.Off },
                                Alignment.Center,
                            ) { Txt(s.weekdayShort(i), Type.head, color = if (on) Color.White else c.soft) }
                        }
                    }
                }
            }
            block("target", top = 14.dp) {
                Group(inset = 16.dp, rows = buildList {
                    add { Cell(s.timesADay, trailing = { Stepper(h.target, 1..50, s.timesADay) { h = h.copy(target = it) } }) }
                    if (h.target > 1) add { Box(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) { Field(h.unit, { h = h.copy(unit = it.take(20)) }, s.unitLabel) } }
                })
            }
        }
        section(s.reminders)
        block("reminders") {
            Group(inset = 60.dp, rows = buildList {
                h.reminders.forEachIndexed { i, m -> add { Cell(s.clock(m), R.drawable.ic_bell, Palette.hue(7), chevron = true, onClick = { picker = Picker.Remind(i) }) } }
                add { Cell(s.addReminder, R.drawable.ib_plus, color = c.accent, onClick = { picker = Picker.Remind(-1) }) }
            })
        }
        section(s.myWhy)
        block("why") { Card { Field(h.why, { h = h.copy(why = it.take(300)) }, s.whyHint, lines = 2) } }
        if (quit) {
            block("cost", top = 14.dp) {
                Group(inset = 60.dp, rows = listOf {
                    Cell(s.costLabel, R.drawable.ic_coins, Palette.hue(4), trailing = {
                        Row(Modifier.width(120.dp), verticalAlignment = Alignment.CenterVertically) {
                            Field(cost, { v -> cost = v.filter { it.isDigit() || it == '.' }.take(9) }, s.num(0), Modifier.weight(1f), number = true, align = TextAlign.End)
                            Txt(settings.currency, Type.body, Modifier.padding(start = 7.dp), c.soft)
                        }
                    })
                })
            }
        }
        block("save", top = 26.dp) { Box(Modifier.imePadding()) { BigButton(s.save, color = mark, enabled = ready, icon = R.drawable.ib_check) { save() } } }
    }

    when (val p = picker) {
        Picker.Goal -> GoalSheet(h.goalDays, { picker = null }) { h = h.copy(goalDays = it) }
        Picker.Date -> DateSheet(s.startDate, h.startAt, { picker = null }) { h = h.copy(startAt = it) }
        Picker.Time -> {
            val at = Instant.ofEpochMilli(h.startAt).atZone(zone)
            TimeSheet(s.startTime, at.hour * 60 + at.minute, { picker = null }) { m ->
                val moment = LocalDate.from(at).atTime(LocalTime.of(m / 60, m % 60)).atZone(zone).toInstant().toEpochMilli()
                h = h.copy(startAt = moment.coerceAtMost(System.currentTimeMillis()))
            }
        }
        is Picker.Remind -> {
            val old = h.reminders.getOrNull(p.index)
            TimeSheet(
                s.reminders, old ?: (20 * 60), { picker = null },
                onRemove = if (old != null) ({ h = h.copy(reminders = h.reminders - old) }) else null,
            ) { m -> h = h.copy(reminders = ((if (old != null) h.reminders - old else h.reminders) + m).distinct().sorted()) }
        }
        null -> Unit
    }
}

/** Accepts Pashto, Arabic and Latin digits alike. */
fun parseNumber(text: String): Double =
    text.map { if (it.isDigit()) '0' + Character.getNumericValue(it) else it }.joinToString("").toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: 0.0
