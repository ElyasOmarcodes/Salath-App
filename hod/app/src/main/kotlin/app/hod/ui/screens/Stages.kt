package app.hod.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.hod.R
import app.hod.domain.HabitState
import app.hod.domain.NextStage
import app.hod.domain.Palette
import app.hod.domain.Rank
import app.hod.domain.Reward
import app.hod.domain.WeekGoal
import app.hod.domain.epochDay
import app.hod.domain.weekIndex
import app.hod.ui.components.Bar
import app.hod.ui.components.BigButton
import app.hod.ui.components.Card
import app.hod.ui.components.Cell
import app.hod.ui.components.Gap
import app.hod.ui.components.Glyph
import app.hod.ui.components.Group
import app.hod.ui.components.Page
import app.hod.ui.components.Ring
import app.hod.ui.components.block
import app.hod.ui.components.section
import app.hod.ui.components.tick
import app.hod.ui.glass.CardShape
import app.hod.ui.glass.paneOnColor
import app.hod.ui.glass.rim
import app.hod.ui.glass.tap
import app.hod.ui.glass.vivid
import app.hod.ui.theme.Hod
import app.hod.ui.theme.Txt
import app.hod.ui.theme.Type
import app.hod.ui.theme.mark

val Rank.icon: Int
    get() = when (this) {
        Rank.NEW -> R.drawable.ic_footprints
        Rank.WAYFARER -> R.drawable.ic_person_simple_walk
        Rank.STEADY -> R.drawable.ic_plant
        Rank.RESOLUTE -> R.drawable.ic_mountains
        Rank.BRAVE -> R.drawable.ic_lightning
        Rank.STRONG -> R.drawable.ic_barbell
        Rank.VALIANT -> R.drawable.ic_shield_star
        Rank.CHAMPION -> R.drawable.ic_trophy
        Rank.HONOURED -> R.drawable.ic_medal
        Rank.PEERLESS -> R.drawable.ic_crown
        Rank.EVERLASTING -> R.drawable.ic_sparkle
    }

/** The seal of a rank: vivid once it is held, a quiet outline until then. */
@Composable
fun RankSeal(rank: Rank, size: Dp, held: Boolean = true) {
    val c = Hod.colors
    val hue = Palette.hue(rank.hue)
    val body = Modifier.size(size)
    Box(if (held) body.vivid(Color(hue.top), Color(hue.bottom), CircleShape) else body.background(c.card, CircleShape).background(c.fill, CircleShape), Alignment.Center) {
        Glyph(if (held) rank.icon else R.drawable.ic_lock, size * (if (held) 0.50f else 0.34f), if (held) Color.White else c.faint)
    }
}

// region The question after a goal

/**
 * The ways on from a goal that was met: a real climb first, then a little more, the
 * open road and one's own number. Nothing is forced; the days count either way.
 */
@Composable
fun StageChoices(x: HabitState, night: Boolean, onGoal: (Int) -> Unit, onEndless: () -> Unit, onLater: () -> Unit) {
    val s = Hod.s
    val c = Hod.colors
    val big = NextStage.big(x.days)
    val small = NextStage.small(x.days)
    val rank = Rank.of(big)
    val hue = Palette.hue(rank.hue)
    val white = Color.White
    var own by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.fillMaxWidth().tap(scale = 0.98f) { onGoal(big) }.vivid(Color(hue.top), Color(hue.bottom)).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(54.dp).paneOnColor(), Alignment.Center) { Glyph(rank.icon, 28.dp, white) }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Txt(s.goFor(big), Type.title2, color = white)
                    Txt(s.goForWhy(big - x.days, rank), Type.note, color = white.copy(alpha = 0.88f))
                }
            }
            Gap(14.dp)
            Row(Modifier.fillMaxWidth().heightIn(min = 46.dp).background(white, CircleShape), Arrangement.Center, Alignment.CenterVertically) {
                Glyph(R.drawable.ic_flag, 18.dp, Color(hue.bottom))
                Txt(s.accept(big), Type.head, Modifier.padding(start = 9.dp), Color(hue.bottom))
            }
        }
        val ink = if (night) white else c.ink
        val soft = if (night) white.copy(alpha = 0.72f) else c.soft
        val ground = if (night) white.copy(alpha = 0.11f) else c.card
        @Composable
        fun Way(icon: Int, title: String, why: String?, onClick: () -> Unit) = Row(
            Modifier.fillMaxWidth().tap(scale = 0.98f, onClick = onClick).heightIn(min = 58.dp).background(ground, CardShape).padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Glyph(icon, 24.dp, if (night) Color(0xFFFFD27A) else c.accent)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Txt(title, Type.head, color = ink, maxLines = 1)
                if (why != null) Txt(why, Type.note, color = soft)
            }
            Glyph(if (s.rtl) R.drawable.ib_caret_left else R.drawable.ib_caret_right, 14.dp, soft)
        }
        Way(R.drawable.ic_footprints, s.aLittle(small - x.days), s.aLittleWhy(small)) { onGoal(small) }
        Way(R.drawable.ib_infinity, s.endless, s.endlessWhy, onEndless)
        Way(R.drawable.ic_target, s.chooseOwn, null) { own = true }
        Column(Modifier.fillMaxWidth().tap(scale = 0.97f, onClick = onLater).padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Txt(s.decideLater, Type.head, color = ink)
            Txt(s.stillCounting, Type.note, color = soft, align = TextAlign.Center)
        }
    }
    if (own) GoalSheet(big, { own = false }, from = x.days + 1) { onGoal(it) }
}

