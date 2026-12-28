package app.hod.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

const val DAY_MS = 86_400_000L

enum class CellState { DONE, MISSED, TODAY, FUTURE }

/** One square of the journey map. [day] is the local epoch day it stands for. */
data class JourneyCell(val index: Int, val day: Long, val state: CellState)

enum class DayMark { DONE, PARTIAL, MISSED, OFF, FUTURE, BEFORE }

fun epochDay(millis: Long, zone: ZoneId): Long =
    Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toEpochDay()

/** Saturday = 0 … Friday = 6. */
fun weekIndex(epochDay: Long): Int = (LocalDate.ofEpochDay(epochDay).dayOfWeek.value + 1) % 7

fun Habit.isScheduled(epochDay: Long): Boolean = daysMask and (1 shl weekIndex(epochDay)) != 0

object Milestones {
    val all = listOf(1, 3, 7, 14, 21, 30, 40, 60, 90, 100, 180, 270, 365, 500, 730, 1000)

    fun forGoal(goal: Int): List<Int> = (all + goal).distinct().sorted()

    /** The first milestone still ahead, or a further full year once the list runs out. */
    fun next(days: Int, goal: Int): Int =
        forGoal(goal).firstOrNull { it > days } ?: ((days / 365 + 1) * 365)

    fun previous(days: Int, goal: Int): Int = forGoal(goal).lastOrNull { it <= days } ?: 0

    fun reached(days: Int, goal: Int): List<Int> = forGoal(goal).filter { it <= days }
}

/** Everything a screen, a widget or a notification needs to know about one habit at one instant. */
data class HabitState(
    val habit: Habit,
    val now: Long,
    val today: Long,
    val startDay: Long,
    /** QUIT: full days since the last slip. BUILD: days completed since the journey began. */
    val days: Int,
    val streak: Int,
    val best: Int,
    val todayCount: Int,
    val entries: Map<Long, Int>,
    val attempts: List<Attempt>,
    val wins: Int,
    val zone: ZoneId,
) {
    val isQuit get() = habit.type == HabitType.QUIT
    val goal get() = habit.goalDays.coerceAtLeast(1)
    val scheduledToday get() = isQuit || habit.isScheduled(today)
    val doneToday get() = isQuit || todayCount >= habit.target
    val elapsedMs get() = (now - habit.startAt).coerceAtLeast(0)

    /** Progress to the goal, counting the running day of a QUIT habit continuously. */
    val fraction: Float
        get() = if (isQuit) (elapsedMs.toDouble() / (goal * DAY_MS.toDouble())).coerceIn(0.0, 1.0).toFloat()
        else (days.toFloat() / goal).coerceIn(0f, 1f)

    val todayFraction: Float
        get() = if (isQuit) ((elapsedMs % DAY_MS).toFloat() / DAY_MS)
        else (todayCount.toFloat() / habit.target.coerceAtLeast(1)).coerceIn(0f, 1f)

    val goalReached get() = days >= goal
    val remaining get() = (goal - days).coerceAtLeast(0)
    val nextMilestone get() = Milestones.next(days, goal)

    /** Progress from the last milestone to the next one. */
    val milestoneFraction: Float
        get() {
            val from = Milestones.previous(days, goal)
            val done = if (isQuit) elapsedMs.toDouble() / DAY_MS else days.toDouble()
            return ((done - from) / (nextMilestone - from)).coerceIn(0.0, 1.0).toFloat()
        }

    val saved: Double get() = habit.costPerDay * elapsedMs / DAY_MS

    /** Clean days across every run, not only the current one. */
    val totalCleanDays: Int
        get() = if (isQuit) days + attempts.sumOf { ((it.endAt - it.startAt) / DAY_MS).toInt() } else days

    /** The day the goal is met if nothing is missed from here on. */
    val endDay: Long by lazy(LazyThreadSafetyMode.NONE) {
        if (isQuit) startDay + goal
        else if (goalReached) today
        else journey.lastOrNull()?.day ?: today
    }

    /**
     * The map from day 1 to the goal. A missed day of a BUILD habit does not erase
     * anything: it stays on the map and the road grows by one day instead.
     */
    val journey: List<JourneyCell> by lazy(LazyThreadSafetyMode.NONE) {
        if (isQuit) {
            List(goal) { i ->
                JourneyCell(
                    i, startDay + i,
                    when {
                        i < days -> CellState.DONE
                        i == days -> CellState.TODAY
                        else -> CellState.FUTURE
                    },
                )
            }
        } else {
            buildList {
                var done = 0
                var day = startDay
                while (day <= today && done < goal) {
                    val isDone = (entries[day] ?: 0) >= habit.target
                    if (isDone || habit.isScheduled(day)) {
                        add(
                            JourneyCell(
                                size, day,
                                when {
                                    isDone -> CellState.DONE
                                    day == today -> CellState.TODAY
                                    else -> CellState.MISSED
                                },
                            ),
                        )
                        if (isDone) done++
                    }
                    day++
                }
                var pending = goal - done - (if (lastOrNull()?.state == CellState.TODAY) 1 else 0)
                if (habit.daysMask and EVERY_DAY == 0) pending = 0
                while (pending > 0) {
                    if (habit.isScheduled(day)) {
                        add(JourneyCell(size, day, CellState.FUTURE))
                        pending--
                    }
                    day++
                }
            }
        }
    }

    fun mark(day: Long): DayMark = when {
        day > today -> DayMark.FUTURE
        isQuit -> {
            val slipped = attempts.any { a -> dayOf(a.endAt) == day }
            when {
                slipped -> DayMark.MISSED
                day >= startDay -> DayMark.DONE
                attempts.any { a -> day in dayOf(a.startAt)..dayOf(a.endAt) } -> DayMark.DONE
                else -> DayMark.BEFORE
            }
        }
        (entries[day] ?: 0) >= habit.target -> DayMark.DONE
        (entries[day] ?: 0) > 0 -> DayMark.PARTIAL
        day < startDay -> DayMark.BEFORE
        !habit.isScheduled(day) -> DayMark.OFF
        day == today -> DayMark.FUTURE
        else -> DayMark.MISSED
    }

    private fun dayOf(millis: Long) = epochDay(millis, zone)
}

