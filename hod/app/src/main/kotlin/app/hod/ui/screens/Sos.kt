package app.hod.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.hod.R
import app.hod.core.habitIcon
import app.hod.domain.HabitState
import app.hod.domain.Mood
import app.hod.domain.Palette
import app.hod.domain.Quotes
import app.hod.ui.components.BigButton
import app.hod.ui.components.Confetti
import app.hod.ui.components.Gap
import app.hod.ui.components.Glyph
import app.hod.ui.components.IconTile
import app.hod.ui.glass.paneOnColor
import app.hod.ui.glass.tap
import app.hod.ui.theme.Hod
import app.hod.ui.theme.LocalInk
import app.hod.ui.theme.Txt
import app.hod.ui.theme.Type
import app.hod.ui.theme.WhiteSystemBars
import app.hod.ui.theme.rememberHaptics
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

/** Slow breathing through a craving: in for 4, hold for 4, out for 6, until the wave has passed. */
@Composable
fun SosScreen(quits: List<HabitState>, start: HabitState?, onWin: (Long) -> Unit, onSlip: (Long) -> Unit, onClose: () -> Unit) {
    val s = Hod.s
    val view = LocalView.current
    WhiteSystemBars()
    var chosen by remember { mutableStateOf(start?.habit?.id ?: quits.singleOrNull()?.habit?.id) }
    var won by remember { mutableStateOf(false) }
    val x = quits.firstOrNull { it.habit.id == chosen } ?: start
    val hue = Palette.hue(x?.habit?.color ?: 0)
    val white = Color.White

    DisposableEffect(Unit) {
        val window = (view.context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    CompositionLocalProvider(LocalInk provides white) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0B0A1E), deepen(Color(hue.bottom)), Color(0xFF07060F)))), Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.tap(scale = 0.9f, onClick = onClose).size(44.dp).paneOnColor(strength = 0.14f).semantics { contentDescription = s.close }, Alignment.Center) { Glyph(R.drawable.ib_x, 18.dp, white) }
                    Txt(x?.habit?.name.orEmpty(), Type.head, Modifier.weight(1f).padding(horizontal = 12.dp), white.copy(alpha = 0.85f), TextAlign.Center, maxLines = 1)
                    Spacer(Modifier.size(44.dp))
                }
                Crossfade(if (won) 2 else if (chosen == null && quits.size > 1) 0 else 1, Modifier.weight(1f), tween(500), label = "sos") { stage ->
                    when (stage) {
                        0 -> Choose(quits) { chosen = it }
                        1 -> Breathing(x, hue.top, onWin = { x?.let { onWin(it.habit.id) }; won = true }, onSlip = x?.let { { onSlip(it.habit.id) } })
                        else -> Victory((x?.wins ?: 0).coerceAtLeast(1), onClose)
                    }
                }
            }
            if (won) Confetti(listOf(Color(0xFFFFD27A), Color(0xFF9387FF), Color(0xFF37D267), Color(0xFFFF6FA8), Color(0xFF3CC6E6)))
        }
    }
}

private fun deepen(c: Color) = Color(c.red * 0.34f, c.green * 0.34f, c.blue * 0.42f)

@Composable
private fun Choose(quits: List<HabitState>, onPick: (Long) -> Unit) {
    val s = Hod.s
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.Center, Alignment.CenterHorizontally) {
        Txt(s.pickHabit, Type.title, align = TextAlign.Center)
        Gap(20.dp)
        quits.forEach { q ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 5.dp).tap(scale = 0.97f) { onPick(q.habit.id) }.heightIn(min = 66.dp)
                    .paneOnColor(app.hod.ui.glass.smooth(24.dp), 0.12f).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconTile(habitIcon(q.habit.icon), Palette.hue(q.habit.color), 42.dp)
                Txt(q.habit.name, Type.head, Modifier.weight(1f).padding(horizontal = 14.dp), maxLines = 1)
                Txt(s.days(q.days), Type.sub, color = Color.White.copy(alpha = 0.75f))
            }
        }
    }
}

