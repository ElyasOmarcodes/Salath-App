package app.hod.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hod.HodApp
import app.hod.R
import app.hod.data.Settings
import app.hod.domain.DAY_MS
import app.hod.domain.HabitState
import app.hod.domain.Palette
import app.hod.ui.components.Bar
import app.hod.ui.components.Card
import app.hod.ui.components.Cell
import app.hod.ui.components.Chip
import app.hod.ui.components.Gap
import app.hod.ui.components.Glyph
import app.hod.ui.components.Group
import app.hod.ui.components.Page
import app.hod.ui.components.block
import app.hod.ui.components.rememberSeconds
import app.hod.ui.glass.CardShape
import app.hod.ui.glass.tap
import app.hod.ui.theme.Hod
import app.hod.ui.theme.Txt
import app.hod.ui.theme.Type
import app.hod.widget.Clock
import app.hod.widget.Painted
import app.hod.widget.Side
import app.hod.widget.WidgetConfig
import app.hod.widget.WidgetKind
import app.hod.widget.WidgetPainter
import app.hod.widget.WidgetStyle
import app.hod.widget.Widgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun WidgetGallery(states: List<HabitState>, settings: Settings, problems: Int, bottom: Dp, open: (String) -> Unit) {
    val s = Hod.s
    val context = LocalContext.current
    var habitId by rememberSaveable { mutableLongStateOf(0L) }
    var style by rememberSaveable { mutableStateOf<WidgetStyle?>(null) }
    val best = bestDays(states)

    Page(s.widgets, bottom = bottom, glow = Triple(Color(0xFF3D9BFF), Color(0xFFC46BFF), Color(0xFF22BFA6))) {
        block("always") {
            Group(rows = listOf {
                Cell(
                    s.always, if (problems == 0) R.drawable.ic_shield_check else R.drawable.ic_battery_warning, Palette.hue(if (problems == 0) 4 else 6),
                    subtitle = if (problems == 0) s.alwaysOk else s.alwaysFix(problems), chevron = true, onClick = { open("always") },
                )
            })
        }
        block("options", top = 14.dp) { WidgetOptions(states, habitId, style, best, { habitId = it }) { style = it } }
        block("hint", top = 10.dp) {
            Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Glyph(R.drawable.ic_sparkle, 15.dp, Hod.colors.accent)
                Txt(s.widgetSizes, Type.note, Modifier.padding(start = 8.dp), Hod.colors.soft)
            }
        }
        WidgetKind.entries.forEach { kind ->
            block(kind.name, top = 16.dp) {
                Card(padding = 0.dp) {
                    Column {
                        WidgetStage(kind, WidgetConfig(habitId, style), states, settings)
                        Row(Modifier.padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Txt(kind.title(s), Type.head)
                                Txt("${kind.about(s)} • ${s.num(kind.wCells)}×${s.num(kind.hCells)}", Type.note, color = Hod.colors.soft)
                            }
                            Box(
                                Modifier.padding(start = 10.dp).tap(scale = 0.92f, label = s.addToHome) {
                                    val locked = style?.reward?.takeIf { it.days > best }
                                    if (locked != null) Toast.makeText(context, s.rewardLocked(locked), Toast.LENGTH_LONG).show()
                                    else if (!Widgets.pin(context, kind, WidgetConfig(habitId, style), Widgets.data(states, settings, System.currentTimeMillis()))) Toast.makeText(context, s.pinUnsupported, Toast.LENGTH_LONG).show()
                                }.size(44.dp).background(Hod.colors.accent, CircleShape), Alignment.Center,
                            ) { Glyph(R.drawable.ib_plus, 19.dp, Color.White, label = s.addToHome) }
                        }
                    }
                }
            }
        }
    }
}

/** The most days any habit ever had. It opens looks, and they stay open whatever happens after. */
@Composable
fun bestDays(states: List<HabitState>): Int {
    val prefs = HodApp.of(LocalContext.current).prefs
    return remember(states) { maxOf(prefs.topDays, states.maxOfOrNull { it.reached } ?: 0) }
}

