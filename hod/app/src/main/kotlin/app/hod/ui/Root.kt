package app.hod.ui

import android.net.Uri
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.unveilIn
import androidx.compose.animation.veilOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.hod.R
import app.hod.data.Settings
import app.hod.domain.Badge
import app.hod.domain.HabitState
import app.hod.ui.components.Tab
import app.hod.ui.components.TabBar
import app.hod.ui.glass.LocalBackdrop
import app.hod.ui.screens.AlwaysScreen
import app.hod.ui.screens.Celebration
import app.hod.ui.screens.CourageScreen
import app.hod.ui.screens.DetailScreen
import app.hod.ui.screens.EditorScreen
import app.hod.ui.screens.MountainScreen
import app.hod.ui.screens.NextStageScreen
import app.hod.ui.screens.Onboarding
import app.hod.ui.screens.ProgressScreen
import app.hod.ui.screens.SettingsScreen
import app.hod.ui.screens.SosScreen
import app.hod.ui.screens.TodayScreen
import app.hod.ui.screens.WidgetGallery
import app.hod.ui.screens.rememberHealth
import app.hod.ui.theme.Hod
import app.hod.ui.theme.HodTheme
import app.hod.ui.theme.LocalShown
import app.hod.ui.theme.rememberHaptics
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

private val Push = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
private const val PUSH = 400
private const val POP = 340

