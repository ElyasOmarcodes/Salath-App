package app.hod

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasAnyDescendant
import androidx.test.core.app.ApplicationProvider
import app.hod.core.Strings
import app.hod.data.Backup
import app.hod.data.Lang
import app.hod.data.Settings
import app.hod.data.ThemeMode
import app.hod.domain.Badge
import app.hod.domain.DAY_MS
import app.hod.domain.Milestones
import app.hod.domain.Reward
import app.hod.ui.AppModel
import app.hod.ui.Root
import app.hod.ui.theme.nightPages
import app.hod.widget.WidgetConfig
import app.hod.widget.WidgetKind
import app.hod.widget.WidgetPainter
import app.hod.widget.WidgetStyle
import app.hod.widget.Widgets
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode

/** Walks the real app and photographs every page. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class Shots {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    protected val app: HodApp get() = ApplicationProvider.getApplicationContext()
    protected val dir = File(System.getProperty("hod.shots") ?: "build/shots").apply { mkdirs() }
    protected lateinit var model: AppModel
    protected lateinit var s: Strings
    private var suffix = ""

    @Before fun fresh() { app.prefs.update { Settings() }; nightPages.intValue = 0 }

    protected fun start(settings: Settings, demo: Boolean = true, celebrate: Boolean = false, met: Boolean = false) {
        app.prefs.update { settings }
        s = Strings(settings)
        suffix = if (settings.theme == ThemeMode.DARK) "-dark" else ""
        if (demo) runBlocking {
            app.repo.import(Demo(System.currentTimeMillis(), settings).let { if (met) it.met else it.backup })
            app.repo.recordBadges(celebrate)
        }
        model = AppModel(app)
        compose.mainClock.autoAdvance = false
        compose.setContent { Root(model) }
        settle()
    }

    protected fun settle(ms: Long = 1600) {
        // Room answers on its own threads; the clock only moves the animations.
        repeat(8) {
            compose.mainClock.advanceTimeBy(ms / 8)
            Thread.sleep(25)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    protected fun shot(name: String) = captureScreenRoboImage(File(dir, "$name$suffix.png").path)

    protected fun tapText(text: String, last: Boolean = false) {
        val all = compose.onAllNodes(hasText(text) or hasContentDescription(text))
        (if (last) all.onLast() else all.onFirst()).performClick()
        settle()
    }

    protected fun walk(settings: Settings) {
        start(settings)
        shot("01-today")
        scroll(2); shot("02-today-end")
        tapText(s.progress, last = true); shot("03-progress")
        scroll(2); shot("04-progress-end")
        tapText(s.courage, last = true); shot("05-courage")
        tapText(s.widgets, last = true); shot("06-widgets")
        scroll(1); shot("07-widgets-more")
        tapText(s.settings, last = true); shot("08-settings")
        scroll(1); shot("09-settings-more")
        scroll(2); shot("10-settings-end")
    }

    /** Drags the page the way a thumb would, [pages] screens down. */
    protected fun scroll(pages: Int) {
        repeat(pages) {
            val list = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy) and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).onFirst()
            compose.runOnUiThread { list.fetchSemanticsNode().config[SemanticsActions.ScrollBy].action!!.invoke(0f, 1500f) }
            settle(900)
        }
    }

    protected val light = Settings(onboarded = true, name = "احمد", theme = ThemeMode.LIGHT)
    protected val dark = light.copy(theme = ThemeMode.DARK)

}

class WalkLightTest : Shots() { @Test fun walk() = walk(light) }
class WalkDarkTest : Shots() { @Test fun walk() = walk(dark) }

/** What follows a goal. */
class StageShotsTest : Shots() {
    private fun habit(id: Long) = runBlocking { app.repo.snapshot().first { it.habit.id == id } }

    @Test fun theGoalIsCelebratedAndTheNextOneChosen() {
        start(light, celebrate = true, met = true); shot("25-goal")
        scroll(1); shot("26-goal-2")
        tapText(s.accept(180)); settle()
        assertEquals(180, habit(1).goal)
        assertEquals("the page is gone", 0, compose.onAllNodes(hasText(s.stageTitle)).fetchSemanticsNodes().size)
    }

    /** The day turns while the app is open: the badge is written before the count on the screen moves on. */
    @Test fun aBadgeWaitsForTheCount() {
        val met = Demo(System.currentTimeMillis(), light).met
        fun life(late: Long) = Backup(
            met.habits.filter { it.id == 1L }.map { it.copy(startAt = it.startAt + late) }, emptyList(), met.attempts, emptyList(),
            // Everything before has been celebrated, or the app's own tick would find it and do so now.
            Milestones.reached(89, 90).map { Badge(1, it, 0, seen = true) } + Badge(1, 90, System.currentTimeMillis()), met.stages,
        )
        app.prefs.update { light }
        s = Strings(light)
        runBlocking { app.repo.import(life(DAY_MS)) }
        model = AppModel(app)
        compose.mainClock.autoAdvance = false
        compose.setContent { Root(model) }
        settle()
        // Long enough for the tick that follows every change.
        Thread.sleep(700); settle()
        assertEquals("nothing to celebrate at 89 days", 0, compose.onAllNodes(hasText(s.celebrate) or hasText(s.stageTitle)).fetchSemanticsNodes().size)
        runBlocking { app.repo.import(life(0)) }
        settle(); settle()
        assertEquals("the question, not just a milestone", 1, compose.onAllNodes(hasText(s.stageTitle)).fetchSemanticsNodes().size)
    }