@Composable
fun NextStageScreen(x: HabitState, onGoal: (Int) -> Unit, onEndless: () -> Unit, onBack: () -> Unit) {
    val s = Hod.s
    val c = Hod.colors
    val hue = Palette.hue(x.habit.color)
    Page(s.nextStage, onBack = onBack, subtitle = x.habit.name, bottom = 32.dp, glow = Triple(Color(hue.top), Color(0xFFFFB43A), Color(hue.bottom))) {
        block("met", top = 6.dp) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Ring(1f, Color(hue.top), Color(hue.bottom), Modifier.size(156.dp), 13.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Glyph(R.drawable.ic_trophy, 24.dp, Color(0xFFE0A100))
                        Txt(s.num(x.days), Type.number(48))
                        Txt(s.daysWord(x.days), Type.note, Modifier.offset(y = (-7).dp), c.soft)
                    }
                }
                Gap(14.dp)
                Txt(s.stageTitle, Type.title, align = TextAlign.Center)
                Gap(4.dp)
                Txt(s.stageBody(x.habit.name, x.goal), Type.call, color = c.soft, align = TextAlign.Center)
                if (x.daysPastGoal > 0) Txt(s.past(x.daysPastGoal), Type.sub, color = hue.mark(c.dark), align = TextAlign.Center)
                Gap(16.dp)
                Txt(s.nextQuestion, Type.title2, align = TextAlign.Center)
            }
        }
        block("ways", top = 14.dp) { StageChoices(x, false, onGoal, onEndless, onBack) }
    }
}

/** On the first page, for as long as the question is open. */
@Composable
fun NextCard(x: HabitState, onOpen: () -> Unit, onAccept: (Int) -> Unit) {
    val s = Hod.s
    val goal = NextStage.big(x.days)
    val rank = Rank.of(goal)
    val hue = Palette.hue(rank.hue)
    val white = Color.White
    Column(Modifier.fillMaxWidth().tap(scale = 0.985f, onClick = onOpen).vivid(Color(hue.top), Color(hue.bottom)).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(50.dp).paneOnColor(), Alignment.Center) { Glyph(R.drawable.ic_trophy, 26.dp, white) }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Txt(s.chooseTitle(x.habit.name, x.days), Type.sub, color = white.copy(alpha = 0.88f), maxLines = 1)
                Txt(s.nextQuestion, Type.head, color = white)
            }
        }
        Gap(14.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f).tap(scale = 0.97f) { onAccept(goal) }.heightIn(min = 46.dp).background(white, CircleShape).padding(horizontal = 12.dp), Alignment.Center) {
                Txt(s.accept(goal), Type.head, color = Color(hue.bottom), maxLines = 1)
            }
            Box(Modifier.tap(scale = 0.97f, onClick = onOpen).heightIn(min = 46.dp).paneOnColor().padding(horizontal = 20.dp), Alignment.Center) {
                Txt(s.otherWays, Type.head, color = white, maxLines = 1)
            }
        }
    }
}

// endregion
// region The mountain

