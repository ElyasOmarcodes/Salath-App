package app.hod

import app.hod.data.Settings
import app.hod.domain.Attempt
import app.hod.domain.Coach
import app.hod.domain.DAY_MS
import app.hod.domain.EVERY_DAY
import app.hod.domain.Entry
import app.hod.domain.Habit
import app.hod.domain.HabitState
import app.hod.domain.HabitType
import app.hod.domain.Milestones
import app.hod.domain.NextStage
import app.hod.domain.Nudge
import app.hod.domain.Progress
import app.hod.domain.Rank
import app.hod.domain.Stage
import app.hod.domain.WeekGoal
import app.hod.widget.WidgetConfig
import app.hod.widget.WidgetKind
import app.hod.widget.Widgets
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What happens after a goal: the road must go on, whatever the number was. */
class StagesTest {
    private val zone = ZoneId.of("Asia/Kabul")
    private val now = LocalDateTime.parse("2026-12-28T12:00").atZone(zone).toInstant().toEpochMilli()
    private val today = LocalDate.parse("2026-12-28").toEpochDay()

    private fun quit(days: Int, goal: Int = 40, endless: Boolean = false, before: List<Int> = emptyList(), id: Long = 1, stages: List<Stage> = emptyList()): HabitState {
        val start = now - days * DAY_MS - 1000
        var end = start
        val runs = before.mapIndexed { i, n -> Attempt(i + 1L, id, end - n * DAY_MS, end).also { end = it.startAt } }
        return Progress.of(Habit(id, "q", HabitType.QUIT, "leaf", 0, start, start, goal, endless = endless), emptyList(), runs, 0, now, zone, stages)
    }

    /** One letter a day up to today: x done, . missed. */
    private fun build(days: String, goal: Int = 100, id: Long = 2, mask: Int = EVERY_DAY): HabitState {
        val first = today - days.length + 1
        val start = LocalDate.ofEpochDay(first).atStartOfDay(zone).toInstant().toEpochMilli()
        val entries = days.mapIndexedNotNull { i, c -> if (c == 'x') Entry(id, first + i, 1, 0) else null }
        return Progress.of(Habit(id, "b", HabitType.BUILD, "book", 0, start, start, goal, mask), entries, emptyList(), 0, now, zone)
    }

    @Test fun everyGoalLeadsSomewhere() {
        for (days in 1..3000) {
            val big = NextStage.big(days)
            val small = NextStage.small(days)
            assertTrue("$days → $big", big >= days + 4 && big <= maxOf(days * 3, 21))
            assertTrue("$days → $small", small > days && small < big)
        }
        assertEquals(180, NextStage.big(90))
        assertEquals(180, NextStage.big(100))
        assertEquals(365, NextStage.big(180))
        assertEquals(120, NextStage.small(90))
        assertEquals(21, NextStage.big(7))
        assertEquals(14, NextStage.small(7))
    }

    @Test fun theCountGoesOnPastTheGoal() {
        val x = quit(92, goal = 90)
        assertTrue(x.choosing)
        assertEquals(2, x.daysPastGoal)
        assertEquals(100, x.target)
        assertEquals(8, x.remaining)
        assertTrue(x.fraction > 0.9f && x.fraction < 0.94f)
        // Every later day still has something ahead of it.
        for (d in 90..2500 step 7) quit(d, goal = 90).let { assertTrue(it.target > it.days); assertTrue(it.remaining > 0) }
    }

    @Test fun anEndlessRoadAsksNoQuestions() {
        val x = quit(92, goal = 90, endless = true)
        assertFalse(x.choosing)
        assertEquals(100, x.target)
        // Before the goal, too, only the next milestone counts.
        assertEquals(21, quit(18, goal = 40, endless = true).target)
        assertEquals(40, quit(18, goal = 40).target)
    }

    @Test fun ranksCoverEveryDayAndNeverFall() {
        assertEquals(Rank.NEW, Rank.of(0))
        assertEquals(Rank.STRONG, Rank.of(90))
        assertEquals(Rank.STRONG, Rank.of(179))
        assertEquals(Rank.EVERLASTING, Rank.of(9999))
        assertNull(Rank.EVERLASTING.next)
        assertEquals(Rank.entries.map { it.days }.sorted(), Rank.entries.map { it.days })
        // Each camp is a milestone, so reaching one is always celebrated.
        assertTrue(Rank.entries.drop(1).all { it.days in Milestones.all })
        // Two days after a slip that ended ninety-five.
        assertEquals(Rank.STRONG, quit(2, before = listOf(95)).rank)
    }

