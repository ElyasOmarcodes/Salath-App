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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
import app.hod.ui.components.BigButton
import app.hod.ui.components.Confetti
import app.hod.ui.components.Gap
import app.hod.ui.components.Glyph
import app.hod.ui.components.Ring
import app.hod.ui.components.SoftButton
import app.hod.ui.theme.Hod
import app.hod.ui.theme.LocalInk
import app.hod.ui.theme.Txt
import app.hod.ui.theme.Type
import app.hod.ui.theme.WhiteSystemBars
import app.hod.ui.theme.rememberHaptics
import app.hod.widget.WidgetPainter
import java.io.File

@Composable
fun Celebration(x: HabitState, days: Int, onClose: () -> Unit) {
    val s = Hod.s
    val context = LocalContext.current
    WhiteSystemBars()
    val haptics = rememberHaptics()
    val hue = Palette.hue(x.habit.color)
    val pop = remember { Animatable(0.6f) }
    val show = remember { Animatable(0f) }
    LaunchedEffect(Unit) { haptics.success(); show.animateTo(1f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(0.48f, 170f)) }
    BackHandler(onBack = onClose)
    CompositionLocalProvider(LocalInk provides Color.White) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = show.value }.background(Color(0xF2080712)).pointerInput(Unit) { detectTapGestures { } }, Alignment.Center) {
            Column(
                Modifier.widthIn(max = 460.dp).systemBarsPadding().padding(28.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value },
                Arrangement.Center, Alignment.CenterHorizontally,
            ) {
                Ring((days.toFloat() / x.goal).coerceAtMost(1f), Color(hue.top), Color(hue.dark), Modifier.size(224.dp), 17.dp, Color.White.copy(alpha = 0.12f)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Glyph(R.drawable.ic_trophy, 30.dp, Color(0xFFFFD27A))
                        Txt(s.num(days), Type.number(72))
                        Txt(s.daysWord(days), Type.head, Modifier.offset(y = (-10).dp), Color.White.copy(alpha = 0.8f))
                    }
                }
                Gap(28.dp)
                Txt(s.celebrate, Type.large, align = TextAlign.Center)
                Txt(s.milestone(days), Type.title2, color = Color(0xFFFFD27A), align = TextAlign.Center)
                Gap(8.dp)
                Txt(s.celebrateBody(x.habit.name, days), Type.body, color = Color.White.copy(alpha = 0.82f), align = TextAlign.Center)
                Gap(28.dp)
                BigButton(s.goOn, color = Color.White, ink = Color(0xFF17152F), onClick = onClose)
                Gap(10.dp)
                SoftButton(s.share, icon = R.drawable.ib_share_network, color = Color.White) { shareImage(context, WidgetPainter.poster(context, x, days, s)) }
            }
            Confetti(listOf(Color(0xFFFFD27A), Color(hue.top), Color(0xFF37D267), Color(0xFFFF6FA8), Color(0xFF3CC6E6), Color.White))
        }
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
