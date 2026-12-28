package app.hod.ui

import android.net.Uri
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import app.hod.ui.screens.Onboarding
import app.hod.ui.screens.ProgressScreen
import app.hod.ui.screens.SettingsScreen
import app.hod.ui.screens.SosScreen
import app.hod.ui.screens.TodayScreen
import app.hod.ui.screens.WidgetGallery
import app.hod.ui.screens.rememberHealth
import app.hod.ui.theme.Hod
import app.hod.ui.theme.HodTheme
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

private val Push = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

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

@Composable
private fun Main(model: AppModel, settings: Settings, all: List<HabitState>, badges: List<Badge>) {
    val nav = rememberNavController()
    val states = remember(all) { all.filterNot { it.habit.archived } }
    val s = Hod.s
    val way = if (s.rtl) -1 else 1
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

    NavHost(
        nav, "home", Modifier.fillMaxSize(),
        enterTransition = { slideInHorizontally(tween(480, easing = Push)) { it * way } },
        exitTransition = { slideOutHorizontally(tween(480, easing = Push)) { -it / 4 * way } + fadeOut(tween(480), 0.55f) },
        popEnterTransition = { slideInHorizontally(tween(420, easing = Push)) { -it / 4 * way } + fadeIn(tween(420), 0.55f) },
        popExitTransition = { slideOutHorizontally(tween(420, easing = Push)) { it * way } },
    ) {
        composable("home") { Home(model, settings, states, all, badges, tab, { tab = it }, ::open) }
        composable("habit/{id}") { entry ->
            val x = all.firstOrNull { it.habit.id == entry.id() }
            if (x != null) DetailScreen(model, x, ::open) { nav.popBackStack("home", false) } else Gone(nav, all)
        }
        composable("edit/{id}") { entry ->
            val id = entry.id()
            val old = remember { all.firstOrNull { it.habit.id == id }?.habit }
            EditorScreen(old, { model.save(it); nav.popBackStack() }) { nav.popBackStack() }
        }
        composable("always") { AlwaysScreen(settings, model) { nav.popBackStack() } }
        composable(
            "sos/{id}",
            enterTransition = { slideInVertically(tween(520, easing = Push)) { it } + fadeIn(tween(300)) },
            popExitTransition = { slideOutVertically(tween(420, easing = Push)) { it } + fadeOut(tween(300)) },
        ) { entry ->
            val quits = states.filter { it.isQuit }
            SosScreen(quits, quits.firstOrNull { it.habit.id == entry.id() }, model::win, { nav.popBackStack(); open("habit/$it") }) { nav.popBackStack() }
        }
    }

    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val fresh = badges.firstOrNull { !it.seen }
    val owner = fresh?.let { b -> states.firstOrNull { it.habit.id == b.habitId } }
    if (fresh != null && owner != null && route != null && !route.startsWith("sos") && !route.startsWith("edit")) {
        Celebration(owner, fresh.days) { model.seen(fresh.habitId) }
    }
}

private fun androidx.navigation.NavBackStackEntry.id() = arguments?.getString("id")?.toLongOrNull() ?: 0L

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
        "new" -> nav.navigate("edit/0")
        "always" -> nav.navigate("always")
    }
}

@Composable
private fun Home(
    model: AppModel, settings: Settings, states: List<HabitState>, all: List<HabitState>, badges: List<Badge>,
    tab: Int, onTab: (Int) -> Unit, open: (String) -> Unit,
) {
    val s = Hod.s
    val c = Hod.colors
    val behind = rememberLayerBackdrop()
    val keep = rememberSaveableStateHolder()
    val health = rememberHealth()
    val clear = 96.dp
    Box(Modifier.fillMaxSize().background(c.page)) {
        Box(Modifier.fillMaxSize().layerBackdrop(behind).background(c.page)) {
            Crossfade(tab, animationSpec = tween(220), label = "tab") { t ->
                keep.SaveableStateProvider(t) {
                    when (t) {
                        0 -> TodayScreen(model, states, settings, clear, open)
                        1 -> ProgressScreen(states, badges, clear, open)
                        2 -> CourageScreen(settings, clear) { i -> model.update { it.copy(favorites = if (i in it.favorites) it.favorites - i else it.favorites + i) } }
                        3 -> WidgetGallery(states, settings, health.problems, clear, open)
                        else -> SettingsScreen(model, settings, all.filter { it.habit.archived }, health.problems, clear, open)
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
