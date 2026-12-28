package app.hod.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import app.hod.ui.glass.LocalBackdrop
import app.hod.ui.glass.glass
import app.hod.ui.glass.rim
import app.hod.ui.theme.Hod
import app.hod.ui.theme.Txt
import app.hod.ui.theme.Type
import app.hod.ui.theme.rememberHaptics
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

class Tab(val title: String, @param:DrawableRes val icon: Int)

/**
 * The floating bar. The selection is a drop of glass over a second, accent-coloured
 * copy of the tabs: wherever the drop goes, what is under it lights up. It can be
 * dragged, and swells into a lens while held.
 */
@Composable
fun TabBar(tabs: List<Tab>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = Hod.colors
    val rtl = Hod.s.rtl
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val behind = LocalBackdrop.current
    val lit = rememberLayerBackdrop()
    val both = rememberCombinedBackdrop(behind, lit)
    val position = remember { Animatable(selected.toFloat()) }
    var held by remember { mutableStateOf(false) }
    val swell by animateFloatAsState(if (held) 1f else 0f, spring(0.6f, 420f), label = "swell")
    LaunchedEffect(selected) { if (!held) position.animateTo(selected.toFloat(), spring(0.78f, 360f)) }

    BoxWithConstraints(modifier.widthIn(max = 460.dp).fillMaxWidth().height(64.dp)) {
        val cell = (maxWidth - 8.dp) / tabs.size
        val cellPx = with(LocalDensity.current) { cell.toPx() }
        val drag = rememberDraggableState { delta ->
            val step = delta / cellPx * (if (rtl) -1 else 1)
            val before = position.value.roundToInt()
            scope.launch { position.snapTo((position.value + step).coerceIn(-0.12f, tabs.size - 0.88f)) }
            if (position.value.roundToInt() != before) haptics.tick()
        }

        Row(
            Modifier.fillMaxSize().glass(refraction = 18.dp)
                .draggable(drag, Orientation.Horizontal, onDragStarted = { held = true }, onDragStopped = {
                    held = false
                    val to = position.value.roundToInt().coerceIn(tabs.indices)
                    if (to != selected) onSelect(to) else position.animateTo(to.toFloat(), spring(0.7f, 360f))
                })
                .padding(4.dp),
        ) {
            tabs.forEachIndexed { i, t ->
                TabCell(
                    t, c.ink.copy(alpha = if (c.dark) 0.78f else 0.70f),
                    Modifier.clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) { haptics.tap(); onSelect(i) }
                        .semantics { this.selected = i == selected },
                )
            }
        }
        // Drawn only into `lit`, never on screen by itself.
        Row(Modifier.clearAndSetSemantics { }.fillMaxSize().alpha(0f).layerBackdrop(lit).glass(refraction = 18.dp, shadow = false).padding(4.dp)) {
            tabs.forEach { TabCell(it, c.accent) }
        }
        Box(
            Modifier.padding(4.dp)
                .offset { IntOffset((position.value * cellPx).roundToInt(), 0) }
                .width(cell).fillMaxHeight()
                .drawBackdrop(
                    backdrop = both,
                    shape = { CircleShape },
                    effects = {
                        if (swell > 0.01f) lens(10.dp.toPx() * swell, 16.dp.toPx() * swell, depthEffect = true)
                    },
                    highlight = null,
                    shadow = null,
                    layerBlock = {
                        val grow = lerp(1f, 1.16f, swell)
                        scaleX = grow
                        scaleY = grow
                    },
                    onDrawSurface = { drawRect((if (c.dark) Color.White else Color.Black).copy(alpha = lerp(if (c.dark) 0.14f else 0.07f, 0.02f, swell))) },
                    onDrawFront = { if (swell > 0.01f) rim(CircleShape, c.dark) },
                ),
        )
    }
}

@Composable
private fun RowScope.TabCell(tab: Tab, color: Color, modifier: Modifier = Modifier) {
    Column(modifier.weight(1f).fillMaxHeight(), Arrangement.Center, Alignment.CenterHorizontally) {
        Glyph(tab.icon, 24.dp, color)
        Txt(tab.title, Type.tab, color = color, maxLines = 1)
    }
}