/** Rank, what lies ahead, and the door to the mountain. */
@Composable
fun RankStrip(x: HabitState, onOpen: () -> Unit) {
    val s = Hod.s
    val c = Hod.colors
    val rank = x.rank
    val next = rank.next
    Column(Modifier.fillMaxWidth().tap(scale = 0.985f, label = s.ladder, onClick = onOpen).background(c.card, CardShape).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RankSeal(rank, 48.dp)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Txt(s.rank(rank), Type.head, maxLines = 1)
                Txt(if (next != null) s.toRank(next.days - x.reached, next) else s.summit, Type.note, color = c.soft)
            }
            Glyph(if (s.rtl) R.drawable.ib_caret_left else R.drawable.ib_caret_right, 15.dp, c.faint)
        }
        if (next != null) {
            Gap(12.dp)
            Bar(climbed(x), Palette.hue(next.hue).mark(c.dark), c.fill, height = 7.dp)
        }
    }
}

/** How much of the way from this rank to the next is done. */
private fun climbed(x: HabitState): Float {
    val next = x.rank.next ?: return 1f
    return ((x.reached - x.rank.days) / (next.days - x.rank.days).toFloat()).coerceIn(0f, 1f)
}

private val StepHeight = 124.dp

/** Every rank from the first step to the summit, along one winding path. */
@Composable
fun MountainScreen(x: HabitState, onNext: () -> Unit, onBack: () -> Unit) {
    val s = Hod.s
    val c = Hod.colors
    val hue = Palette.hue(x.rank.hue)
    val ranks = remember { Rank.entries.reversed() }
    val here = ranks.indexOf(x.rank)
    // Opens where the person stands, with the next camp in sight above.
    val state = rememberLazyListState((here - 1).coerceAtLeast(0) + if (here > 1) 1 else 0, if (here > 1) -with(LocalDensity.current) { 60.dp.roundToPx() } else 0)
    Page(s.ladder, onBack = onBack, subtitle = s.ladderBody, state = state, bottom = 32.dp, glow = Triple(Color(hue.top), Color(hue.bottom), Color(hue.top))) {
        ranks.forEachIndexed { i, rank -> block(rank.name) { Step(x, rank, i, ranks.size) } }
        if (x.choosing) block("next", top = 18.dp) { BigButton(s.pickNext, icon = R.drawable.ic_mountains, onClick = onNext) }
        val met = x.stagesDone
        if (met.isNotEmpty()) {
            section(s.stagesBehind)
            block("stages") {
                Group(inset = 60.dp, rows = met.mapIndexed { i, stage ->
                    { Cell(s.stageN(i + 1), R.drawable.ic_seal_check, Palette.hue(4), s.date(epochDay(stage.at, x.zone)), s.days(stage.goal)) }
                })
            }
        }
    }
}

