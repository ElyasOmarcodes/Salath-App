package app.hod.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.hod.domain.Shamsi
import app.hod.ui.theme.Hod
import app.hod.ui.theme.LocalSettings
import app.hod.ui.theme.Txt
import app.hod.ui.theme.Type
import app.hod.ui.theme.rememberHaptics
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop

private val RowHeight = 42.dp
private const val ROWS = 5

/** One drum of an iOS-style picker. */
@Composable
fun Wheel(items: List<String>, selected: Int, label: String, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val state = rememberLazyListState(selected.coerceIn(items.indices))
    val haptics = rememberHaptics()
    val pick by rememberUpdatedState(onSelect)
    val centre by remember {
        derivedStateOf {
            val info = state.layoutInfo
            val middle = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - middle) }?.index ?: selected
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { centre }.distinctUntilChanged().drop(1).collect {
            haptics.tick()
            pick(it)
        }
    }
    // Follow changes that did not come from the finger, such as a shorter month.
    LaunchedEffect(selected, items.size) {
        val to = selected.coerceIn(items.indices)
        if (!state.isScrollInProgress && centre != to) state.scrollToItem(to)
    }
    LazyColumn(
        modifier.height(RowHeight * ROWS).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .semantics {
                contentDescription = label
                stateDescription = items.getOrElse(selected) { "" }
                setProgress { pick(it.roundToInt().coerceIn(items.indices)); true }
            },
        state, contentPadding = PaddingValues(vertical = RowHeight * (ROWS / 2)),
        flingBehavior = rememberSnapFlingBehavior(state), overscrollEffect = null,
    ) {
        items(items.size) { i ->
            Box(
                Modifier.fillMaxWidth().height(RowHeight).graphicsLayer {
                    val info = state.layoutInfo
                    val item = info.visibleItemsInfo.firstOrNull { it.index == i } ?: return@graphicsLayer
                    val middle = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                    val away = ((item.offset + item.size / 2f - middle) / item.size).coerceIn(-3f, 3f)
                    rotationX = away * -22f
                    val k = 1f - abs(away) * 0.075f
                    scaleX = k
                    scaleY = k
                    alpha = (1f - abs(away) * 0.36f).coerceIn(0f, 1f)
                },
                Alignment.Center,
            ) { Txt(items[i], Type.title2, align = TextAlign.Center, maxLines = 1) }
        }
    }
}

@Composable
fun WheelRow(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth(), Alignment.Center) {
        Box(Modifier.fillMaxWidth().height(RowHeight).clip(CircleShape).background(Hod.colors.fill))
        content()
    }
}

/** Hours and minutes, always written left to right as clocks are. */
@Composable
fun TimeWheel(minute: Int, onChange: (Int) -> Unit) {
    val s = Hod.s
    var now by remember { mutableIntStateOf(minute) }
    val hours = remember(s) { List(24) { s.num("%02d".format(java.util.Locale.ROOT, it)) } }
    val minutes = remember(s) { List(60) { s.num("%02d".format(java.util.Locale.ROOT, it)) } }
    WheelRow {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
            Row(Modifier.padding(horizontal = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                Wheel(hours, now / 60, s.startTime, Modifier.weight(1f)) { now = it * 60 + now % 60; onChange(now) }
                Txt(":", Type.title2)
                Wheel(minutes, now % 60, s.startTime, Modifier.weight(1f)) { now = now / 60 * 60 + it; onChange(now) }
            }
        }
    }
}

/** Day, month and year in whichever calendar the user reads, never past [last]. */
@Composable
fun DateWheel(day: Long, last: Long, onChange: (Long) -> Unit) {
    val s = Hod.s
    val shamsi = LocalSettings.current.shamsi
    fun parts(d: Long): Triple<Int, Int, Int> =
        if (shamsi) Shamsi.fromEpochDay(d).let { Triple(it.year, it.month, it.day) } else LocalDate.ofEpochDay(d).let { Triple(it.year, it.monthValue, it.dayOfMonth) }
    fun length(y: Int, m: Int) = if (shamsi) Shamsi.monthLength(y, m) else LocalDate.of(y, m, 1).lengthOfMonth()
    fun build(y: Int, m: Int, d: Int): Long {
        val safe = d.coerceAtMost(length(y, m))
        return if (shamsi) Shamsi.toEpochDay(y, m, safe) else LocalDate.of(y, m, safe).toEpochDay()
    }

    val (y, m, d) = parts(day)
    val lastYear = parts(last).first
    val years = remember(lastYear) { (lastYear - 30..lastYear).toList() }
    val months = remember(s, y) { List(12) { s.date(build(y, it + 1, 1), year = false).substringAfter(' ') } }
    val days = remember(s, y, m) { List(length(y, m)) { s.num(it + 1) } }
    fun set(y: Int, m: Int, d: Int) = onChange(build(y, m, d).coerceAtMost(last))
    WheelRow {
        Row(Modifier.padding(horizontal = 14.dp)) {
            Wheel(days, d - 1, s.startDate, Modifier.weight(1f)) { set(y, m, it + 1) }
            Wheel(months, m - 1, s.startDate, Modifier.weight(1.7f)) { set(y, it + 1, d) }
            Wheel(years.map { s.num(it) }, years.indexOf(y).coerceAtLeast(0), s.startDate, Modifier.weight(1.2f)) { set(years[it], m, d) }
        }
    }
}
