package app.hod.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hod.R
import app.hod.data.Settings
import app.hod.domain.Mood
import app.hod.domain.Palette
import app.hod.domain.Quotes
import app.hod.ui.components.Gap
import app.hod.ui.components.Glyph
import app.hod.ui.glass.paneOnColor
import app.hod.ui.glass.tap
import app.hod.ui.glass.vividFill
import app.hod.ui.theme.Hod
import app.hod.ui.theme.LocalInk
import app.hod.ui.theme.Txt
import app.hod.ui.theme.Type
import app.hod.ui.theme.WhiteSystemBars
import kotlin.math.absoluteValue

/** One brave line per page, edge to edge. */
@Composable
fun CourageScreen(settings: Settings, bottom: Dp, onFavorite: (Int) -> Unit) {
    val s = Hod.s
    val context = LocalContext.current
    WhiteSystemBars()
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val lines = remember(filter, if (filter == 1) settings.favorites else null) {
        Quotes.all.withIndex().filter { (i, q) ->
            when (filter) { 1 -> i in settings.favorites; 2 -> q.mood == Mood.QUIT; 3 -> q.mood == Mood.BUILD; 4 -> q.mood == Mood.FAITH; else -> true }
        }
    }
    val pager = rememberPagerState { lines.size }
    LaunchedEffect(filter) { pager.scrollToPage(0) }
    val hue = Palette.hue((lines.getOrNull(pager.currentPage)?.index ?: 0) + filter)
    val top by animateColorAsState(Color(hue.top), tween(650), label = "top")
    val end by animateColorAsState(Color(hue.bottom), tween(650), label = "bottom")
    val white = Color.White

    CompositionLocalProvider(LocalInk provides white) {
        Box(Modifier.fillMaxSize().drawBehind { vividFill(top, end) }, Alignment.TopCenter) {
            if (lines.isEmpty()) {
                Column(Modifier.fillMaxSize().padding(40.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                    Glyph(R.drawable.ic_heart, 46.dp, white.copy(alpha = 0.7f))
                    Gap(12.dp)
                    Txt(s.noFavorites, Type.head, align = TextAlign.Center)
                }
            }
            VerticalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
                val (index, q) = lines[page]
                Column(
                    Modifier.fillMaxSize().navigationBarsPadding().padding(top = 128.dp, bottom = bottom).graphicsLayer {
                        val away = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                        alpha = 1f - away * 0.9f
                        val k = 1f - away * 0.08f
                        scaleX = k
                        scaleY = k
                    },
                    Arrangement.Center, Alignment.CenterHorizontally,
                ) {
                    Column(Modifier.widthIn(max = 560.dp).padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Glyph(R.drawable.ic_quotes, 44.dp, white.copy(alpha = 0.40f))
                        Gap(14.dp)
                        val text = s.quote(q)
                        val long = text.length > 90
                        // Balanced lines, so a short saying never leaves one word alone.
                        val style = Type.large.copy(fontSize = if (long) 25.sp else 30.sp, lineHeight = if (long) 42.sp else 50.sp, lineBreak = LineBreak.Heading)
                        Txt(text, style, align = TextAlign.Center)
                        s.source(q)?.let { Gap(14.dp); Txt(it, Type.call, color = white.copy(alpha = 0.8f), align = TextAlign.Center) }
                        Gap(30.dp)
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            val liked = index in settings.favorites
                            Pane(if (liked) R.drawable.ic_heart else R.drawable.ib_heart, s.favorites, if (liked) 0.40f else 0.20f) { onFavorite(index) }
                            Pane(R.drawable.ib_share_network, s.share, 0.20f) { shareText(context, listOfNotNull(text, s.source(q), "— ${s.app}").joinToString("\n")) }
                        }
                    }
                }
            }
            Column(Modifier.widthIn(max = 640.dp).statusBarsPadding().padding(top = 8.dp)) {
                Txt(s.courage, Type.large, Modifier.padding(horizontal = 22.dp).semantics { heading() })
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 6.dp), Arrangement.spacedBy(8.dp)) {
                    listOf(s.allQuotes, s.favorites, s.quitting, s.building, s.faith).forEachIndexed { i, name ->
                        Box(
                            Modifier.tap(scale = 0.94f) { filter = i }
                                .then(if (filter == i) Modifier.background(white, CircleShape) else Modifier.paneOnColor(strength = 0.18f))
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) { Txt(name, Type.sub, color = if (filter == i) end else white) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Pane(icon: Int, label: String, strength: Float, onClick: () -> Unit) =
    Box(Modifier.tap(scale = 0.86f, onClick = onClick).size(58.dp).paneOnColor(strength = strength).semantics { contentDescription = label }, Alignment.Center) {
        Glyph(icon, 25.dp, Color.White)
    }

fun shareText(context: Context, text: String) {
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
}