/** One camp. The path comes in at the middle of the lower edge and leaves at the middle of the upper one. */
@Composable
private fun Step(x: HabitState, rank: Rank, index: Int, count: Int) {
    val s = Hod.s
    val c = Hod.colors
    val held = x.reached >= rank.days
    val here = x.rank == rank
    val left = index % 2 == 0
    val hue = Palette.hue(rank.hue)
    val color = hue.mark(c.dark)
    val nextColor = rank.next?.let { Palette.hue(it.hue).mark(c.dark) } ?: color
    // How much of the half below and of the half above this camp has been walked.
    val part = climbed(x)
    val below = if (held) 1f else if (x.rank.next == rank) (part * 2 - 1).coerceIn(0f, 1f) else 0f
    val above = if (here) (part * 2).coerceIn(0f, 1f) else if (held) 1f else 0f
    Box(
        Modifier.fillMaxWidth().height(StepHeight).drawWithCache {
            val side = if (left == (layoutDirection == LayoutDirection.Ltr)) 0.17f else 0.83f
            val cx = size.width / 2
            val sx = size.width * side
            val cy = size.height / 2
            // From the lower edge up to the seal, and from the seal to the upper edge.
            val up = Path().apply { moveTo(cx, size.height); cubicTo(cx + (sx - cx) * 0.5f, size.height, sx, size.height * 0.84f, sx, cy) }
            val on = Path().apply { moveTo(sx, cy); cubicTo(sx, size.height * 0.16f, cx + (sx - cx) * 0.5f, 0f, cx, 0f) }
            val measure = PathMeasure()
            fun walked(path: Path, amount: Float) = Path().also { measure.setPath(path, false); measure.getSegment(0f, measure.length * amount, it, true) }
            val upDone = walked(up, below)
            val onDone = walked(on, above)
            measure.setPath(if (here && above < 1f) on else up, false)
            val spot = if (here && above < 1f) measure.getPosition(measure.length * above) else if (!held && below > 0f) measure.getPosition(measure.length * below) else null
            val wide = 5.dp.toPx()
            val dashes = Stroke(wide, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f, wide * 2.4f)))
            val solid = Stroke(wide * 1.25f, cap = StrokeCap.Round)
            onDrawBehind {
                if (index < count - 1) {
                    if (below < 1f) drawPath(up, c.faint, style = dashes)
                    if (below > 0f) drawPath(upDone, color, style = solid)
                }
                if (index > 0) {
                    if (above < 1f) drawPath(on, c.faint, style = dashes)
                    if (above > 0f) drawPath(onDone, nextColor, style = solid)
                }
                if (spot != null) {
                    drawCircle(nextColor.copy(alpha = 0.25f), 15.dp.toPx(), spot)
                    drawCircle(Color.White, 9.dp.toPx(), spot)
                    drawCircle(nextColor, 6.dp.toPx(), spot)
                }
            }
        },
    ) {
        val spoken = "${s.rank(rank)}, ${s.days(rank.days)}" + if (here) ", ${s.youAreHere}" else ""
        Row(
            Modifier.fillMaxSize().semantics(mergeDescendants = true) { contentDescription = spoken },
            horizontalArrangement = if (left) Arrangement.Start else Arrangement.End, verticalAlignment = Alignment.CenterVertically,
        ) {
            val seal = @Composable { Box(Modifier.fillMaxWidth(0.34f), Alignment.Center) { RankSeal(rank, if (here) 78.dp else 66.dp, held) } }
            val words = @Composable {
                Column(Modifier.weight(1f).padding(horizontal = 4.dp), horizontalAlignment = if (left) Alignment.Start else Alignment.End) {
                    Txt(s.rank(rank), Type.title2, color = if (held) c.ink else c.soft, maxLines = 1)
                    Txt(if (rank == Rank.NEW) s.start0 else s.days(rank.days), Type.sub, color = if (held) color else c.soft)
                    Reward.entries.firstOrNull { it.days == rank.days }?.let {
                        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Glyph(R.drawable.ic_palette, 14.dp, if (held) color else c.faint)
                            Txt(s.rewardOpens(it), Type.note, Modifier.padding(start = 5.dp), c.soft)
                        }
                    }
                    if (here) Box(Modifier.padding(top = 5.dp).background(color, CircleShape).rim(CircleShape).padding(horizontal = 11.dp, vertical = 3.dp)) {
                        Txt("${s.youAreHere} • ${s.days(x.reached)}", Type.note, color = Color.White, maxLines = 1)
                    }
                }
            }
            if (left) { seal(); words() } else { words(); seal() }
        }
    }
}

// endregion
// region The week's challenge

/** Seven days to beat the week before by one. */
@Composable
fun WeekCard(states: List<HabitState>, today: Long) {
    val s = Hod.s
    val c = Hod.colors
    val goal = remember(states, today) { WeekGoal.of(states, today) }
    val color = if (goal.met) c.green else c.accent
    Card(padding = 16.dp) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Glyph(if (goal.met) R.drawable.ic_trophy else R.drawable.ic_flag, 20.dp, color)
                Txt(s.weekGoal, Type.head, Modifier.weight(1f).padding(horizontal = 9.dp), maxLines = 1)
                Txt("\u2066${s.num(goal.done)} / ${s.num(goal.target)}\u2069", Type.head, color = color)
            }
            Gap(12.dp)
            Row(Modifier.fillMaxWidth()) {
                goal.days.forEachIndexed { i, part ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        val full = part != null && part >= 1f
                        Ring(
                            if (full) 1f else part ?: 0f, color, color, Modifier.size(32.dp).then(if (full) Modifier.background(color, CircleShape) else Modifier), 3.5.dp,
                            animate = false,
                        ) { if (full) androidx.compose.foundation.Canvas(Modifier.size(28.dp)) { tick(Color.White) } }
                        Gap(4.dp)
                        Txt(s.weekdayShort(i), Type.note, color = if (i == weekIndex(today)) c.ink else c.soft)
                    }
                }
            }
            Gap(10.dp)
            Txt(if (goal.met) s.weekMet else s.weekTarget(goal.target), Type.sub, color = if (goal.met) color else c.ink)
            val more = listOfNotNull(goal.before?.takeIf { it > 0 }?.let(s::weekBefore), goal.won.takeIf { it > 0 }?.let { s.weeksWon(it + if (goal.met) 1 else 0) })
            Txt(more.joinToString(" • ").ifEmpty { s.weekHow }, Type.note, color = c.soft)
        }
    }
}

// endregion
