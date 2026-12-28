package app.hod.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.hod.R
import app.hod.domain.Hue
import app.hod.ui.glass.CardShape
import app.hod.ui.glass.rim
import app.hod.ui.glass.smooth
import app.hod.ui.glass.tap
import app.hod.ui.theme.Hod
import app.hod.ui.theme.Txt
import app.hod.ui.theme.Type
import app.hod.ui.theme.brush
import app.hod.ui.theme.rememberHaptics

private val Sheen = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.Transparent))

@Composable
fun BigButton(
    text: String, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null, color: Color = Hod.colors.accent,
    ink: Color = Color.White, enabled: Boolean = true, onClick: () -> Unit,
) {
    Row(
        modifier.tap(enabled, 0.97f, onClick = onClick).fillMaxWidth().heightIn(min = 54.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .background(color, CircleShape).background(Sheen, CircleShape).rim(CircleShape)
            .padding(horizontal = 22.dp, vertical = 11.dp),
        Arrangement.Center, Alignment.CenterVertically,
    ) {
        if (icon != null) Glyph(icon, 20.dp, ink, Modifier.padding(end = 0.dp))
        Txt(text, Type.head, Modifier.padding(start = if (icon != null) 9.dp else 0.dp), ink, TextAlign.Center)
    }
}

@Composable
fun SoftButton(text: String, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null, color: Color = Hod.colors.ink, onClick: () -> Unit) {
    Row(
        modifier.tap(scale = 0.97f, onClick = onClick).fillMaxWidth().heightIn(min = 52.dp).background(Hod.colors.fill, CircleShape)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        Arrangement.Center, Alignment.CenterVertically,
    ) {
        if (icon != null) Glyph(icon, 19.dp, color)
        Txt(text, Type.head, Modifier.padding(start = if (icon != null) 9.dp else 0.dp), color, TextAlign.Center)
    }
}

@Composable
fun Chip(text: String, selected: Boolean, modifier: Modifier = Modifier, color: Color = Hod.colors.accent, @DrawableRes icon: Int? = null, onClick: () -> Unit) {
    val c = Hod.colors
    val bg by animateColorAsState(if (selected) color else c.fill, label = "chip")
    Box(
        modifier.tap(scale = 0.94f, role = Role.RadioButton, onClick = onClick).heightIn(min = 38.dp).background(bg, CircleShape)
            .semantics { this.toggleableState = if (selected) ToggleableState.On else ToggleableState.Off }
            .padding(horizontal = 15.dp, vertical = 7.dp),
        Alignment.Center,
    ) {
        val ink = if (selected) Color.White else c.ink
        if (icon == null) Txt(text, Type.sub, color = ink, maxLines = 1)
        else Row(verticalAlignment = Alignment.CenterVertically) {
            Glyph(icon, 13.dp, ink.copy(alpha = 0.6f))
            Txt(text, Type.sub, Modifier.padding(start = 6.dp), ink, maxLines = 1)
        }
    }
}

/** The icon tile that stands for a habit everywhere. */
@Composable
fun IconTile(@DrawableRes icon: Int, hue: Hue, size: Dp = 40.dp, modifier: Modifier = Modifier) {
    val shape = remember(size) { smooth(size * 0.3f) }
    Box(
        modifier.size(size).background(remember(hue) { hue.brush }, shape).rim(shape),
        Alignment.Center,
    ) { Glyph(icon, size * 0.56f, Color.White) }
}

// region Grouped lists

@Composable
fun Card(modifier: Modifier = Modifier, padding: Dp = 18.dp, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth().background(Hod.colors.card, CardShape).padding(padding)) { content() }
}

/** An inset grouped list. Rows are separated by hairlines that line up with their text. */
@Composable
fun Group(header: String? = null, footer: String? = null, modifier: Modifier = Modifier, inset: Dp = 60.dp, rows: List<@Composable () -> Unit>) {
    val c = Hod.colors
    Column(modifier.fillMaxWidth()) {
        if (header != null) Txt(header, Type.sub, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp).semantics { heading() }, c.soft)
        Column(Modifier.fillMaxWidth().background(c.card, CardShape)) {
            rows.forEachIndexed { i, row ->
                if (i > 0) Box(Modifier.fillMaxWidth().padding(start = inset, end = 16.dp).height(0.7.dp).background(c.line))
                row()
            }
        }
        if (footer != null) Txt(footer, Type.note, Modifier.padding(start = 16.dp, end = 16.dp, top = 7.dp), c.soft)
    }
}

@Composable
fun Cell(
    title: String, @DrawableRes icon: Int? = null, hue: Hue? = null, subtitle: String? = null, value: String? = null,
    color: Color = Hod.colors.ink, chevron: Boolean = false, onClick: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null,
) {
    val c = Hod.colors
    Row(
        (if (onClick != null) Modifier.tap(scale = 0.985f, onClick = onClick) else Modifier)
            .fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            if (hue != null) IconTile(icon, hue, 33.dp) else Box(Modifier.size(33.dp), Alignment.Center) { Glyph(icon, 22.dp, color) }
            Box(Modifier.width(13.dp))
        }
        Column(Modifier.weight(1f)) {
            Txt(title, Type.body, color = color)
            if (subtitle != null) Txt(subtitle, Type.note, color = c.soft)
        }
        if (value != null) Txt(value, Type.call, Modifier.padding(start = 10.dp), c.soft, maxLines = 1)
        if (trailing != null) Box(Modifier.padding(start = 10.dp)) { trailing() }
        if (chevron) Glyph(if (Hod.s.rtl) R.drawable.ib_caret_left else R.drawable.ib_caret_right, 15.dp, c.faint, Modifier.padding(start = 6.dp))
    }
}

