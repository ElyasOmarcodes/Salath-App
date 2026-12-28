package app.hod

import app.hod.core.Strings
import app.hod.data.Backup
import app.hod.data.Settings
import app.hod.domain.Attempt
import app.hod.domain.DAY_MS
import app.hod.domain.Entry
import app.hod.domain.Habit
import app.hod.domain.HabitType
import app.hod.domain.Progress
import app.hod.domain.Stage
import app.hod.domain.Templates
import app.hod.domain.Win
import app.hod.domain.epochDay
import java.time.LocalDate
import java.time.ZoneId

/** A believable life of six habits, relative to [now]. */
class Demo(val now: Long, settings: Settings) {
    private val s = Strings(settings)
    private val zone = ZoneId.systemDefault()
    private val today = epochDay(now, zone)
    private fun midnight(day: Long) = LocalDate.ofEpochDay(day).atStartOfDay(zone).toInstant().toEpochMilli()

    private fun habit(id: Long, template: Int, startAt: Long, goal: Int, cost: Double = 0.0, why: String = "", reminders: List<Int> = emptyList(), mask: Int = 127): Habit {
        val t = Templates.all[template]
        return Habit(id, s.name(t), t.type, t.icon, t.color, startAt, startAt, goal, mask, t.target, s.unit(t), reminders, why, cost, id.toInt())
    }

    val habits = listOf(
        habit(1, 0, now - 18 * DAY_MS - 5 * 3_600_000 - 754_000, 40, 120.0, if (s.rtl) "د خپلو ماشومانو لپاره غواړم روغ واوسم." else "I want to stay healthy for my children."),
        habit(2, 2, now - 5 * DAY_MS - 9 * 3_600_000, 21),
        habit(3, 12, midnight(today - 35), 40, reminders = listOf(5 * 60 + 30)),
        habit(4, 16, midnight(today - 26), 30),
        habit(5, 14, midnight(today - 12), 60),
        habit(6, 15, midnight(today - 20), 30, mask = 0b0010101),
    )

    val entries = buildList {
        fun fill(id: Long, back: Int, count: Int, skip: Set<Int>) { for (i in 1..back) if (i !in skip) add(Entry(id, today - i, count, now)) }
        fill(3, 35, 5, setOf(20, 28)); add(Entry(3, today, 3, now))
        fill(4, 26, 8, setOf(4, 11, 12, 19)); add(Entry(4, today, 5, now)); add(Entry(4, today - 4, 3, now))
        fill(5, 12, 1, setOf(7)); add(Entry(5, today, 1, now))
        fill(6, 20, 1, setOf(1, 9))
    }

    val attempts = listOf(
        Attempt(1, 1, now - 60 * DAY_MS, now - 47 * DAY_MS, s.triggers[1]),
        Attempt(2, 1, now - 47 * DAY_MS, habits[0].startAt, s.triggers[0]),
    )
    val wins = List(7) { Win(it + 1L, 1, now - it * 40 * 3_600_000L) }

    val backup = Backup(habits, entries, attempts, wins, emptyList())
    /** The same life later on: the first goal, ninety days, was met this morning after two shorter runs. */
    val met = Backup(
        habits.map { if (it.id == 1L) it.copy(startAt = now - 90 * DAY_MS - 5 * 3_600_000, goalDays = 90) else it }, entries,
        listOf(Attempt(1, 1, now - 170 * DAY_MS, now - 142 * DAY_MS), Attempt(2, 1, now - 142 * DAY_MS, now - 90 * DAY_MS - 5 * 3_600_000)), wins, emptyList(),
        listOf(Stage(1, 40, now - 50 * DAY_MS)),
    )

    val states = habits.map { h -> Progress.of(h, entries, attempts, wins.count { it.habitId == h.id }, now, zone) }

    init { check(habits.take(2).all { it.type == HabitType.QUIT }) }
}