@Composable
fun Root(model: AppModel) {
    val settings by model.settings.collectAsStateWithLifecycle()
    val states by model.states.collectAsStateWithLifecycle()
    val badges by model.badges.collectAsStateWithLifecycle()
    HodTheme(settings) {
        Box(Modifier.fillMaxSize().background(Hod.colors.page)) {
            Crossfade(settings.onboarded, animationSpec = tween(500), label = "root") { ready ->
                if (!ready) Onboarding(model, settings)
                else states?.let { Main(model, settings, it, badges) }
            }
        }
    }
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
private fun Main(model: AppModel, settings: Settings, all: List<HabitState>, badges: List<Badge>) {
    val nav = rememberNavController()
    val states = remember(all) { all.filterNot { it.habit.archived } }
    val s = Hod.s
    val way = if (s.rtl) -1 else 1
    val haptics = rememberHaptics()
    val saved = rememberSaveable { mutableIntStateOf(0) }
    // Coming back from a link, the tab left behind should not be built only to be replaced.
    var tab by remember(saved) { saved.apply { model.link.value?.let { intValue = tabOf(it) } } }
    fun open(route: String) = nav.navigate(route) { launchSingleTop = true }

    val link by model.link.collectAsStateWithLifecycle()
    LaunchedEffect(link) {
        link?.let {
            tab = tabOf(it)
            follow(it, nav)
        }
        model.link.value = null
    }

    // Home lies under everything and is never taken apart, so going back to it costs
    // nothing. Pages slide over it and say how much of it they cover.
    val covers = remember { mutableStateMapOf<String, State<Float>>() }
    val visible by nav.visibleEntries.collectAsStateWithLifecycle()
    val cover = { if (visible.isEmpty() || visible.any { it.destination.route == "home" }) covers.values.maxOfOrNull { it.value } ?: 0f else 1f }
    val hidden by remember { derivedStateOf { cover() >= 1f } }
    val resting by remember { derivedStateOf { cover() <= 0f } }
    val veil = Color.Black
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val fresh = badges.firstOrNull { !it.seen }
    val owner = fresh?.let { b -> states.firstOrNull { it.habit.id == b.habitId } }
    // A badge can be news before the count on the screen has caught up with it; the count has to come first,
    // because only it can tell a milestone from a goal that was met.
    val feast = fresh != null && owner != null && owner.reached >= fresh.days && route != null && !route.startsWith("sos") && !route.startsWith("edit") && !route.startsWith("next")
    // A celebration covers everything, for a screen reader too.
    Box(Modifier.fillMaxSize().then(if (feast) Modifier.clearAndSetSemantics { } else Modifier)) {
        CompositionLocalProvider(LocalShown provides !hidden) {
            Home(
                model, settings, states, all, badges, tab, { tab = it }, ::open,
                Modifier.fillMaxSize().keep(!hidden).graphicsLayer { translationX = -size.width / 4 * way * cover() }
                    .drawWithContent {
                        drawContent()
                        val amount = cover()
                        if (amount > 0f) drawRect(veil, alpha = 0.22f * amount)
                    }
                    // Nothing underneath can be touched while a page is on its way.
                    .then(if (resting) Modifier else Modifier.pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } } }),
            )
        }
        NavHost(
            nav, "home", Modifier.fillMaxSize(),
            enterTransition = { slideInHorizontally(tween(PUSH, easing = Push)) { it * way } },
            exitTransition = { slideOutHorizontally(tween(PUSH, easing = Push)) { -it / 4 * way } + veilOut(tween(PUSH), veil.copy(alpha = 0.22f)) },
            popEnterTransition = { slideInHorizontally(tween(POP, easing = Push)) { -it / 4 * way } + unveilIn(tween(POP), veil.copy(alpha = 0.22f)) },
            popExitTransition = { slideOutHorizontally(tween(POP, easing = Push)) { it * way } },
        ) {
            composable("home", enterTransition = { EnterTransition.None }, exitTransition = { ExitTransition.None }) { Box(Modifier.fillMaxSize()) }
            composable("habit/{id}") { entry ->
                Cover(entry, covers) {
                    val x = all.firstOrNull { it.habit.id == entry.id() }
                    if (x != null) DetailScreen(model, x, ::open) { nav.popBackStack("home", false) } else Gone(nav, all)
                }
            }
            composable("edit/{id}") { entry ->
                Cover(entry, covers) {
                    val id = entry.id()
                    val old = remember { all.firstOrNull { it.habit.id == id }?.habit }
                    EditorScreen(old, { model.save(it); nav.popBackStack() }) { nav.popBackStack() }
                }
            }
            composable("next/{id}") { entry ->
                Cover(entry, covers) {
                    val x = all.firstOrNull { it.habit.id == entry.id() }
                    // The answer closes the page; the question must not change to another one while it leaves.
                    val asked = remember { x }
                    if (asked != null && x != null && !asked.choosing) {
                        // An old notification, for a goal that has been answered or lost since.
                        LaunchedEffect(Unit) { nav.popBackStack("home", false); nav.navigate("habit/${x.habit.id}") }
                        Box(Modifier.fillMaxSize().background(Hod.colors.page))
                    } else if (asked != null && x != null) NextStageScreen(
                        if (x.choosing) x else asked,
                        { goal -> haptics.success(); model.setGoal(asked.habit.id, goal); model.seen(asked.habit.id); nav.popBackStack() },
                        { haptics.success(); model.goEndless(asked.habit.id); model.seen(asked.habit.id); nav.popBackStack() },
                    ) { nav.popBackStack() } else Gone(nav, all)
                }
            }
            composable("stages/{id}") { entry ->
                Cover(entry, covers) {
                    val x = all.firstOrNull { it.habit.id == entry.id() }
                    if (x != null) MountainScreen(x, { open("next/${x.habit.id}") }) { nav.popBackStack() } else Gone(nav, all)
                }
            }
            composable("always") { entry -> Cover(entry, covers) { AlwaysScreen(settings, model) { nav.popBackStack() } } }
            composable(
                "sos/{id}",
                enterTransition = { slideInVertically(tween(PUSH, easing = Push)) { it } },
                popExitTransition = { slideOutVertically(tween(POP, easing = Push)) { it } },
            ) { entry ->
                Cover(entry, covers) {
                    val quits = states.filter { it.isQuit }
                    SosScreen(quits, quits.firstOrNull { it.habit.id == entry.id() }, model::win, { nav.popBackStack(); open("habit/$it") }) { nav.popBackStack() }
                }
            }
        }
    }

    if (feast && fresh != null && owner != null) key(fresh.habitId, fresh.days) {
        val id = fresh.habitId
        val others = all.filter { it.habit.id != id }.maxOfOrNull { it.reached } ?: 0
        Celebration(
            owner, fresh.days, others,
            { goal -> haptics.success(); model.setGoal(id, goal); model.seen(id) },
            { haptics.success(); model.goEndless(id); model.seen(id) },
        ) { model.seen(id) }
    }
}

/** A page over Home. It follows its own transition, the one that a back gesture drags along with it. */
@Composable
private fun AnimatedContentScope.Cover(entry: NavBackStackEntry, covers: MutableMap<String, State<Float>>, content: @Composable () -> Unit) {
    val amount = transition.animateFloat({ if (targetState == EnterExitState.PostExit) tween(POP, easing = Push) else tween(PUSH, easing = Push) }, "cover") {
        if (it == EnterExitState.PreEnter || it == EnterExitState.PostExit) 0f else 1f
    }
    DisposableEffect(entry.id) {
        covers[entry.id] = amount
        onDispose { covers.remove(entry.id) }
    }
    content()
}