// endregion

@Composable
fun Switch(on: Boolean, label: String, onChange: (Boolean) -> Unit) {
    val c = Hod.colors
    val haptics = rememberHaptics()
    val source = remember { MutableInteractionSource() }
    val track by animateColorAsState(if (on) c.green else c.fill, label = "track")
    val x by animateDpAsState(if (on) 22.dp else 0.dp, spring(0.72f, 480f), label = "thumb")
    val s = Hod.s
    Box(
        Modifier.size(64.dp, 30.dp).background(track, CircleShape)
            .clickable(source, null, role = Role.Switch) { haptics.tap(); onChange(!on) }
            .semantics { contentDescription = label; stateDescription = if (on) s.on else s.off; toggleableState = if (on) ToggleableState.On else ToggleableState.Off }
            .padding(2.5.dp),
    ) {
        Box(Modifier.offset(x = x).size(37.dp, 25.dp).shadow(3.dp, CircleShape).background(Color.White, CircleShape))
    }
}

@Composable
fun GlassSlider(value: Float, label: String, modifier: Modifier = Modifier, onDone: () -> Unit = {}, onChange: (Float) -> Unit) {
    val c = Hod.colors
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val change by rememberUpdatedState(onChange)
    val done by rememberUpdatedState(onDone)
    var held by remember { mutableStateOf(false) }
    val grow by animateFloatAsState(if (held) 1.22f else 1f, spring(0.55f, 460f), label = "grow")
    BoxWithConstraints(
        modifier.fillMaxWidth().height(36.dp)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
                setProgress { change(it.coerceIn(0f, 1f)); done(); true }
            }
            .pointerInput(rtl) {
                fun at(x: Float) = (x / size.width).coerceIn(0f, 1f).let { if (rtl) 1 - it else it }
                detectTapGestures { change(at(it.x)); done() }
            }
            .pointerInput(rtl) {
                fun at(x: Float) = (x / size.width).coerceIn(0f, 1f).let { if (rtl) 1 - it else it }
                detectHorizontalDragGestures(
                    onDragStart = { held = true }, onDragEnd = { held = false; done() }, onDragCancel = { held = false; done() },
                ) { p, _ -> p.consume(); change(at(p.position.x)) }
            },
        Alignment.CenterStart,
    ) {
        val room = maxWidth - 38.dp
        Box(Modifier.fillMaxWidth().height(6.dp).background(c.fill, CircleShape))
        Box(Modifier.width(room * value + 19.dp).height(6.dp).background(c.accent, CircleShape))
        Box(
            Modifier.offset(x = room * value).graphicsLayer { scaleX = grow; scaleY = grow }.size(38.dp, 25.dp)
                .shadow(4.dp, CircleShape).background(Color.White.copy(alpha = if (held) 0.86f else 1f), CircleShape)
                .border(0.6.dp, Color.Black.copy(alpha = 0.06f), CircleShape),
        )
    }
}

@Composable
fun Segments(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val c = Hod.colors
    val haptics = rememberHaptics()
    val at by animateFloatAsState(selected.toFloat(), spring(0.78f, 420f), label = "segment")
    BoxWithConstraints(modifier.fillMaxWidth().height(40.dp).background(c.fill, CircleShape).padding(3.dp)) {
        val cell = maxWidth / options.size
        Box(
            Modifier.offset(x = cell * at).width(cell).fillMaxHeight().shadow(2.dp, CircleShape)
                .background(if (c.dark) Color(0xFF5B5B62) else Color.White, CircleShape),
        )
        Row {
            options.forEachIndexed { i, o ->
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        .clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) { haptics.tap(); onSelect(i) }
                        .semantics { role = Role.Tab; toggleableState = if (i == selected) ToggleableState.On else ToggleableState.Off },
                    Alignment.Center,
                ) { Txt(o, Type.sub, color = if (i == selected) c.ink else c.soft, maxLines = 1) }
            }
        }
    }
}

@Composable
fun Field(
    value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier, number: Boolean = false,
    lines: Int = 1, align: TextAlign = TextAlign.Start,
) {
    val c = Hod.colors
    BasicTextField(
        value, onChange, modifier.fillMaxWidth(), textStyle = Type.body.copy(color = c.ink, textAlign = align),
        singleLine = lines == 1, minLines = lines, maxLines = if (lines == 1) 1 else 6, cursorBrush = SolidColor(c.accent),
        keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default,
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Txt(hint, Type.body, Modifier.fillMaxWidth(), c.faint, align)
                inner()
            }
        },
    )
}

@Composable
fun Stepper(value: Int, range: IntRange, label: String, onChange: (Int) -> Unit) {
    val c = Hod.colors
    val s = Hod.s
    Row(Modifier.background(c.fill, CircleShape).semantics { stateDescription = s.num(value); contentDescription = label }, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.tap(value > range.first) { onChange(value - 1) }.size(44.dp, 36.dp), Alignment.Center) { Glyph(R.drawable.ib_minus, 15.dp, if (value > range.first) c.ink else c.faint, label = "−") }
        Txt(s.num(value), Type.head, Modifier.width(34.dp), align = TextAlign.Center)
        Box(Modifier.tap(value < range.last) { onChange(value + 1) }.size(44.dp, 36.dp), Alignment.Center) { Glyph(R.drawable.ib_plus, 15.dp, if (value < range.last) c.ink else c.faint, label = "+") }
    }
}

