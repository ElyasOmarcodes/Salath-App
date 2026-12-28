package app.hod

import android.app.AlarmManager
import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.hod.data.Backup
import app.hod.data.HodDb
import app.hod.data.Prefs
import app.hod.data.Settings
import app.hod.domain.DAY_MS
import app.hod.domain.Habit
import app.hod.domain.HabitType
import app.hod.domain.Nudge
import app.hod.domain.WeekGoal
import app.hod.engine.ActionReceiver
import app.hod.engine.Due
import app.hod.engine.Notifier
import app.hod.widget.WidgetConfig
import app.hod.widget.WidgetKind
import app.hod.widget.WidgetPainter
import app.hod.widget.WidgetStore
import app.hod.widget.WidgetStyle
import app.hod.widget.Widgets
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** The real app object with its real database, alarms, notifications and widgets. */
@RunWith(RobolectricTestRunner::class)
class AppTest {
    private val app: HodApp get() = ApplicationProvider.getApplicationContext()
    private val context: Context get() = app

    @Before fun ready() {
        app.prefs.update { it.copy(onboarded = true) }
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun demo() = Demo(System.currentTimeMillis(), app.prefs.current).also { runBlocking { app.repo.import(it.backup) } }

    private fun waitUntil(what: String, ok: () -> Boolean) {
        repeat(100) { if (ok()) return else Thread.sleep(50) }
        throw AssertionError("Timed out: $what")
    }

    @Test fun backupRoundTrip() = runBlocking {
        val d = demo()
        val text = app.repo.export().toJson()
        val b = Backup.parse(text)!!
        assertEquals(d.habits, b.habits)
        assertEquals(d.entries.toSet(), b.entries.toSet())
        assertEquals(d.attempts, b.attempts)
        assertEquals(d.wins.toSet(), b.wins.toSet())
        assertNull(Backup.parse("{}"))
        assertNull(Backup.parse("not json"))
        assertNull(Backup.parse("""{"app":"app.hod","habits":[{"id":1}]}"""))
    }

    @Test fun tapFillsThenClears() = runBlocking {
        val id = app.repo.save(Habit(name = "w", type = HabitType.BUILD, icon = "drop", color = 2, startAt = System.currentTimeMillis(), createdAt = 0, goalDays = 5, target = 2))
        suspend fun count() = app.repo.snapshot().first { it.habit.id == id }.todayCount
        app.repo.tap(id); assertEquals(1, count())
        app.repo.tap(id); assertEquals(2, count())
        app.repo.tap(id); assertEquals(0, count())
        app.repo.complete(id); app.repo.complete(id); assertEquals(2, count())
    }

    /** Phones that already have the first version keep everything when the new one opens their database. */
    @Test fun theFirstDatabaseIsCarriedOver() = runBlocking {
        val schema = org.json.JSONObject(File("schemas/app.hod.data.HodDb/1.json").readText()).getJSONObject("database")
        val file = context.getDatabasePath("old.db").apply { parentFile!!.mkdirs(); delete() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val tables = schema.getJSONArray("entities")
            for (i in 0 until tables.length()) {
                val t = tables.getJSONObject(i)
                val name = t.getString("tableName")
                db.execSQL(t.getString("createSql").replace("\${TABLE_NAME}", name))
                val indices = t.optJSONArray("indices") ?: continue
                for (k in 0 until indices.length()) db.execSQL(indices.getJSONObject(k).getString("createSql").replace("\${TABLE_NAME}", name))
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.execSQL("INSERT INTO habit (id,name,type,icon,color,startAt,createdAt,goalDays,daysMask,target,unit,reminders,why,costPerDay,sort,archived) VALUES (7,'old','QUIT','leaf',2,1000,1000,90,127,1,'','','why',2.5,0,0)")
            db.execSQL("INSERT INTO badge (habitId,days,at,seen) VALUES (7,21,5,1)")
            db.version = 1
        }
        val db = Room.databaseBuilder(context, HodDb::class.java, "old.db").build()
        val h = db.dao().habitsNow().single()
        assertEquals("old", h.name)
        assertEquals(90, h.goalDays)
        assertFalse(h.endless)
        assertEquals(21, db.dao().badgesNow().single().days)
        assertTrue(db.dao().stagesNow().isEmpty())
        db.close()
    }

    @Test fun aBackupOfTheFirstVersionStillOpens() {
        val o = org.json.JSONObject(Demo(System.currentTimeMillis(), Settings()).backup.toJson())
        o.put("version", 1).remove("stages")
        o.getJSONArray("habits").let { a -> for (i in 0 until a.length()) a.getJSONObject(i).remove("endless") }
        val b = Backup.parse(o.toString())!!
        assertEquals(6, b.habits.size)
        assertTrue(b.stages.isEmpty() && b.habits.none { it.endless })
    }

    @Test fun aGoalThatIsMetLeadsToTheNextOne() {
        runBlocking { app.repo.import(Demo(System.currentTimeMillis(), Settings()).met) }
        fun x() = runBlocking { app.repo.snapshot().first { it.habit.id == 1L } }
        assertTrue(x().choosing)
        val fresh = runBlocking { app.repo.recordBadges() }
        assertEquals(90, fresh.single { it.habitId == 1L && !it.seen }.days)
        assertEquals(listOf(40, 90), x().stagesDone.map { it.goal })

        app.notifier.milestone(x(), 90)
        val shade = shadowOf(context.getSystemService(NotificationManager::class.java))
        // By its name: the app's own ticks may be posting others at the same time.
        val n = shade.getNotification("milestone", 1)
        assertEquals("hod://next/1", shadowOf(n.contentIntent).savedIntent.dataString)
        assertEquals(2, n.actions.size)

        // Accepted from the shade: the next stage begins, days and marks stay.
        n.actions[0].actionIntent.send()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        waitUntil("next stage") { x().goal == 180 }
        assertEquals(90, x().days)
        assertFalse(x().choosing)
        assertEquals(90, x().remaining)
        assertEquals(listOf(40, 90), x().stagesDone.map { it.goal })

        // Pressing the old notification again must not push the goal further.
        context.sendBroadcast(ActionReceiver.intent(context, ActionReceiver.NEXT_STAGE, 1))
        shadowOf(android.os.Looper.getMainLooper()).idle()
        Thread.sleep(300)
        assertEquals(180, x().goal)

        runBlocking { app.repo.goEndless(1) }
        assertTrue(x().habit.endless)
        assertEquals(100, x().target)
        runBlocking { app.repo.setGoal(1, 120) }
        assertFalse(x().habit.endless)
        assertEquals(120, x().target)
        runBlocking { app.repo.delete(1); assertTrue(app.repo.export().stages.none { it.habitId == 1L }) }
    }

    @Test fun slipClosesTheRunAndStartsANewOne() = runBlocking {
        demo()
        val before = app.repo.snapshot().first { it.habit.id == 1L }
        app.repo.slip(1, System.currentTimeMillis(), "x")
        val after = app.repo.snapshot().first { it.habit.id == 1L }
        assertEquals(18, before.days)
        assertEquals(0, after.days)
        assertEquals(maxOf(before.best, 18), after.best)
        assertEquals(before.attempts.size + 1, after.attempts.size)
        // A slip can not be dated before the run it ends.
        app.repo.slip(1, 0, "y")
        assertTrue(app.repo.snapshot().first { it.habit.id == 1L }.habit.startAt >= after.habit.startAt)
    }

    @Test fun onlyTheFurthestNewMilestoneIsCelebrated() = runBlocking {
        val id = app.repo.save(Habit(name = "q", type = HabitType.QUIT, icon = "leaf", color = 2, startAt = System.currentTimeMillis() - 8 * DAY_MS, createdAt = 0, goalDays = 40))
        assertTrue(app.repo.export().badges.filter { it.habitId == id }.let { b -> b.map { it.days } == listOf(1, 3, 7) && b.all { it.seen } })
        demo()
        val fresh = app.repo.recordBadges()
        assertEquals(listOf(21), fresh.filter { it.habitId == 1L && !it.seen }.map { it.days })
        assertTrue(app.repo.recordBadges().isEmpty())
    }

    @Test fun tickArmsTheNextAlarmAndRefreshesWidgets() = runBlocking {
        demo()
        app.engine.tick()
        val alarm = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms
        assertTrue(alarm.any { it.triggerAtMs > System.currentTimeMillis() - 1000 && it.triggerAtMs < System.currentTimeMillis() + DAY_MS })
        assertTrue(WidgetStore(context).lastRefresh > 0)
        assertTrue(app.prefs.lastTick > 0)
    }

    @Test fun aLateTickStillDeliversWhatCameDue() = runBlocking {
        demo()
        val now = java.time.LocalTime.now()
        val minute = (now.hour * 60 + now.minute + 1435) % 1440
        app.prefs.update { it.copy(courageTimes = listOf(minute)) }
        app.prefs.lastTick = System.currentTimeMillis() - 2 * 3_600_000
        app.engine.tick()
        val shown = shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications
        assertTrue(shown.any { it.channelId == Notifier.COURAGE })
    }

    @Test fun widgetsOfEveryKindCanBePlaced() = runBlocking {
        demo()
        val shadow = shadowOf(AppWidgetManager.getInstance(context))
        for (kind in WidgetKind.entries) {
            val name = Widgets.component(context, kind)
            // Declared in the manifest with its sizes, or the launcher would never list it.
            val info = context.packageManager.getReceiverInfo(name, android.content.pm.PackageManager.GET_META_DATA)
            assertTrue(info.metaData.getInt(AppWidgetManager.META_DATA_APPWIDGET_PROVIDER) != 0)
            val id = shadow.createWidget(Class.forName(name.className).asSubclass(android.appwidget.AppWidgetProvider::class.java), R.layout.widget_initial)
            assertTrue(id > 0)
        }
        app.engine.tick()
        waitUntil("lastRefresh") { WidgetStore(context).lastRefresh > 0 }
    }

    @Test fun actionReceiverHandlesWidgetTaps() {
        demo()
        fun count(id: Long) = runBlocking { app.repo.snapshot().first { it.habit.id == id }.todayCount }
        assertEquals(5, count(4))
        context.sendBroadcast(ActionReceiver.intent(context, ActionReceiver.TOGGLE, 4))
        shadowOf(android.os.Looper.getMainLooper()).idle()
        waitUntil("toggle") { count(4) == 6 }
        context.sendBroadcast(ActionReceiver.intent(context, ActionReceiver.NEXT_QUOTE, 77))
        shadowOf(android.os.Looper.getMainLooper()).idle()
        waitUntil("quote") { WidgetStore(context).get(77).quoteShift == 1 }
    }

    @Test fun everyNotificationBuilds() {
        val d = demo()
        app.notifier.channels()
        d.states.forEach { app.notifier.reminder(it) }
        app.notifier.milestone(d.states[0], 18)
        app.notifier.evening(d.states.filter { !it.isQuit })
        app.notifier.record(d.states[0])
        app.notifier.stageBegun(d.states[1])
        for (n in listOf(Nudge.Choose(d.states[0], 1), Nudge.Record(d.states[0], 3), Nudge.Near(d.states[2], 1), Nudge.Return(d.states[3]))) app.notifier.nudge(n)
        app.notifier.week(WeekGoal.of(d.states, d.states[0].today))
        for (h in 0..3) app.notifier.courage(Due.Courage(System.currentTimeMillis() + h * DAY_MS, h), d.states)
        assertNotNull(app.notifier.guard(emptyList()))
        d.states.forEach { assertNotNull(app.notifier.guard(listOf(it))) }
        assertTrue(shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications.size >= 8)
    }

    @Test fun widgetsPaintAtAnySizeInAnyStyle() {
        val d = Demo(System.currentTimeMillis(), Settings())
        val sizes = listOf(110f to 40f, 158f to 158f, 338f to 78f, 338f to 158f, 338f to 380f, 700f to 90f, 57f to 57f)
        for (states in listOf(d.states, d.states.take(1), emptyList())) {
            val data = Widgets.data(states, Settings(), d.now)
            for (kind in WidgetKind.entries) for (style in WidgetStyle.entries) for ((w, h) in sizes) {
                val p = WidgetPainter.paint(context, kind, WidgetConfig(1, style), data, w, h, 1f, 24f, false)
                assertEquals(w.toInt(), p.bitmap.width)
                assertTrue("$kind $w×$h", p.zones.size <= 8)
                assertFalse(p.description.isBlank())
            }
        }
    }

    @Test fun settingsSurviveARestart() {
        val wanted = Settings(onboarded = true, name = "x", glass = 0.8f, courageTimes = listOf(60, 90), quoteHours = 3, favorites = setOf(2, 5), guard = false)
        app.prefs.update { wanted }
        assertEquals(wanted, Prefs(context).current)
        app.prefs.update { it.copy(courageTimes = emptyList(), favorites = emptySet()) }
        assertEquals(emptyList<Int>(), Prefs(context).current.courageTimes)
    }

    @Test fun shortcutsPointAtTheApp() {
        val x = context.resources.getXml(R.xml.shortcuts)
        val uris = mutableListOf<String>()
        while (x.next() != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
            if (x.eventType != org.xmlpull.v1.XmlPullParser.START_TAG || x.name != "intent") continue
            val android = "http://schemas.android.com/apk/res/android"
            uris += x.getAttributeValue(android, "data")
            val target = Intent(Intent.ACTION_VIEW).setClassName(x.getAttributeValue(android, "targetPackage"), x.getAttributeValue(android, "targetClass"))
            assertNotNull(context.packageManager.resolveActivity(target, 0))
        }
        assertEquals(listOf("hod://sos/0", "hod://new"), uris)
    }
}
