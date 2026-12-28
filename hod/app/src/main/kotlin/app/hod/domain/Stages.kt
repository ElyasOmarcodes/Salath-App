package app.hod.domain

/**
 * The camps on the way up. A rank belongs to a habit, comes with its days and is
 * never taken away, whatever goal was set.
 */
enum class Rank(val days: Int, val hue: Int) {
    NEW(0, 11),
    WAYFARER(1, 2),
    STEADY(7, 3),
    RESOLUTE(21, 0),
    BRAVE(40, 1),
    STRONG(90, 9),
    VALIANT(180, 7),
    CHAMPION(365, 5),
    HONOURED(500, 6),
    PEERLESS(730, 8),
    EVERLASTING(1000, 4),
    ;

    val next: Rank? get() = entries.getOrNull(ordinal + 1)

    companion object {
        fun of(days: Int): Rank = entries.last { it.days <= days }
    }
}

/** A look for widgets that has to be earned. [days] is what any one habit must have reached. */
enum class Reward(val days: Int) { SUNSET(7), AURORA(40), GOLD(90), STARS(365) }

/** Where to go once a goal is behind. */
object NextStage {
    /** A real climb: the first rank at least a third further than here, and past the small step. */
    fun big(days: Int): Int =
        Rank.entries.map { it.days }.firstOrNull { it > small(days) && it >= days * 1.35 } ?: ((days * 1.35 / 365).toInt() + 1) * 365

    /** A little more of the same, for someone who is not ready for a climb. */
    fun small(days: Int): Int = days + when {
        days < 7 -> 3
        days < 30 -> 7
        days < 90 -> 10
        days < 200 -> 30
        else -> 60
    }
}

/** One reason to come back today. */
sealed interface Nudge {
    val x: HabitState

    /** The goal was met a while ago and the next one is still open. */
    data class Choose(override val x: HabitState, val past: Int) : Nudge
    /** [left] days until the old record falls. */
    data class Record(override val x: HabitState, val left: Int) : Nudge
    /** [left] days until the goal or the next milestone. */
    data class Near(override val x: HabitState, val left: Int) : Nudge
    /** Missed yesterday, still open today: the second miss is the one that hurts. */
    data class Return(override val x: HabitState) : Nudge
}

/** Picks what is worth saying, so that the app says at most one thing a day of its own accord. */
object Coach {
    /** Below this a "record" is only a few days and nothing to chase. */
    const val RECORD_FROM = 3

    /** Asks about the next stage often at first, then lets it rest. */
    private val askOn = setOf(1, 3, 7, 14, 30, 60, 90)

    fun pick(states: List<HabitState>): Nudge? =
        states.firstNotNullOfOrNull { x -> if (x.choosing && x.daysPastGoal in askOn) Nudge.Choose(x, x.daysPastGoal) else null }
            ?: states.firstNotNullOfOrNull { x -> x.toRecord?.takeIf { it == 1 || it == 3 }?.let { Nudge.Record(x, it) } }
            ?: states.firstNotNullOfOrNull { x -> if (x.target >= 7 && (x.remaining == 1 || x.remaining == 3)) Nudge.Near(x, x.remaining) else null }
            ?: states.firstOrNull { x -> !x.isQuit && x.days >= 3 && x.scheduledToday && !x.doneToday && missedLast(x) }?.let { Nudge.Return(it) }

    /** Whether the last day that asked for this habit went by without it. */
    private fun missedLast(x: HabitState): Boolean {
        for (day in x.today - 1 downTo maxOf(x.startDay, x.today - 7)) {
            if (x.mark(day) == DayMark.DONE) return false
            if (x.habit.isScheduled(day)) return true
        }
        return false
    }
}

/** This week against the last: the target is always one full day more, up to a full week. */
class WeekGoal(
    /** The seven days from Saturday; null where nothing was asked or the day is still ahead. */
    val days: List<Float?>,
    val target: Int,
    /** Full days last week, or null when there was no last week. */
    val before: Int?,
    /** Weeks in a row, before this one, that met their target. */
    val won: Int,
) {
    val done: Int get() = days.count { it != null && it >= 1f }
    val met: Boolean get() = done >= target

    companion object {
        fun of(states: List<HabitState>, today: Long): WeekGoal {
            val first = today - weekIndex(today)
            val begin = states.minOfOrNull { x -> minOf(x.startDay, x.attempts.minOfOrNull { epochDay(it.startAt, x.zone) } ?: x.startDay) } ?: today
            fun week(at: Long) = List(7) { dayFraction(states, at + it) }
            fun full(at: Long): Int? = if (at + 6 < begin) null else week(at).count { it != null && it >= 1f }
            /** A first week that began midway cannot ask for more days than it has. */
            fun target(at: Long): Int {
                val room = (at + 7 - maxOf(at, begin)).toInt().coerceIn(1, 7)
                return ((full(at - 7) ?: 2) + 1).coerceIn(3, 7).coerceAtMost(room)
            }
            var won = 0
            var at = first - 7
            while (won < 52 && at + 6 >= begin && (full(at) ?: 0) >= target(at)) { won++; at -= 7 }
            return WeekGoal(week(first), target(first), full(first - 7), won)
        }
    }
}
