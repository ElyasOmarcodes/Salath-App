package app.hod.engine

import app.hod.data.Settings
import app.hod.domain.DAY_MS
import app.hod.domain.HabitState
import app.hod.domain.epochDay
import app.hod.domain.isScheduled
import java.time.LocalDate
import java.time.ZoneId

/** Something the app has to do at a known instant. */
sealed interface Due {
    val at: Long

    data class Reminder(override val at: Long, val habitId: Long) : Due
    /** A habit being quit completes its [days]th full day. */
    data class DayTurn(override val at: Long, val habitId: Long, val days: Int) : Due
    data class Midnight(override val at: Long) : Due
    data class Courage(override val at: Long, val slot: Int) : Due
    data class Evening(override val at: Long) : Due
    data class Coach(override val at: Long) : Due
    data class QuoteTurn(override val at: Long) : Due
}

/**
 * Works out every event from the habits and settings alone.
 *
 * One alarm is armed for the next event; when it fires, everything between the
 * last tick and now is handled. A late or lost alarm therefore delays an event
 * and never drops it.
 */
object Planner {
    fun between(from: Long, to: Long, habits: List<HabitState>, s: Settings, zone: ZoneId): List<Due> {
        if (to <= from) return emptyList()
        val out = mutableListOf<Due>()
        fun offer(due: Due) { if (due.at > from && due.at <= to) out += due }

        for (day in epochDay(from, zone)..epochDay(to, zone)) {
            val date = LocalDate.ofEpochDay(day)
            fun at(minute: Int) = date.atTime(minute / 60 % 24, minute % 60).atZone(zone).toInstant().toEpochMilli()

            offer(Due.Midnight(date.atStartOfDay(zone).toInstant().toEpochMilli()))
            for (hour in s.quoteHours until 24 step s.quoteHours) offer(Due.QuoteTurn(at(hour * 60)))
            if (s.courage) s.courageTimes.forEachIndexed { i, m -> offer(Due.Courage(at(m), i)) }
            if (s.evening) offer(Due.Evening(at(s.eveningAt)))
            if (s.coach) offer(Due.Coach(at(s.coachAt)))
            for (h in habits) {
                if (!h.isQuit && !h.habit.isScheduled(day)) continue
                for (m in h.habit.reminders) offer(Due.Reminder(at(m), h.habit.id))
            }
        }
        for (h in habits) {
            if (!h.isQuit) continue
            val start = h.habit.startAt
            var n = Math.floorDiv(from - start, DAY_MS) + 1
            if (n < 1) n = 1
            while (start + n * DAY_MS <= to) {
                offer(Due.DayTurn(start + n * DAY_MS, h.habit.id, n.toInt()))
                n++
            }
        }
        return out.sortedBy { it.at }
    }

    /** Midnight is always within the window, so there is always a next event. */
    fun next(after: Long, habits: List<HabitState>, s: Settings, zone: ZoneId): Long =
        between(after, after + 26 * 3_600_000L, habits, s, zone).first().at
}
