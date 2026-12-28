package app.hod.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.hod.R
import app.hod.domain.HabitState
import app.hod.domain.Mood
import app.hod.domain.Palette
import app.hod.domain.Quotes
import app.hod.domain.epochDay
import app.hod.ui.components.BigButton
import app.hod.ui.components.Chip
import app.hod.ui.components.DateWheel
import app.hod.ui.components.Gap
import app.hod.ui.components.IconTile
import app.hod.ui.components.Sheet
import app.hod.ui.components.SoftButton
import app.hod.ui.components.TimeWheel
import app.hod.ui.components.Wheel
import app.hod.ui.components.WheelRow
import app.hod.ui.theme.Hod
import app.hod.ui.theme.Txt
import app.hod.ui.theme.Type
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SlipSheet(x: HabitState, onClose: () -> Unit, onSlip: (at: Long, trigger: String) -> Unit) {
    val s = Hod.s
    val c = Hod.colors
    var trigger by remember { mutableStateOf("") }
    val quote = remember { Quotes.from(Mood.SLIP, System.currentTimeMillis() / 60_000) }
    Sheet(s.islipped, onClose) { dismiss ->
        Box(Modifier.fillMaxWidth(), Alignment.Center) { IconTile(R.drawable.ic_hand_heart, Palette.hue(x.habit.color), 68.dp) }
        Gap(12.dp)
        Txt(s.slipTitle, Type.title, Modifier.fillMaxWidth(), align = TextAlign.Center)
        Gap(4.dp)
        Txt(s.slipBody(x.days), Type.call, Modifier.fillMaxWidth(), c.soft, TextAlign.Center)
        Gap(18.dp)
        Txt(s.whatHappened, Type.sub, Modifier.padding(horizontal = 6.dp), c.soft)
        Gap(8.dp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            s.triggers.forEach { t -> Chip(t, trigger == t) { trigger = if (trigger == t) "" else t } }
        }
        Gap(18.dp)
        Txt("«${s.quote(quote)}»", Type.head, Modifier.fillMaxWidth(), align = TextAlign.Center)
        Gap(18.dp)
        BigButton(s.restart, icon = R.drawable.ib_arrow_counter_clockwise) { dismiss { onSlip(System.currentTimeMillis(), trigger) } }
        Gap(10.dp)
        SoftButton(s.keepGoing) { dismiss {} }
    }
}

@Composable
fun ConfirmSheet(title: String, body: String, action: String, onClose: () -> Unit, danger: Boolean = true, onConfirm: () -> Unit) {
    val c = Hod.colors
    Sheet(title, onClose) { dismiss ->
        Txt(body, Type.call, Modifier.fillMaxWidth().padding(horizontal = 12.dp), c.soft, TextAlign.Center)
        Gap(20.dp)
        BigButton(action, color = if (danger) c.red else c.accent) { dismiss(onConfirm) }
        Gap(10.dp)
        SoftButton(Hod.s.cancel) { dismiss {} }
    }
}

@Composable
fun GoalSheet(goal: Int, onClose: () -> Unit, from: Int = 1, onPick: (Int) -> Unit) {
    val s = Hod.s
    // A goal that is already behind is no goal, so the wheel may start later than one.
    val options = remember(s, from) { (from..maxOf(from, 1) + 1094).toList() }
    val labels = remember(options) { options.map { s.days(it) } }
    var days by remember { mutableIntStateOf(goal.coerceIn(options.first(), options.last())) }
    Sheet(s.howLong, onClose, { onPick(days) }) {
        WheelRow { Wheel(labels, days - from, s.howLong, Modifier.fillMaxWidth()) { days = options[it] } }
        Gap(10.dp)
        Txt(s.goalHint, Type.note, Modifier.fillMaxWidth().padding(horizontal = 12.dp), Hod.colors.soft, TextAlign.Center)
    }
}

@Composable
fun TimeSheet(title: String, minute: Int, onClose: () -> Unit, onRemove: (() -> Unit)? = null, onPick: (Int) -> Unit) {
    var now by remember { mutableIntStateOf(minute) }
    Sheet(title, onClose, { onPick(now) }) { dismiss ->
        TimeWheel(minute) { now = it }
        if (onRemove != null) {
            Gap(14.dp)
            SoftButton(Hod.s.delete, icon = R.drawable.ib_trash, color = Hod.colors.red) { dismiss(onRemove) }
        }
    }
}

@Composable
fun DateSheet(title: String, at: Long, onClose: () -> Unit, onPick: (Long) -> Unit) {
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now().toEpochDay() }
    var day by remember { mutableStateOf(epochDay(at, zone)) }
    Sheet(title, onClose, {
        val time = Instant.ofEpochMilli(at).atZone(zone).toLocalTime()
        onPick(LocalDate.ofEpochDay(day).atTime(time).atZone(zone).toInstant().toEpochMilli().coerceAtMost(System.currentTimeMillis()))
    }) { DateWheel(day, today) { day = it } }
}