/** Leaves the element composed and measured, but takes it off the screen and out of reach while not [shown]. */
private fun Modifier.keep(shown: Boolean): Modifier = if (shown) this else clearAndSetSemantics { }.layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) { }
}

private fun NavBackStackEntry.id() = arguments?.getString("id")?.toLongOrNull() ?: 0L

/** A habit opened from a stale widget or notification after it was deleted. */
@Composable
private fun Gone(nav: NavHostController, all: List<HabitState>) {
    LaunchedEffect(all) { nav.popBackStack("home", false) }
    Box(Modifier.fillMaxSize().background(Hod.colors.page))
}

private fun tabOf(uri: Uri) = listOf("home", "progress", "courage", "widgets", "settings").indexOf(uri.host).coerceAtLeast(0)

private fun follow(uri: Uri, nav: NavHostController) {
    val id = uri.lastPathSegment?.toLongOrNull() ?: 0L
    nav.popBackStack("home", false)
    when (uri.host) {
        "habit" -> nav.navigate("habit/$id")
        "sos" -> nav.navigate("sos/$id")
        "next" -> nav.navigate("next/$id")
        "stages" -> nav.navigate("stages/$id")
        "new" -> nav.navigate("edit/0")
        "always" -> nav.navigate("always")
    }
}

@Composable
private fun Home(
    model: AppModel, settings: Settings, states: List<HabitState>, all: List<HabitState>, badges: List<Badge>,
    tab: Int, onTab: (Int) -> Unit, open: (String) -> Unit, modifier: Modifier = Modifier,
) {
    val s = Hod.s
    val c = Hod.colors
    val behind = rememberLayerBackdrop()
    val keep = rememberSaveableStateHolder()
    val health = rememberHealth()
    val clear = 96.dp
    val inFront = LocalShown.current
    // A tab that has been opened stays built, so that coming back to it takes no time.
    val visited = remember { BooleanArray(5) }
    val begun = remember { intArrayOf(tab) }
    visited[tab] = true
    // The new page comes out of the page colour: one rectangle instead of two blended pages.
    val veil = remember(tab) { Animatable(if (begun[0] == tab) 0f else 1f).also { begun[0] = -1 } }
    LaunchedEffect(veil) { veil.animateTo(0f, tween(200)) }
    Box(modifier) {
        Box(
            Modifier.fillMaxSize().layerBackdrop(behind).background(c.page).drawWithContent {
                drawContent()
                if (veil.value > 0f) drawRect(c.page, alpha = veil.value)
            },
        ) {
            for (t in visited.indices) if (visited[t]) key(t) {
                val shown = t == tab
                CompositionLocalProvider(LocalShown provides (shown && inFront)) {
                    Box(Modifier.fillMaxSize().keep(shown)) {
                        keep.SaveableStateProvider(t) { TabPage(t, model, still(settings), still(states), still(all), still(badges), still(health.problems), clear, open) }
                    }
                }
            }
        }
        CompositionLocalProvider(LocalBackdrop provides behind) {
            TabBar(
                listOf(
                    Tab(s.today, R.drawable.ic_calendar_check), Tab(s.progress, R.drawable.ic_chart_bar), Tab(s.courage, R.drawable.ic_fire),
                    Tab(s.widgets, R.drawable.ic_squares_four), Tab(s.settings, R.drawable.ic_gear_six),
                ),
                tab, onTab, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 18.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun TabPage(
    tab: Int, model: AppModel, settings: Settings, states: List<HabitState>, all: List<HabitState>, badges: List<Badge>,
    problems: Int, clear: Dp, open: (String) -> Unit,
) = when (tab) {
    0 -> TodayScreen(model, states, settings, clear, open)
    1 -> ProgressScreen(states, badges, clear, open)
    2 -> CourageScreen(settings, clear) { i -> model.update { it.copy(favorites = if (i in it.favorites) it.favorites - i else it.favorites + i) } }
    3 -> WidgetGallery(states, settings, problems, clear, open)
    else -> SettingsScreen(model, settings, all.filter { it.habit.archived }, problems, clear, open)
}

/** The value as it was when the page was last seen: a page out of sight takes no notice of news. */
@Composable
private fun <T> still(value: T): T {
    val kept = remember { mutableListOf<T>() }
    if (LocalShown.current || kept.isEmpty()) { kept.clear(); kept += value }
    return kept[0]
}