@Composable
private fun Breathing(x: HabitState?, tint: Int, onWin: () -> Unit, onSlip: (() -> Unit)?) {
    val s = Hod.s
    val haptics = rememberHaptics()
    val white = Color.White
    val breath = remember { Animatable(0f) }
    var phase by remember { mutableIntStateOf(0) }
    var cycle by remember { mutableIntStateOf((System.currentTimeMillis() / 60_000 % 7).toInt()) }
    LaunchedEffect(Unit) {
        val ease = CubicBezierEasing(0.37f, 0f, 0.40f, 1f)
        while (true) {
            phase = 0; haptics.tap()
            breath.animateTo(1f, tween(4000, easing = ease))
            phase = 1; haptics.tick()
            delay(4000)
            phase = 2; haptics.tick()
            breath.animateTo(0f, tween(6000, easing = ease))
            cycle++
        }
    }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Txt(s.sosTitle, Type.title, align = TextAlign.Center)
        Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            Orb({ breath.value }, Color(tint), Modifier.fillMaxSize())
            Crossfade(phase, animationSpec = tween(700), label = "phase") { p ->
                Txt(if (p == 0) s.breatheIn else if (p == 1) s.hold else s.breatheOut, Type.title.copy(shadow = Shadow(Color.Black.copy(alpha = 0.40f), blurRadius = 26f)), align = TextAlign.Center)
            }
        }
        AnimatedContent(cycle, transitionSpec = { fadeIn(tween(900)) togetherWith fadeOut(tween(500)) }, label = "words") { i ->
            Box(Modifier.fillMaxWidth().heightIn(min = 82.dp), Alignment.Center) {
                val why = x?.habit?.why.orEmpty()
                // Every third breath brings back the reason they gave themselves.
                Txt(if (why.isNotBlank() && i % 3 == 0) why else s.quote(Quotes.from(Mood.URGE, i.toLong())), Type.title2, color = white.copy(alpha = 0.94f), align = TextAlign.Center)
            }
        }
        Gap(14.dp)
        BigButton(s.iWon, icon = R.drawable.ic_shield_check, color = white, ink = Color(0xFF17152F)) { haptics.success(); onWin() }
        Box(Modifier.heightIn(min = 56.dp).then(if (onSlip != null) Modifier.tap(onClick = onSlip) else Modifier).padding(horizontal = 20.dp), Alignment.Center) {
            if (onSlip != null) Txt(s.islipped, Type.sub, color = white.copy(alpha = 0.62f))
        }
    }
}

/** A sphere of light that swells with the breath. */
@Composable
private fun Orb(breath: () -> Float, tint: Color, modifier: Modifier) {
    val spin by rememberInfiniteTransition(label = "spin").animateFloat(0f, 1f, infiniteRepeatable(tween(16_000, easing = LinearEasing)), label = "spin")
    Canvas(modifier) {
        val b = breath()
        val full = size.minDimension * 0.44f
        val r = full * (0.56f + 0.40f * b)
        for (i in 3 downTo 1) {
            drawCircle(tint.copy(alpha = 0.055f + 0.05f * b), r * (1f + 0.17f * i * (0.45f + 0.55f * b)))
        }
        drawCircle(Brush.radialGradient(listOf(tint.copy(alpha = 0.55f), tint.copy(alpha = 0f)), center, r * 1.65f), r * 1.65f)
        petals(r, spin, tint)
        drawCircle(
            Brush.radialGradient(
                0f to Color.White.copy(alpha = 0.10f), 0.62f to tint.copy(alpha = 0.32f), 0.90f to tint.copy(alpha = 0.55f), 1f to Color.White.copy(alpha = 0.60f),
                center = center, radius = r,
            ), r,
        )
        drawCircle(
            Brush.radialGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0f)), Offset(center.x, center.y - r * 0.66f), r * 0.55f),
            r * 0.55f, Offset(center.x, center.y - r * 0.66f), blendMode = BlendMode.Overlay,
        )
        drawCircle(Color.White.copy(alpha = 0.35f), r, style = Stroke(1.dp.toPx()))
    }
}

private fun DrawScope.petals(r: Float, spin: Float, tint: Color) {
    for (i in 0 until 5) {
        val a = (spin + i / 5f) * 2 * PI.toFloat()
        val at = Offset(center.x + cos(a) * r * 0.36f, center.y + sin(a) * r * 0.36f)
        val white = i % 2 == 0
        val color = if (white) Color.White else tint
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = if (white) 0.10f else 0.22f), Color.Transparent), at, r * 0.72f), r * 0.72f, at, blendMode = BlendMode.Plus)
    }
}

@Composable
private fun Victory(wins: Int, onClose: () -> Unit) {
    val s = Hod.s
    Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        IconTile(R.drawable.ic_shield_star, Palette.hue(4), 104.dp)
        Gap(24.dp)
        Txt(s.wonTitle, Type.large, align = TextAlign.Center)
        Gap(8.dp)
        Txt(s.wonBody(wins), Type.body, color = Color.White.copy(alpha = 0.84f), align = TextAlign.Center)
        Gap(34.dp)
        BigButton(s.goOn, color = Color.White, ink = Color(0xFF17152F), onClick = onClose)
    }
}
