package app.hod.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hod.R
import app.hod.ui.glass.LocalBackdrop
import app.hod.ui.glass.aurora
import app.hod.ui.glass.glass
import app.hod.ui.glass.tap
import app.hod.ui.theme.Hod
import app.hod.ui.theme.LocalInk
import app.hod.ui.theme.Txt
import app.hod.ui.theme.Type
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

val Gutter = 18.dp

/** What scrolls out of sight stays ready for a while, and what comes next is built before it is needed. */
@OptIn(ExperimentalFoundationApi::class)
private val Window = LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 1f)
private val BarHeight = 56.dp

@Composable
fun Glyph(@DrawableRes id: Int, size: Dp = 22.dp, color: Color = LocalInk.current, modifier: Modifier = Modifier, label: String? = null) {
    Image(painterResource(id), label, modifier.size(size), colorFilter = ColorFilter.tint(color))
}

/** A round glass control for toolbars. */
@Composable
fun GlassButton(@DrawableRes icon: Int, label: String, modifier: Modifier = Modifier, tint: Color = Color.Unspecified, size: Dp = 44.dp, onClick: () -> Unit) {
    val ink = if (tint == Color.Unspecified) Hod.colors.ink else Color.White
    Box(
        modifier.tap(scale = 1.10f, onClick = onClick).size(size).glass(tint = tint).semantics { contentDescription = label },
        Alignment.Center,
    ) { Glyph(icon, size * 0.46f, ink) }
}

@Composable
fun BackButton(onClick: () -> Unit) =
    GlassButton(if (Hod.s.rtl) R.drawable.ib_caret_right else R.drawable.ib_caret_left, Hod.s.back, onClick = onClick)

/**
 * A screen with a large title that folds into the bar as it scrolls away.
 *
 * The content is recorded as the backdrop of everything that floats above it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Page(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    state: LazyListState = rememberLazyListState(Window),
    bottom: Dp = 24.dp,
    glow: Triple<Color, Color, Color>? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floating: @Composable () -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val c = Hod.colors
    val backdrop = rememberLayerBackdrop()
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val foldAt = with(LocalDensity.current) { 34.dp.toPx() }
    val folded by remember(state) { derivedStateOf { state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > foldAt } }
    val fold by animateFloatAsState(if (folded) 1f else 0f, tween(180), label = "fold")
    val (g1, g2, g3) = glow ?: Triple(Color(0xFF7C6CFF), Color(0xFFFF9D66), Color(0xFF3DBBD9))

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop).background(c.page)) {
            // Kept as a texture: scrolling moves the list over it without painting the light again.
            Box(
                Modifier.fillMaxWidth().aspectRatio(0.94f).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawBehind { aurora(g1, g2, g3, if (c.dark) 0.62f else 0.50f) },
            )
            LazyColumn(
                Modifier.fillMaxSize().align(Alignment.TopCenter),
                state,
                contentPadding = PaddingValues(top = status + BarHeight, bottom = nav + bottom),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item(key = "title", contentType = "title") {
                    Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = Gutter + 4.dp).padding(bottom = 10.dp)) {
                        Txt(title, Type.large, Modifier.semantics { heading() }, maxLines = 2)
                        if (subtitle != null) Txt(subtitle, Type.call, color = c.soft)
                    }
                }
                content()
            }
        }
        CompositionLocalProvider(LocalBackdrop provides backdrop) {
            // iOS 27 keeps the top edge almost opaque instead of fading the content out.
            Box(
                Modifier.fillMaxWidth().height(status + BarHeight).graphicsLayer { alpha = fold }.background(c.page.copy(alpha = 0.93f)),
            ) { Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(0.6.dp).background(c.line)) }
            Row(
                Modifier.padding(top = status).height(BarHeight).fillMaxWidth().padding(horizontal = 14.dp),
                Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
            ) {
                if (onBack != null) BackButton(onBack)
                Txt(
                    title, Type.head, Modifier.weight(1f).padding(horizontal = 6.dp).graphicsLayer {
                        alpha = fold
                        translationY = (1 - fold) * 10.dp.toPx()
                    },
                    maxLines = 1,
                )
                actions()
            }
            floating()
        }
    }
}

/** Centres page content and keeps it readable on tablets and foldables. */
fun LazyListScope.block(key: Any? = null, top: Dp = 0.dp, content: @Composable () -> Unit) = item(key, contentType = key) {
    Box(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = Gutter).padding(top = top)) { content() }
}

fun LazyListScope.section(title: String, key: Any = title, trailing: @Composable () -> Unit = {}) = item(key, contentType = "section") {
    Row(
        Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = Gutter + 4.dp).padding(top = 22.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(title, Type.title2, Modifier.weight(1f).semantics { heading() })
        trailing()
    }
}

@Composable
fun Gap(height: Dp) = Spacer(Modifier.height(height))
