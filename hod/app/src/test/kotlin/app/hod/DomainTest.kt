package app.hod

import app.hod.data.Settings
import app.hod.domain.Attempt
import app.hod.domain.CellState
import app.hod.domain.DAY_MS
import app.hod.domain.DayMark
import app.hod.domain.EVERY_DAY
import app.hod.domain.Entry
import app.hod.domain.Habit
import app.hod.domain.HabitType
import app.hod.domain.Milestones
import app.hod.domain.Progress
import app.hod.domain.Shamsi
import app.hod.domain.ShamsiDate
import app.hod.domain.epochDay
import app.hod.domain.weekIndex
import app.hod.engine.Due
import app.hod.engine.Planner
import app.hod.ui.screens.parseNumber
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainTest {
    private val kabul = ZoneId.of("Asia/Kabul")
    private fun at(text: String, zone: ZoneId = kabul) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()
    private fun day(text: String) = LocalDate.parse(text).toEpochDay()

    private fun quit(start: String, goal: Int = 40, zone: ZoneId = kabul) =
        Habit(1, "q", HabitType.QUIT, "leaf", 0, at(start, zone), at(start, zone), goal)

    private fun build(start: String, goal: Int = 10, target: Int = 1, mask: Int = EVERY_DAY, reminders: List<Int> = emptyList()) =
        Habit(2, "b", HabitType.BUILD, "book", 0, at("${start}T00:00"), at("${start}T00:00"), goal, mask, target, reminders = reminders)

    private fun done(vararg days: String, count: Int = 1) = days.map { Entry(2, day(it), count, 0) }

    @Test fun shamsiKnownDates() {
        fun check(g: String, y: Int, m: Int, d: Int) {
            assertEquals(g, ShamsiDate(y, m, d), Shamsi.fromEpochDay(day(g)))
            assertEquals(g, day(g), Shamsi.toEpochDay(y, m, d))
        }
        check("2026-12-28", 1405, 10, 7)
        check("2025-03-21", 1404, 1, 1)
        check("2025-03-20", 1403, 12, 30)
        check("2024-03-20", 1403, 1, 1)
        check("2026-03-21", 1405, 1, 1)
        check("1979-02-11", 1357, 11, 22)
        check("2000-01-01", 1378, 10, 11)
    }

    @Test fun shamsiRoundTripsForACentury() {
        for (d in day("1960-01-01")..day("2070-01-01")) {
            val s = Shamsi.fromEpochDay(d)
            assertEquals(d, Shamsi.toEpochDay(s.year, s.month, s.day))
            assertTrue(s.day in 1..Shamsi.monthLength(s.year, s.month))
        }
    }

    @Test fun weekStartsOnSaturday() {
        assertEquals(0, weekIndex(day("2026-12-26")))
        assertEquals(6, weekIndex(day("2026-12-25")))
        assertEquals(2, weekIndex(day("2026-12-28")))
    }

    @Test fun quitCountsFullDaysFromTheInstant() {
        val h = quit("2026-12-01T10:30")
        fun days(now: String) = Progress.of(h, emptyList(), emptyList(), 0, at(now), kabul).days
        assertEquals(0, days("2026-12-01T10:30"))
        assertEquals(0, days("2026-12-02T10:29"))
        assertEquals(1, days("2026-12-02T10:30"))
        assertEquals(27, days("2026-12-28T23:00"))
        assertEquals(0, days("2026-11-28T23:00"))
    }

    @Test fun quitKeepsTheBestRunAndTotal() {
        val h = quit("2026-12-20T00:00")
        val runs = listOf(
            Attempt(1, 1, at("2026-11-01T00:00"), at("2026-11-13T05:00")),
            Attempt(2, 1, at("2026-11-13T05:00"), at("2026-12-20T00:00")),
        )
        val x = Progress.of(h, emptyList(), runs, 0, at("2026-12-28T12:00"), kabul)
        assertEquals(8, x.days)
        assertEquals(36, x.best)
        assertEquals(8 + 12 + 36, x.totalCleanDays)
        assertEquals(DayMark.MISSED, x.mark(day("2026-12-20")))
        assertEquals(DayMark.DONE, x.mark(day("2026-12-21")))
        assertEquals(DayMark.DONE, x.mark(day("2026-11-20")))
        assertEquals(DayMark.BEFORE, x.mark(day("2026-10-20")))
        assertEquals(DayMark.FUTURE, x.mark(day("2026-12-29")))
    }

    @Test fun quitJourneyHasOneCellPerDay() {
        val x = Progress.of(quit("2026-12-20T08:00", goal = 40), emptyList(), emptyList(), 0, at("2026-12-28T12:00"), kabul)
        assertEquals(40, x.journey.size)
        assertEquals(8, x.journey.count { it.state == CellState.DONE })
        assertEquals(CellState.TODAY, x.journey[8].state)
        assertEquals(day("2027-01-29"), x.endDay)
        assertEquals(32, x.remaining)
    }

    @Test fun buildMissedDayMovesTheEndAndErasesNothing() {
        val h = build("2026-12-20", goal = 10)
        val x = Progress.of(h, done("2026-12-20", "2026-12-21", "2026-12-23", "2026-12-24", "2026-12-25", "2026-12-27"), emptyList(), 0, at("2026-12-28T12:00"), kabul)
        assertEquals(6, x.days)
        assertEquals(1, x.streak)
        assertEquals(3, x.best)
        assertEquals(2, x.journey.count { it.state == CellState.MISSED })
        assertEquals(12, x.journey.size)
        assertEquals(CellState.TODAY, x.journey[8].state)
        assertEquals(day("2026-12-31"), x.endDay)
    }

    @Test fun aGoalMetTodayOpensTheWayToTheNextMilestone() {
        val h = build("2026-12-27", goal = 2)
        val x = Progress.of(h, done("2026-12-27", "2026-12-28"), emptyList(), 0, at("2026-12-28T12:00"), kabul)
        assertTrue(x.goalReached)
        assertTrue(x.choosing)
        assertEquals(2, x.streak)
        // The count does not stop at the goal: three days come next.
        assertEquals(3, x.target)
        assertEquals(2 / 3f, x.fraction)
        assertEquals(1, x.remaining)
        assertEquals(3, x.journey.size)
        assertEquals(day("2026-12-29"), x.endDay)
        assertEquals(0, x.daysPastGoal)
    }

    @Test fun offDaysDoNotBreakAStreak() {
        // Saturday, Monday and Wednesday only.
        val h = build("2026-12-19", mask = 0b0010101)
        val x = Progress.of(h, done("2026-12-19", "2026-12-21", "2026-12-23", "2026-12-26"), emptyList(), 0, at("2026-12-28T12:00"), kabul)
        assertEquals(4, x.streak)
        assertEquals(DayMark.OFF, x.mark(day("2026-12-20")))
        assertTrue(x.scheduledToday)
        assertTrue(x.journey.all { weekIndex(it.day) in setOf(0, 2, 4) })
    }

    @Test fun partialDayIsNotDone() {
        val h = build("2026-12-27", target = 8)
        val x = Progress.of(h, done("2026-12-28", count = 5), emptyList(), 0, at("2026-12-28T12:00"), kabul)
        assertFalse(x.doneToday)
        assertEquals(0, x.days)
        assertEquals(5 / 8f, x.todayFraction)
        assertEquals(DayMark.PARTIAL, x.mark(day("2026-12-28")))
    }

    @Test fun habitWithNoDaysNeverHangs() {
        val x = Progress.of(build("2026-12-20", mask = 0), emptyList(), emptyList(), 0, at("2026-12-28T12:00"), kabul)
        assertTrue(x.journey.isEmpty())
        assertEquals(0, x.streak)
    }

    @Test fun milestones() {
        assertEquals(3, Milestones.next(1, 40))
        assertEquals(0, Milestones.previous(0, 40))
        assertEquals(45, Milestones.next(40, 45))
        assertEquals(1095, Milestones.next(1000, 40))
        assertEquals(1460, Milestones.next(1095, 40))
        assertEquals(listOf(1, 3, 5), Milestones.reached(6, 5))
    }

    private val quiet = Settings(courage = false, evening = false, quoteHours = 24)

    @Test fun plannerFindsEveryEventOnce() {
        val s = Settings(courageTimes = listOf(8 * 60, 17 * 60), eveningAt = 21 * 60, quoteHours = 6)
        val h = Progress.of(build("2026-12-20", reminders = listOf(7 * 60 + 15)), emptyList(), emptyList(), 0, at("2026-12-28T12:00"), kabul)
        val q = Progress.of(quit("2026-12-20T10:30"), emptyList(), emptyList(), 0, at("2026-12-28T12:00"), kabul)
        val all = Planner.between(at("2026-12-27T23:59"), at("2026-12-28T23:59"), listOf(h, q), s, kabul)
        assertEquals(1, all.count { it is Due.Midnight })
        assertEquals(3, all.count { it is Due.QuoteTurn })
        assertEquals(listOf(at("2026-12-28T08:00"), at("2026-12-28T17:00")), all.filterIsInstance<Due.Courage>().map { it.at })
        assertEquals(listOf(at("2026-12-28T07:15")), all.filterIsInstance<Due.Reminder>().map { it.at })
        assertEquals(listOf(Due.DayTurn(at("2026-12-28T10:30"), 1, 8)), all.filterIsInstance<Due.DayTurn>())
        assertEquals(1, all.count { it is Due.Evening })
        assertEquals(listOf(at("2026-12-28T18:30")), all.filterIsInstance<Due.Coach>().map { it.at })
        assertEquals(all.sortedBy { it.at }, all)
    }

    @Test fun plannerStepsThroughTheDayWithoutRepeating() {
        val s = Settings()
        var now = at("2026-12-28T00:00")
        var steps = 0
        while (now < at("2026-12-29T00:00")) {
            val next = Planner.next(now, emptyList(), s, kabul)
            assertTrue(next > now)
            now = next
            steps++
        }
        // 06, 08, 12, 17, 18, the coach at 18:30, 21 and midnight.
        assertEquals(8, steps)
    }

    @Test fun plannerSkipsUnscheduledDays() {
        val monday = 1 shl 2
        val h = Progress.of(build("2026-12-20", mask = monday, reminders = listOf(60)), emptyList(), emptyList(), 0, at("2026-12-28T12:00"), kabul)
        val week = Planner.between(at("2026-12-26T00:00"), at("2027-01-02T00:00"), listOf(h), quiet, kabul)
        assertEquals(listOf(at("2026-12-28T01:00")), week.filterIsInstance<Due.Reminder>().map { it.at })
    }

    @Test fun plannerSurvivesDaylightSaving() {
        val berlin = ZoneId.of("Europe/Berlin")
        // 02:30 does not exist on this night.
        val h = Progress.of(build("2026-03-20", reminders = listOf(150)), emptyList(), emptyList(), 0, at("2026-03-28T12:00", berlin), berlin)
        val r = Planner.between(at("2026-03-28T12:00", berlin), at("2026-03-30T12:00", berlin), listOf(h), quiet, berlin).filterIsInstance<Due.Reminder>()
        assertEquals(2, r.size)
        val q = Progress.of(quit("2026-03-28T12:00", zone = berlin), emptyList(), emptyList(), 0, at("2026-03-29T13:00", berlin), berlin)
        assertEquals(1, q.days)
        assertEquals(DAY_MS, q.elapsedMs)
    }

    @Test fun numbersInAnyDigits() {
        assertEquals(120.0, parseNumber("120"), 0.0)
        assertEquals(120.0, parseNumber("۱۲۰"), 0.0)
        assertEquals(12.5, parseNumber("١٢.٥"), 0.0)
        assertEquals(0.0, parseNumber(""), 0.0)
        assertEquals(0.0, parseNumber("-4"), 0.0)
        assertEquals(0.0, parseNumber("abc"), 0.0)
    }

    @Test fun epochDayUsesTheLocalDate() {
        assertEquals(day("2026-12-28"), epochDay(at("2026-12-28T00:10"), kabul))
        assertEquals(day("2026-12-27"), epochDay(at("2026-12-28T00:10"), ZoneId.of("UTC")))
    }
}