    @Test fun theQuestionStaysOpenUntilItIsAnswered() {
        start(light, met = true); shot("27-today-next")
        tapText(s.otherWays); shot("28-next")
        scroll(1); shot("28-next-2")
        tapText(s.chooseOwn); shot("28-next-own")
        tapText(s.close); tapText(s.endless); settle(); shot("27-today-endless")
        assertEquals(true, habit(1).habit.endless)
        assertEquals("no question any more", 0, compose.onAllNodes(hasText(s.otherWays)).fetchSemanticsNodes().size)
    }

    @Test fun theMountain() {
        start(light, met = true)
        model.link.value = android.net.Uri.parse("hod://stages/1"); settle(); shot("29-mountain")
        scroll(2); shot("29-mountain-end")
        model.link.value = android.net.Uri.parse("hod://habit/1"); settle(); shot("13-detail-met")
        scroll(1); shot("13-detail-met-2")
    }

    @Test fun inEnglish() {
        start(light.copy(lang = Lang.EN, shamsi = false, currency = "$", name = "Ahmad"), celebrate = true, met = true); shot("42-en-goal")
        scroll(1); tapText(s.decideLater)
        // The other habits have a milestone each to show.
        while (compose.onAllNodes(hasText(s.goOn)).fetchSemanticsNodes().isNotEmpty()) tapText(s.goOn)
        shot("43-en-today-next")
        assertEquals("the question waits on the first page", 1, compose.onAllNodes(hasText(s.otherWays)).fetchSemanticsNodes().size)
        model.link.value = android.net.Uri.parse("hod://next/1"); settle(); shot("44-en-next")
        model.link.value = android.net.Uri.parse("hod://stages/1"); settle(); shot("45-en-mountain")
        model.link.value = android.net.Uri.parse("hod://widgets"); settle(); shot("46-en-widgets")
        model.link.value = android.net.Uri.parse("hod://settings"); settle(); scroll(2); shot("47-en-settings")
    }

    @Test fun theMountainAtNight() {
        start(dark)
        model.link.value = android.net.Uri.parse("hod://stages/1"); settle(); shot("29-mountain")
        // The question about a goal that is not met leads to the habit itself.
        model.link.value = android.net.Uri.parse("hod://next/3"); settle(); settle(); shot("28-next-stale")
        assertEquals(0, compose.onAllNodes(hasText(s.stageTitle)).fetchSemanticsNodes().size)
        assertEquals(true, compose.onAllNodes(hasText(habit(3).habit.name)).fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun earnedLooks() {
        start(light)
        tapText(s.widgets, last = true)
        val looks = SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange) and hasAnyDescendant(hasText(s.reward(Reward.GOLD)))
        val row = compose.onAllNodes(looks).onLast().fetchSemanticsNode()
        compose.runOnUiThread { row.config[SemanticsActions.ScrollBy].action!!.invoke(2000f, 0f) }
        settle(); shot("06-widgets-looks")
        tapText(s.reward(Reward.GOLD)); shot("06-widgets-gold")
        tapText(s.reward(Reward.SUNSET)); shot("06-widgets-sunset")
    }
}

class ShotsTest : Shots() {
    @Test fun detail() {
        start(light)
        model.link.value = android.net.Uri.parse("hod://habit/1"); settle(); shot("11-detail-quit")
        scroll(1); shot("12-detail-quit-2")
        scroll(1); shot("13-detail-quit-3")
        model.link.value = android.net.Uri.parse("hod://habit/3"); settle(); shot("14-detail-build")
        scroll(1); shot("15-detail-build-2")
    }

    @Test fun detailDark() {
        start(dark)
        model.link.value = android.net.Uri.parse("hod://habit/1"); settle(); shot("11-detail-quit")
        scroll(1); shot("12-detail-quit-2")
        model.link.value = android.net.Uri.parse("hod://habit/4"); settle(); shot("14-detail-build")
    }

    @Test fun sheets() {
        start(light)
        model.link.value = android.net.Uri.parse("hod://habit/1"); settle()
        scroll(5); shot("19-detail-quit-end")
        tapText(s.islipped); shot("16-slip")
        tapText(s.triggers[0]); tapText(s.restart); settle(); shot("24-after-slip")
    }

    @Test fun editor() {
        start(light)
        model.link.value = android.net.Uri.parse("hod://new"); settle(); shot("17-editor")
        scroll(1); shot("18-editor-2")
        scroll(1); shot("19-editor-3")
    }