/** Which habit and which look; shared by the gallery and the launcher's own configuration screen. */
@Composable
fun WidgetOptions(states: List<HabitState>, habitId: Long, style: WidgetStyle?, best: Int, onHabit: (Long) -> Unit, onStyle: (WidgetStyle?) -> Unit) {
    val s = Hod.s
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        if (states.isNotEmpty()) {
            val chosen = states.firstOrNull { it.habit.id == habitId }?.habit?.id ?: states.firstOrNull { it.isQuit }?.habit?.id ?: states.first().habit.id
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                states.forEach { x -> Chip(x.habit.name, chosen == x.habit.id, color = Color(Palette.hue(x.habit.color).bottom)) { onHabit(x.habit.id) } }
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            val all = listOf(null to s.auto, WidgetStyle.VIVID to s.vivid, WidgetStyle.GLASS to s.clear, WidgetStyle.LIGHT to s.light, WidgetStyle.DARK to s.dark)
            all.forEach { (k, name) -> Chip(name, style == k) { onStyle(k) } }
            WidgetStyle.entries.forEach { k -> k.reward?.let { r -> Chip(s.reward(r), style == k, icon = if (r.days > best) R.drawable.ic_lock else null) { onStyle(k) } } }
        }
        // A look that is not earned yet may be tried on, with the way to it underneath.
        style?.reward?.takeIf { it.days > best }?.let { r ->
            Column(Modifier.fillMaxWidth().background(Hod.colors.card, CardShape).padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Glyph(R.drawable.ic_lock, 16.dp, Hod.colors.orange)
                    Txt(s.rewardLocked(r), Type.sub, Modifier.weight(1f).padding(horizontal = 9.dp))
                    Txt("\u2066${s.num(best)} / ${s.num(r.days)}\u2069", Type.sub, color = Hod.colors.soft)
                }
                Gap(9.dp)
                Bar(best / r.days.toFloat(), Hod.colors.orange, Hod.colors.fill, height = 6.dp)
            }
        }
    }
}

/** The real painter's output on a piece of wallpaper, seconds and all. */
@Composable
fun WidgetStage(kind: WidgetKind, config: WidgetConfig, states: List<HabitState>, settings: Settings) {
    Box(Modifier.fillMaxWidth().clip(CardShape).drawBehind { wallpaper(kind.ordinal) }.padding(vertical = 26.dp, horizontal = 16.dp), Alignment.Center) {
        val context = LocalContext.current
        val density = LocalDensity.current.density
        val dark = Hod.colors.dark
        val s = Hod.s
        val data = remember(states, settings) { Widgets.data(states, settings, states.firstOrNull()?.now ?: 0L) }
        val painted by produceState<Painted?>(null, kind, config, data, dark) {
            value = withContext(Dispatchers.Default) { WidgetPainter.paint(context, kind, config, data, kind.previewW.toFloat(), kind.previewH.toFloat(), density, 24f, dark) }
        }
        Box(Modifier.widthIn(max = kind.previewW.dp).aspectRatio(kind.previewW / kind.previewH.toFloat()).semantics { contentDescription = kind.title(s) }) {
            painted?.let { p ->
                Image(remember(p) { p.bitmap.asImageBitmap() }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                p.clock?.let { Seconds(it, data.habit(config.habitId)?.habit?.startAt ?: 0L, kind.previewW.toFloat()) }
            }
        }
    }
}

/** The running seconds over the picture, where the launcher would put them. */
@Composable
private fun Seconds(clock: Clock, startAt: Long, width: Float) {
    val s = Hod.s
    val now = rememberSeconds()
    val measurer = rememberTextMeasurer(1)
    val font = Type.head.fontFamily
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        val k = size.width / width
        val text = s.hms((now.value - startAt).coerceAtLeast(0) % DAY_MS / 1000)
        val style = TextStyle(Color(clock.color), (clock.size * k).toSp(), FontWeight(500), fontFamily = font)
        val line = measurer.measure(text, style, softWrap = false, maxLines = 1)
        val x = when (clock.side) {
            Side.LEFT -> clock.rect.left * k
            Side.RIGHT -> clock.rect.right * k - line.size.width
            Side.CENTER -> clock.rect.centerX() * k - line.size.width / 2f
        }
        drawText(line, topLeft = Offset(x, clock.rect.centerY() * k - line.size.height / 2f))
    }
}

/** Dusk over soft hills, a different hour for every widget. */
private fun DrawScope.wallpaper(seed: Int) {
    val skies = listOf(
        0xFF5B7FD9 to 0xFFF2B8A0, 0xFF2E3A6E to 0xFFB98BC9, 0xFF3F8FA8 to 0xFFF6DDA8, 0xFF7A6BD8 to 0xFFF7C1C9,
        0xFF2F5F7F to 0xFF9ED2C6, 0xFF8A5FA8 to 0xFFFFC59A, 0xFF4A6FA5 to 0xFFD9E3F0, 0xFF22304F to 0xFF6E8FC9,
    )
    val (a, b) = skies[seed % skies.size]
    drawRect(Brush.verticalGradient(listOf(Color(a), Color(b))))
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.55f), Color.Transparent), Offset(size.width * 0.78f, size.height * 0.30f), size.width * 0.32f), size.width * 0.32f, Offset(size.width * 0.78f, size.height * 0.30f))
    for (i in 0..2) {
        val r = size.width * (0.75f + i * 0.12f)
        drawCircle(Color(a).copy(alpha = 0.25f + i * 0.13f), r, Offset(size.width * (0.12f + 0.42f * i), size.height * (0.62f + 0.12f * i) + r))
    }
}
