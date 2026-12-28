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

/** Average completion across everything that asked for something that day; null when nothing did. */
fun dayFraction(states: List<HabitState>, day: Long): Float? {
    var sum = 0f
    var n = 0
    for (x in states) {
        val part = when {
            day > x.today -> null
            x.isQuit -> when (x.mark(day)) { DayMark.DONE -> 1f; DayMark.MISSED -> 0f; else -> null }
            day < x.startDay || !x.habit.isScheduled(day) -> null
            else -> ((x.entries[day] ?: 0).toFloat() / x.habit.target).coerceAtMost(1f)
        } ?: continue
        sum += part
        n++
    }
    return if (n == 0) null else sum / n
}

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
    /** The best run before the present one; what there is to beat. */
    val record: Int = 0,
    val stages: List<Stage> = emptyList(),
) {
    val isQuit get() = habit.type == HabitType.QUIT
    val goal get() = habit.goalDays.coerceAtLeast(1)
    val scheduledToday get() = isQuit || habit.isScheduled(today)
    val doneToday get() = isQuit || todayCount >= habit.target
    val elapsedMs get() = (now - habit.startAt).coerceAtLeast(0)

    val goalReached get() = days >= goal

    /** The goal is met and the person has not said yet where to go from here. */
    val choosing get() = goalReached && !habit.endless

    /** What the count is on its way to. Meeting the goal never stops it: the next milestone takes over. */
    val target get() = if (goalReached || habit.endless) Milestones.next(days, goal) else goal

    /** Progress to the target, counting the running day of a QUIT habit continuously. */
    val fraction: Float
        get() = if (isQuit) (elapsedMs.toDouble() / (target * DAY_MS.toDouble())).coerceIn(0.0, 1.0).toFloat()
        else (days.toFloat() / target).coerceIn(0f, 1f)

    val todayFraction: Float
        get() = if (isQuit) ((elapsedMs % DAY_MS).toFloat() / DAY_MS)
        else (todayCount.toFloat() / habit.target.coerceAtLeast(1)).coerceIn(0f, 1f)

    val remaining get() = (target - days).coerceAtLeast(0)
    val nextMilestone get() = Milestones.next(days, goal)

    /** The furthest this habit has ever come. A slip takes back neither medals nor rank. */
    val reached get() = if (isQuit) maxOf(days, best) else days
    val rank get() = Rank.of(reached)

    /** The run that a record is measured by: clean days, or days in a row. */
    val run get() = if (isQuit) days else streak
    val onRecord get() = record >= Coach.RECORD_FROM && run > record

    /** Days until the old record falls; null when there is none worth beating, or it has fallen. */
    val toRecord: Int? get() = if (record < Coach.RECORD_FROM || run > record) null else record + 1 - run

    /** Goals met on the way, shortest first. */
    val stagesDone: List<Stage> get() = stages.filter { it.goal <= reached }.sortedBy { it.goal }

    /** Days since the goal was met, for asking again at the right moments. */
    val daysPastGoal: Int
        get() = when {
            !goalReached -> 0
            isQuit -> days - goal
            else -> stages.firstOrNull { it.goal == goal }?.let { (today - dayOf(it.at)).toInt().coerceAtLeast(0) } ?: 0
        }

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

    /** The day the target is met if nothing is missed from here on. */
    val endDay: Long by lazy(LazyThreadSafetyMode.NONE) {
        if (isQuit) startDay + target else journey.lastOrNull()?.day ?: today
    }

    /**
     * The map from day 1 to the target. A missed day of a BUILD habit does not erase
     * anything: it stays on the map and the road grows by one day instead.
     */
    val journey: List<JourneyCell> by lazy(LazyThreadSafetyMode.NONE) {
        if (isQuit) {
            List(target) { i ->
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
                while (day <= today && done < target) {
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
                var pending = target - done - (if (lastOrNull()?.state == CellState.TODAY) 1 else 0)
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
        stages: List<Stage> = emptyList(),
    ): HabitState {
        val today = epochDay(now, zone)
        val startDay = epochDay(habit.startAt, zone)
        val mine = entries.filter { it.habitId == habit.id }.associate { it.day to it.count }
        val met = stages.filter { it.habitId == habit.id }
        val runs = attempts.filter { it.habitId == habit.id }.sortedByDescending { it.endAt }

        return if (habit.type == HabitType.QUIT) {
            val days = ((now - habit.startAt).coerceAtLeast(0) / DAY_MS).toInt()
            val bestRun = runs.maxOfOrNull { ((it.endAt - it.startAt) / DAY_MS).toInt() } ?: 0
            HabitState(habit, now, today, startDay, days, days, maxOf(days, bestRun), 0, mine, runs, wins, zone, bestRun, met)
        } else {
            val done = mine.filterValues { it >= habit.target }.keys.filterTo(HashSet()) { it in startDay..today }
            val streak = streak(habit, done, today)
            val closed = closedRuns(habit, done, startDay, today)
            HabitState(
                habit, now, today, startDay,
                days = done.size,
                streak = streak,
                best = maxOf(closed, streak),
                todayCount = mine[today] ?: 0,
                entries = mine, attempts = runs, wins = wins, zone = zone,
                record = closed, stages = met,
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

    /** The longest run that a missed day has already ended. */
    fun closedRuns(habit: Habit, done: Set<Long>, startDay: Long, today: Long): Int {
        var best = 0
        var run = 0
        for (day in startDay until today) {
            if (day in done) run++
            else if (habit.isScheduled(day)) {
                best = maxOf(best, run)
                run = 0
            }
        }
        return best
    }
}
