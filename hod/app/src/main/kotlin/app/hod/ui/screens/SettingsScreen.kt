package app.hod.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hod.BuildConfig
import app.hod.R
import app.hod.core.habitIcon
import app.hod.data.Backup
import app.hod.data.Lang
import app.hod.data.Settings
import app.hod.data.ThemeMode
import app.hod.domain.HabitState
import app.hod.domain.Palette
import app.hod.ui.AppModel
import app.hod.ui.components.Cell
import app.hod.ui.components.Field
import app.hod.ui.components.Gap
import app.hod.ui.components.GlassSlider
import app.hod.ui.components.Group
import app.hod.ui.components.IconTile
import app.hod.ui.components.Page
import app.hod.ui.components.Segments
import app.hod.ui.components.Stepper
import app.hod.ui.components.Switch
import app.hod.ui.components.block
import app.hod.ui.theme.Hod
import app.hod.ui.theme.Txt
import app.hod.ui.theme.Type
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(model: AppModel, settings: Settings, archived: List<HabitState>, problems: Int, bottom: Dp, open: (String) -> Unit) {
    val s = Hod.s
    val c = Hod.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var time by remember { mutableStateOf<Int?>(null) }
    var evening by remember { mutableStateOf(false) }
    var coach by remember { mutableStateOf(false) }
    var incoming by remember { mutableStateOf<Backup?>(null) }
    fun say(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch { if (model.export(uri)) say(s.exported) else say(s.importFailed) }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { model.readBackup(uri)?.let { incoming = it } ?: say(s.importFailed) }
    }

    Page(s.settings, bottom = bottom, glow = Triple(Color(0xFF708196), Color(0xFF7C6CFF), Color(0xFF708196))) {
        block("name") {
            Group(rows = listOf(
                {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconTile(R.drawable.ic_user, Palette.hue(0), 46.dp)
                        Field(settings.name, { v -> model.update { it.copy(name = v.take(24)) } }, s.yourName, Modifier.padding(start = 14.dp))
                    }
                },
                {
                    Cell(
                        s.always, if (problems == 0) R.drawable.ic_shield_check else R.drawable.ic_battery_warning, Palette.hue(if (problems == 0) 4 else 6),
                        subtitle = if (problems == 0) s.alwaysOk else s.alwaysFix(problems), chevron = true, onClick = { open("always") },
                    )
                },
            ))
        }
        block("look", top = 22.dp) {
            Group(s.appearance, inset = 16.dp, rows = listOf(
                { Labeled(s.theme) { Segments(listOf(s.system, s.light, s.dark), settings.theme.ordinal) { i -> model.update { it.copy(theme = ThemeMode.entries[i]) } } } },
                {
                    var level by remember(settings.glass) { mutableFloatStateOf(settings.glass) }
                    Labeled(s.glassLevel) {
                        Column {
                            GlassSlider(level, s.glassLevel, onDone = { model.update { it.copy(glass = level) } }) { level = it }
                            Row { Txt(s.glassClear, Type.note, Modifier.weight(1f), c.soft); Txt(s.glassTinted, Type.note, color = c.soft) }
                        }
                    }
                },
                { Cell(s.haptics, trailing = { Switch(settings.haptics, s.haptics) { on -> model.update { it.copy(haptics = on) } } }) },
            ))
        }
        block("lang", top = 22.dp) {
            Group(s.language, inset = 16.dp, rows = buildList {
                add { Labeled(null) { Segments(listOf("پښتو", "English"), settings.lang.ordinal) { i -> model.update { it.copy(lang = Lang.entries[i], shamsi = i == 0) } } } }
                if (settings.lang == Lang.PS) add { Cell(s.digits, trailing = { Switch(settings.localDigits, s.digits) { on -> model.update { it.copy(localDigits = on) } } }) }
                add { Cell(s.shamsiCalendar, trailing = { Switch(settings.shamsi, s.shamsiCalendar) { on -> model.update { it.copy(shamsi = on) } } }) }
                add {
                    Cell(s.currency, trailing = {
                        Box(Modifier.width(80.dp)) { Field(settings.currency, { v -> model.update { it.copy(currency = v.take(5)) } }, "؋", align = TextAlign.End) }
                    })
                }
            })
        }
        block("messages", top = 22.dp) {
            Group(s.messages, rows = buildList {
                add { Cell(s.courageMessages, R.drawable.ic_quotes, Palette.hue(9), trailing = { Switch(settings.courage, s.courageMessages) { on -> model.update { it.copy(courage = on) } } }) }
                if (settings.courage) {
                    settings.courageTimes.forEach { m -> add { Cell(s.clock(m), chevron = true, icon = R.drawable.ic_clock, color = c.ink, onClick = { time = m }) } }
                    if (settings.courageTimes.size < 6) add { Cell(s.addReminder, R.drawable.ib_plus, color = c.accent, onClick = { time = -1 }) }
                }
                add {
                    Cell(s.eveningCheck, R.drawable.ic_moon_stars, Palette.hue(1), s.eveningCheckD, trailing = { Switch(settings.evening, s.eveningCheck) { on -> model.update { it.copy(evening = on) } } })
                }
                if (settings.evening) add { Cell(s.clock(settings.eveningAt), R.drawable.ic_clock, chevron = true, onClick = { evening = true }) }
                add {
                    Cell(s.coach, R.drawable.ic_mountains, Palette.hue(5), s.coachD, trailing = { Switch(settings.coach, s.coach) { on -> model.update { it.copy(coach = on) } } })
                }
                if (settings.coach) add { Cell(s.clock(settings.coachAt), R.drawable.ic_clock, chevron = true, onClick = { coach = true }) }
                add {
                    Cell(s.quoteEvery, R.drawable.ic_squares_four, Palette.hue(3), s.everyHours(settings.quoteHours), trailing = {
                        val steps = listOf(1, 2, 3, 4, 6, 8, 12, 24)
                        Stepper(settings.quoteHours, steps.first()..steps.last(), s.quoteEvery) { v ->
                            val i = steps.indexOf(settings.quoteHours).coerceAtLeast(0)
                            val next = steps.getOrElse(if (v > settings.quoteHours) i + 1 else i - 1) { settings.quoteHours }
                            model.update { it.copy(quoteHours = next) }
                        }
                    })
                }
            })
        }
        if (archived.isNotEmpty()) {
            block("archived", top = 22.dp) {
                Group(s.archived, rows = archived.map { x ->
                    { Cell(x.habit.name, habitIcon(x.habit.icon), Palette.hue(x.habit.color), s.days(x.days), chevron = true, onClick = { open("habit/${x.habit.id}") }) }
                })
            }
        }
        block("data", top = 22.dp) {
            Group(s.data, footer = s.privacy, rows = listOf(
                { Cell(s.exportData, R.drawable.ic_upload_simple, Palette.hue(2), chevron = true, onClick = { export.launch("hod-${LocalDate.now()}.json") }) },
                { Cell(s.importData, R.drawable.ic_download_simple, Palette.hue(4), chevron = true, onClick = { import.launch(arrayOf("application/json", "text/*", "application/octet-stream")) }) },
            ))
        }
        block("about", top = 26.dp) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                IconTile(R.drawable.ic_mountains, Palette.hue(0), 58.dp)
                Gap(8.dp)
                Txt(s.app, Type.title2)
                Txt(s.tagline, Type.sub, color = c.soft)
                Txt("${s.version} ${s.num(BuildConfig.VERSION_NAME)}", Type.note, color = c.faint)
            }
        }
    }

    time?.let { m ->
        TimeSheet(
            s.courageTimes, if (m < 0) 12 * 60 else m, { time = null },
            onRemove = if (m >= 0 && settings.courageTimes.size > 1) ({ model.update { it.copy(courageTimes = it.courageTimes - m) } }) else null,
        ) { v -> model.update { it.copy(courageTimes = (it.courageTimes - m + v).distinct().sorted()) } }
    }
    if (evening) TimeSheet(s.eveningCheck, settings.eveningAt, { evening = false }) { v -> model.update { it.copy(eveningAt = v) } }
    if (coach) TimeSheet(s.coach, settings.coachAt, { coach = false }) { v -> model.update { it.copy(coachAt = v) } }
    incoming?.let { b -> ConfirmSheet(s.importTitle, s.importBody, s.restore, { incoming = null }) { model.restore(b); say(s.imported) } }
}

@Composable
private fun Labeled(label: String?, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp)) {
        if (label != null) { Txt(label, Type.body); Gap(9.dp) }
        content()
    }
}
