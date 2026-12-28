package app.hod.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.hod.R
import app.hod.core.habitIcon
import app.hod.data.Lang
import app.hod.data.Settings
import app.hod.domain.HabitType
import app.hod.domain.Palette
import app.hod.domain.Template
import app.hod.domain.Templates
import app.hod.ui.AppModel
import app.hod.ui.components.Appear
import app.hod.ui.components.BigButton
import app.hod.ui.components.Card
import app.hod.ui.components.Field
import app.hod.ui.components.Gap
import app.hod.ui.components.Glyph
import app.hod.ui.components.GlassButton
import app.hod.ui.components.IconTile
import app.hod.ui.components.Segments
import app.hod.ui.glass.aurora
import app.hod.ui.glass.smooth
import app.hod.ui.glass.tap
import app.hod.ui.glass.vivid
import app.hod.ui.theme.Hod
import app.hod.ui.theme.Txt
import app.hod.ui.theme.Type
import app.hod.ui.theme.mark

@Composable
fun Onboarding(model: AppModel, settings: Settings) {
    val s = Hod.s
    val c = Hod.colors
    var step by rememberSaveable { mutableIntStateOf(0) }
    val picks = remember { mutableStateListOf<Template>() }
    BackHandler(step > 0) { step-- }

    fun finish() {
        val now = System.currentTimeMillis()
        model.saveAll(picks.map { t ->
            freshHabit(t.type).copy(name = s.name(t), icon = t.icon, color = t.color, goalDays = t.goal, target = t.target, unit = s.unit(t), startAt = now)
        })
        model.update { it.copy(onboarded = true, name = it.name.trim()) }
    }

    Box(Modifier.fillMaxSize().background(c.page).drawBehind { aurora(Color(0xFF7C6CFF), Color(0xFFFF9D66), Color(0xFF3DBBD9), if (c.dark) 0.9f else 0.8f) }, Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxSize().systemBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                if (step > 0) GlassButton(if (s.rtl) R.drawable.ib_caret_right else R.drawable.ib_caret_left, s.back) { step-- }
                Row(Modifier.weight(1f), Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                    repeat(4) { i -> Box(Modifier.size(if (i == step) 22.dp else 7.dp, 7.dp).background(if (i == step) c.accent else c.faint, androidx.compose.foundation.shape.CircleShape)) }
                }
                if (step > 0) Box(Modifier.size(44.dp))
            }
            AnimatedContent(
                step, Modifier.weight(1f), label = "step",
                transitionSpec = {
                    val way = (if (targetState > initialState) 1 else -1) * (if (s.rtl) -1 else 1)
                    (slideInHorizontally(spring(0.9f, 260f)) { it / 3 * way } + fadeIn(tween(260))) togetherWith (slideOutHorizontally(spring(0.9f, 260f)) { -it / 3 * way } + fadeOut(tween(160)))
                },
            ) { at ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    when (at) {
                        0 -> Welcome(settings, model)
                        1 -> Name(settings, model)
                        2 -> Pick(picks)
                        else -> Ready(settings, model)
                    }
                    Gap(20.dp)
                }
            }
            Box(Modifier.padding(horizontal = 22.dp, vertical = 14.dp)) {
                BigButton(if (step == 3) s.start else s.next, icon = if (step == 3) R.drawable.ic_mountains else null) { if (step == 3) finish() else step++ }
            }
        }
    }
}

