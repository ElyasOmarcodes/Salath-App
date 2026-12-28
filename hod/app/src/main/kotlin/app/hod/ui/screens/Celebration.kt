package app.hod.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import app.hod.R
import app.hod.domain.HabitState
import app.hod.domain.Palette
import app.hod.domain.Rank
import app.hod.domain.Reward
import app.hod.ui.components.BigButton
import app.hod.ui.components.Confetti
import app.hod.ui.components.Gap
import app.hod.ui.components.Glyph
import app.hod.ui.components.Ring
import app.hod.ui.components.SoftButton
import app.hod.ui.glass.CardShape
import app.hod.ui.glass.tap
import app.hod.ui.theme.Hod
import app.hod.ui.theme.LocalInk
import app.hod.ui.theme.Txt
import app.hod.ui.theme.Type
import app.hod.ui.theme.WhiteSystemBars
import app.hod.ui.theme.rememberHaptics
import app.hod.widget.WidgetPainter
import java.io.File

/**
 * A milestone is celebrated and the next one shown. When it is the goal itself, the
 * page goes on to ask where to go from here.
 */
@Composable
fun Celebration(x: HabitState, days: Int, others: Int, onGoal: (Int) -> Unit, onEndless: () -> Unit, onClose: () -> Unit) {
    val s = Hod.s
    val context = LocalContext.current
    WhiteSystemBars()
    val haptics = rememberHaptics()
    val hue = Palette.hue(x.habit.color)
    val pop = remember { Animatable(0.6f) }
    val show = remember { Animatable(0f) }
    val gold = Color(0xFFFFD27A)
    // Once the question is asked it stays, so that the page does not change while the answer is on its way.
    var asked by remember { mutableStateOf(x.choosing) }
    if (x.choosing) asked = true
    val goal = asked
    val share = { shareImage(context, WidgetPainter.poster(context, x, days, s)) }
    LaunchedEffect(Unit) { haptics.success(); show.animateTo(1f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(0.48f, 170f)) }
    BackHandler(onBack = onClose)
    CompositionLocalProvider(LocalInk provides Color.White) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = show.value }.background(Color(0xF2080712)).pointerInput(Unit) { detectTapGestures { } }, Alignment.Center) {
            Column(
                Modifier.widthIn(max = 460.dp).verticalScroll(rememberScrollState()).systemBarsPadding().padding(horizontal = if (goal) 18.dp else 28.dp, vertical = 22.dp)
                    .graphicsLayer { scaleX = pop.value; scaleY = pop.value },
                Arrangement.Center, Alignment.CenterHorizontally,
            ) {
                Ring(
                    if (goal) 1f else (days.toFloat() / x.target).coerceAtMost(1f), Color(hue.top), Color(hue.dark),
                    Modifier.size(if (goal) 148.dp else 212.dp), if (goal) 12.dp else 16.dp, Color.White.copy(alpha = 0.12f),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Glyph(R.drawable.ic_trophy, if (goal) 23.dp else 29.dp, gold)
                        Txt(s.num(days), Type.number(if (goal) 46 else 68))
                        Txt(s.daysWord(days), if (goal) Type.note else Type.head, Modifier.offset(y = if (goal) (-7).dp else (-10).dp), Color.White.copy(alpha = 0.8f))
                    }
                }
                Gap(if (goal) 14.dp else 22.dp)
                Txt(if (goal) s.stageTitle else s.celebrate, if (goal) Type.title else Type.large, align = TextAlign.Center)
                Txt(s.milestone(days), Type.title2, color = gold, align = TextAlign.Center)
                Gap(6.dp)
                Txt(if (goal) s.stageBody(x.habit.name, x.goal) else s.celebrateBody(x.habit.name, days), if (goal) Type.call else Type.body, color = Color.White.copy(alpha = 0.82f), align = TextAlign.Center)
                News(x, days, others)
                Gap(if (goal) 16.dp else 24.dp)
                if (goal) {
                    Txt(s.nextQuestion, Type.title2, align = TextAlign.Center)
                    Gap(12.dp)
                    StageChoices(x, true, onGoal, onEndless, onClose)
                    Row(Modifier.tap(scale = 0.95f, onClick = share).padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Glyph(R.drawable.ib_share_network, 17.dp, gold)
                        Txt(s.share, Type.head, Modifier.padding(start = 8.dp), gold)
                    }
                } else {
                    BigButton(s.goOn, color = Color.White, ink = Color(0xFF17152F), onClick = onClose)
                    Gap(10.dp)
                    SoftButton(s.share, icon = R.drawable.ib_share_network, color = Color.White, onClick = share)
                }
            }
            Confetti(listOf(gold, Color(hue.top), Color(0xFF37D267), Color(0xFFFF6FA8), Color(0xFF3CC6E6), Color.White))
        }
    }
}

/** What these days brought along, and what waits a little further on. */
@Composable
private fun News(x: HabitState, days: Int, others: Int) {
    val s = Hod.s
    val rank = Rank.entries.firstOrNull { it != Rank.NEW && it.days == days }
    val reward = Reward.entries.firstOrNull { it.days == days && others < it.days }
    val next = Rank.of(days).next
    if (rank == null && reward == null && next == null) return
    Gap(14.dp)
    Column(Modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.10f), CardShape).padding(horizontal = 14.dp, vertical = 11.dp), Arrangement.spacedBy(9.dp)) {
        @Composable
        fun Line(text: String, soft: Boolean = false, mark: @Composable () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp), Alignment.Center) { mark() }
            Txt(text, if (soft) Type.sub else Type.head, Modifier.weight(1f).padding(start = 11.dp), Color.White.copy(alpha = if (soft) 0.78f else 1f))
        }
        if (rank != null) Line(s.rankUp(rank)) { RankSeal(rank, 34.dp) }
        if (reward != null) Line(s.rewardOpen(reward)) { Glyph(R.drawable.ic_palette, 24.dp, Color(0xFFFFD27A)) }
        if (next != null) Line(s.toRank(next.days - days, next), soft = true) { Glyph(next.icon, 20.dp, Color.White.copy(alpha = 0.78f)) }
    }
}

fun shareImage(context: Context, bitmap: Bitmap) {
    val file = File(context.cacheDir, "shared").apply { mkdirs() }.resolve("hod.png")
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = android.content.ClipData.newRawUri(null, uri)
    context.startActivity(Intent.createChooser(send, null))
}
