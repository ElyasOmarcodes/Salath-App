package app.hod.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/** Lists that pull past their edge like a rubber band and spring back, in place of the Android stretch. */
class RubberBandFactory(private val scope: CoroutineScope, private val density: Density) : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect = RubberBand(scope, with(density) { 420.dp.toPx() })
    override fun equals(other: Any?) = other is RubberBandFactory && other.scope == scope && other.density == density
    override fun hashCode() = 31 * scope.hashCode() + density.hashCode()
}

private class RubberBand(private val scope: CoroutineScope, private val reach: Float) : OverscrollEffect {
    private val offset = Animatable(Offset.Zero, Offset.VectorConverter)

    override val isInProgress: Boolean get() = offset.value != Offset.Zero

    private fun move(to: Offset) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) { offset.snapTo(to) }
    }

    override fun applyToScroll(delta: Offset, source: NestedScrollSource, performScroll: (Offset) -> Offset): Offset {
        val at = offset.value
        // Scrolling back first takes up the slack, then moves the content.
        val slack = Offset(giveBack(at.x, delta.x), giveBack(at.y, delta.y))
        val left = delta - slack
        val used = performScroll(left)
        val over = left - used
        if (source == NestedScrollSource.UserInput) {
            val next = at + slack + Offset(resist(at.x, over.x), resist(at.y, over.y))
            if (next != at) move(next)
        } else if (slack != Offset.Zero) {
            move(at + slack)
        }
        return delta
    }

    private fun giveBack(at: Float, delta: Float): Float = when {
        at == 0f || delta == 0f || at.sign == delta.sign -> 0f
        abs(delta) <= abs(at) -> delta
        else -> -at
    }

    /** The further it is pulled, the less it gives. */
    private fun resist(at: Float, over: Float): Float {
        if (abs(over) < 0.5f) return 0f
        val stretch = (1f - abs(at) / reach).coerceIn(0f, 1f)
        return over * 0.5f * stretch * stretch
    }

    override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
        val used = performFling(velocity)
        val rest = velocity - used
        val bounce = Offset(rest.x.coerceIn(-5000f, 5000f), rest.y.coerceIn(-5000f, 5000f)) * 0.35f
        if (offset.value != Offset.Zero || abs(rest.x) > 400 || abs(rest.y) > 400) {
            offset.animateTo(Offset.Zero, spring(dampingRatio = 1f, stiffness = 180f), bounce)
        }
    }

    override val node: DelegatableNode = object : Modifier.Node(), LayoutModifierNode {
        override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
            val p = measurable.measure(constraints)
            return layout(p.width, p.height) {
                p.placeWithLayer(0, 0) {
                    translationX = offset.value.x
                    translationY = offset.value.y
                }
            }
        }
    }
}