object Progress {
    fun of(
        habit: Habit,
        entries: List<Entry>,
        attempts: List<Attempt>,
        wins: Int,
        now: Long,
        zone: ZoneId,
    ): HabitState {
        val today = epochDay(now, zone)
        val startDay = epochDay(habit.startAt, zone)
        val mine = entries.filter { it.habitId == habit.id }.associate { it.day to it.count }
        val runs = attempts.filter { it.habitId == habit.id }.sortedByDescending { it.endAt }

        return if (habit.type == HabitType.QUIT) {
            val days = ((now - habit.startAt).coerceAtLeast(0) / DAY_MS).toInt()
            val bestRun = runs.maxOfOrNull { ((it.endAt - it.startAt) / DAY_MS).toInt() } ?: 0
            HabitState(habit, now, today, startDay, days, days, maxOf(days, bestRun), 0, mine, runs, wins, zone)
        } else {
            val done = mine.filterValues { it >= habit.target }.keys.filter { it in startDay..today }
            HabitState(
                habit, now, today, startDay,
                days = done.size,
                streak = streak(habit, done.toSet(), today),
                best = best(habit, done.toSet(), startDay, today),
                todayCount = mine[today] ?: 0,
                entries = mine, attempts = runs, wins = wins, zone = zone,
            )
        }
    }

    /** Consecutive completed days ending today; an unfinished today does not break it. */
    fun streak(habit: Habit, done: Set<Long>, today: Long): Int {
        if (habit.daysMask and EVERY_DAY == 0) return done.size
        val first = done.minOrNull() ?: return 0
        var n = 0
        var day = today
        if (day !in done) day--
        while (day >= first) {
            if (day in done) n++ else if (habit.isScheduled(day)) break
            day--
        }
        return n
    }

    fun best(habit: Habit, done: Set<Long>, startDay: Long, today: Long): Int {
        var best = 0
        var run = 0
        for (day in startDay..today) {
            if (day in done) best = maxOf(best, ++run) else if (habit.isScheduled(day) && day != today) run = 0
        }
        return best
    }
}