@Composable
private fun Welcome(settings: Settings, model: AppModel) {
    val s = Hod.s
    val c = Hod.colors
    val lift by rememberInfiniteTransition(label = "float").animateFloat(0f, 1f, infiniteRepeatable(tween(5200, easing = LinearEasing)), label = "float")
    Gap(18.dp)
    val shape = smooth(38.dp)
    Box(
        Modifier.graphicsLayer { translationY = kotlin.math.sin(lift * 2 * Math.PI).toFloat() * 7.dp.toPx() }.size(126.dp).vivid(Color(0xFF9486FF), Color(0xFF3F2FD0), shape),
        Alignment.Center,
    ) { androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.ic_launcher_foreground), null, Modifier.fillMaxSize().graphicsLayer { scaleX = 1.42f; scaleY = 1.42f }) }
    Gap(22.dp)
    Txt("${s.ob1Title}، ${s.app}".let { if (s.rtl) "${s.app} ته ${s.ob1Title}" else "${s.ob1Title} to ${s.app}" }, Type.large, align = TextAlign.Center)
    Gap(6.dp)
    Txt(s.ob1Body, Type.call, color = c.soft, align = TextAlign.Center)
    Gap(24.dp)
    Card {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            listOf(
                Triple(R.drawable.ic_clock_countdown, 0, s.ob1a to s.ob1aD), Triple(R.drawable.ic_fire, 6, s.ob1b to s.ob1bD), Triple(R.drawable.ic_squares_four, 3, s.ob1c to s.ob1cD),
            ).forEachIndexed { i, (icon, hue, text) ->
                Appear(i + 1) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(icon, Palette.hue(hue), 44.dp)
                        Column(Modifier.padding(start = 15.dp)) { Txt(text.first, Type.head); Txt(text.second, Type.sub, color = c.soft) }
                    }
                }
            }
        }
    }
    Gap(18.dp)
    Segments(listOf("پښتو", "English"), settings.lang.ordinal, Modifier.widthIn(max = 260.dp)) { i -> model.update { it.copy(lang = Lang.entries[i], shamsi = i == 0) } }
}

@Composable
private fun Name(settings: Settings, model: AppModel) {
    val s = Hod.s
    Gap(48.dp)
    IconTile(R.drawable.ic_hand_waving, Palette.hue(5), 84.dp)
    Gap(20.dp)
    Txt(s.obNameTitle, Type.large, align = TextAlign.Center)
    Gap(6.dp)
    Txt(s.obNameBody, Type.call, color = Hod.colors.soft, align = TextAlign.Center)
    Gap(26.dp)
    Card { Field(settings.name, { v -> model.update { it.copy(name = v.take(24)) } }, s.yourName, align = TextAlign.Center) }
}

@Composable
private fun Pick(picks: MutableList<Template>) {
    val s = Hod.s
    val c = Hod.colors
    var type by remember { mutableStateOf(HabitType.QUIT) }
    Gap(8.dp)
    Txt(s.obPickTitle, Type.large, align = TextAlign.Center)
    Gap(4.dp)
    Txt(s.obPickBody, Type.call, color = c.soft, align = TextAlign.Center)
    Gap(16.dp)
    Segments(listOf(s.quitType, s.buildType), type.ordinal) { type = HabitType.entries[it] }
    Gap(14.dp)
    // The last template of each kind is a blank one, which makes sense only in the editor.
    Templates.all.filter { it.type == type }.dropLast(1).chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), Arrangement.spacedBy(10.dp)) {
            row.forEach { t ->
                val on = t in picks
                val shape = smooth(24.dp)
                val hue = Palette.hue(t.color)
                Row(
                    Modifier.weight(1f).tap(scale = 0.95f) { if (on) picks.remove(t) else picks.add(t) }
                        .semantics { toggleableState = if (on) ToggleableState.On else ToggleableState.Off }
                        .height(76.dp).clip(shape).background(c.card)
                        .then(if (on) Modifier.border(2.dp, hue.mark(c.dark), shape) else Modifier).padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconTile(habitIcon(t.icon), hue, 38.dp)
                    Txt(s.name(t), Type.sub, Modifier.weight(1f).padding(horizontal = 9.dp), maxLines = 2)
                    if (on) Glyph(R.drawable.ic_check_circle, 19.dp, hue.mark(c.dark))
                }
            }
            if (row.size == 1) Box(Modifier.weight(1f))
        }
    }
}

@Composable
private fun Ready(settings: Settings, model: AppModel) {
    val s = Hod.s
    val health = rememberHealth()
    Gap(20.dp)
    IconTile(R.drawable.ic_shield_check, Palette.hue(4), 84.dp)
    Gap(18.dp)
    Txt(s.obReadyTitle, Type.large, align = TextAlign.Center)
    Gap(6.dp)
    Txt(s.alwaysIntro, Type.sub, color = Hod.colors.soft, align = TextAlign.Center)
    Gap(20.dp)
    AlwaysChecks(health, settings, model)
}