    @Test fun theOldRecordIsSomethingToBeat() {
        val close = quit(26, before = listOf(28, 12))
        assertEquals(28, close.record)
        assertEquals(3, close.toRecord)
        assertFalse(close.onRecord)
        val past = quit(29, before = listOf(28))
        assertNull(past.toRecord)
        assertTrue(past.onRecord)
        // A first run has no record to chase, nor has a run of two days.
        assertNull(quit(5).toRecord)
        assertNull(quit(1, before = listOf(2)).toRecord)
        val b = build("xxxxx.xxx")
        assertEquals(5, b.record)
        assertEquals(3, b.toRecord)
        assertTrue(build("xxxx.xxxxx").onRecord)
    }

    @Test fun theCoachSaysTheMostImportantThing() {
        assertNull(Coach.pick(emptyList()))
        assertNull(Coach.pick(listOf(quit(10))))
        assertEquals(3, (Coach.pick(listOf(quit(26, goal = 90, before = listOf(28)))) as Nudge.Record).left)
        assertEquals(1, (Coach.pick(listOf(quit(39))) as Nudge.Near).left)
        // The open question goes before everything else, and is not asked every day.
        assertEquals(1, (Coach.pick(listOf(quit(39), quit(91, goal = 90, id = 3))) as Nudge.Choose).past)
        assertNull(Coach.pick(listOf(quit(92, goal = 90))))
        assertNull(Coach.pick(listOf(quit(91, goal = 90, endless = true))))
        assertTrue(Coach.pick(listOf(build("xxxxxx.."))) is Nudge.Return)
        assertNull(Coach.pick(listOf(build("xxxxxxx."))))
    }

    @Test fun theWeekAsksForOneFullDayMoreThanTheLast() {
        // 28 December is a Monday, the third day of its week; two weeks and three days are shown.
        val w = WeekGoal.of(listOf(build("xxx....xxxx...xx.")), today)
        assertEquals(4, w.before)
        assertEquals(5, w.target)
        assertEquals(2, w.done)
        assertFalse(w.met)
        assertEquals(7, w.days.size)
        assertEquals(listOf(null, null, null, null), w.days.drop(3))
        assertEquals(2, w.won)
        // Never more than a week, and a first week never more than it has left.
        assertEquals(7, WeekGoal.of(listOf(build("xxxxxxxxxxxxxxxxx")), today).target)
        assertEquals(3, WeekGoal.of(listOf(build("x")), today).target)
        assertNull(WeekGoal.of(listOf(build("x")), today).before)
        assertEquals(3, WeekGoal.of(emptyList(), today).target)
    }

    @Test fun stagesDoneAreKeptInOrder() {
        val x = quit(92, goal = 90, stages = listOf(Stage(1, 90, 5), Stage(1, 40, 3), Stage(7, 21, 1)))
        assertEquals(listOf(40, 90), x.stagesDone.map { it.goal })
    }

    @Test fun widgetsAreRepaintedOnlyWhenTheyWouldChange() {
        val d = Demo(now, Settings())
        fun print(at: Long, kind: WidgetKind) = Widgets.data(d.states.map { it.copy(now = at) }, Settings(), at).fingerprint(kind, WidgetConfig(1))
        for (kind in WidgetKind.entries) assertEquals("$kind", print(now, kind), print(now, kind))
        val other = Demo(now - DAY_MS, Settings())
        for (kind in listOf(WidgetKind.COUNTER, WidgetKind.LIVE, WidgetKind.JOURNEY, WidgetKind.PILL)) {
            val changed = d.states.map { if (it.habit.id == 1L) it.copy(days = it.days + 1) else it }
            assertNotEquals("$kind", print(now, kind), Widgets.data(changed, Settings(), now).fingerprint(kind, WidgetConfig(1)))
        }
        assertNotEquals(now, other.now)
    }
}