    @Test fun sos() {
        start(light)
        model.link.value = android.net.Uri.parse("hod://sos/1"); settle(); shot("20-sos")
        settle(4000); shot("21-sos-later")
    }

    @Test fun always() {
        start(light)
        tapText(s.settings, last = true)
        tapText(s.always); shot("22-always")
    }

    @Test fun celebration() {
        start(light, celebrate = true); shot("23-celebration")
        assertEquals("white clock over the celebration", 1, nightPages.intValue)
        // One celebration per habit, each closed by its own tap.
        val waiting = runBlocking { app.repo.export() }.badges.filter { !it.seen }.distinctBy { it.habitId }.size
        repeat(waiting) { tapText(s.goOn) }
        assertEquals("the theme's own clock again", 0, nightPages.intValue)
        tapText(s.courage, last = true)
        assertEquals("white clock over the courage page", 1, nightPages.intValue)
    }

    @Test fun aLinkOpensItsTab() {
        app.prefs.update { light }
        s = Strings(light)
        model = AppModel(app)
        model.link.value = android.net.Uri.parse("hod://widgets")
        compose.mainClock.autoAdvance = false
        compose.setContent { Root(model) }
        settle()
        fun selected(title: String) = compose.onAllNodes(hasText(title) or hasContentDescription(title)).onLast().fetchSemanticsNode().config.getOrElseNullable(SemanticsProperties.Selected) { null }
        assertEquals(true, selected(s.widgets))
        model.link.value = android.net.Uri.parse("hod://home"); settle()
        assertEquals(true, selected(s.today))
        assertNull(model.link.value)
    }

    @Test fun onboarding() {
        start(Settings(theme = ThemeMode.LIGHT), demo = false)
        shot("30-onboarding-1"); tapText(s.next); shot("31-onboarding-2")
        tapText(s.next); tapText("سګرټ پرېښودل"); tapText("نسوار پرېښودل"); shot("32-onboarding-3")
        tapText(s.next); shot("33-onboarding-4")
        tapText(s.start); settle(3000); shot("34-first-day")
    }

    @Test fun empty() {
        start(light, demo = false); shot("35-empty")
        tapText(s.progress, last = true); shot("36-empty-progress")
    }

    @Test fun english() {
        start(light.copy(lang = Lang.EN, shamsi = false, currency = "$", name = "Ahmad")); shot("40-en-today")
        model.link.value = android.net.Uri.parse("hod://habit/1"); settle(); shot("41-en-detail")
    }

    @Test fun widgets() {
        val d = Demo(System.currentTimeMillis(), light)
        val data = Widgets.data(d.states, light, d.now)
        val k = 2.5f
        for (style in listOf(null, WidgetStyle.LIGHT, WidgetStyle.DARK, WidgetStyle.GLASS)) {
            val sheet = Bitmap.createBitmap((730 * k).toInt(), (760 * k).toInt(), Bitmap.Config.ARGB_8888)
            val c = Canvas(sheet)
            c.drawPaint(Paint().apply { shader = android.graphics.LinearGradient(0f, 0f, 0f, sheet.height.toFloat(), 0xFF5B7FD9.toInt(), 0xFFF2B8A0.toInt(), android.graphics.Shader.TileMode.CLAMP) })
            val spots = listOf(16f to 16f, 188f to 16f, 16f to 188f, 16f to 360f, 374f to 188f + 172f, 540f to 16f, 16f to 640f, 374f to 640f)
            val order = listOf(WidgetKind.COUNTER, WidgetKind.LIVE, WidgetKind.COURAGE, WidgetKind.TODAY, WidgetKind.JOURNEY, WidgetKind.RINGS, WidgetKind.WEEK, WidgetKind.PILL)
            order.zip(spots).forEach { (kind, at) ->
                val p = WidgetPainter.paint(app, kind, WidgetConfig(if (kind == WidgetKind.JOURNEY || kind == WidgetKind.WEEK) 3 else 1, style), data, kind.previewW.toFloat(), kind.previewH.toFloat(), k, 24f, false, stillClock = true)
                c.drawBitmap(p.bitmap, at.first * k, at.second * k, null)
            }
            File(dir, "50-widgets-${style?.name ?: "DEFAULT"}.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        // The pictures the launcher shows in its widget list; copied into drawable-nodpi by hand.
        for (kind in WidgetKind.entries) {
            val p = WidgetPainter.paint(app, kind, WidgetConfig(if (kind == WidgetKind.JOURNEY || kind == WidgetKind.WEEK) 3 else 1), data, kind.previewW.toFloat(), kind.previewH.toFloat(), 2f, 22f, false, stillClock = true)
            File(dir, "preview_${kind.name.lowercase()}.png").outputStream().use { p.bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        File(dir, "51-poster.png").outputStream().use { WidgetPainter.poster(app, d.states[0], 18, Strings(light)).compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
