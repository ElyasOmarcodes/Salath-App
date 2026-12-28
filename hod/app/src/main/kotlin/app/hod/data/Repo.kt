package app.hod.data

import androidx.room.withTransaction
import app.hod.domain.Attempt
import app.hod.domain.Badge
import app.hod.domain.Entry
import app.hod.domain.Habit
import app.hod.domain.HabitState
import app.hod.domain.HabitType
import app.hod.domain.Milestones
import app.hod.domain.Progress
import app.hod.domain.Stage
import app.hod.domain.Win
import app.hod.domain.epochDay
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class Repo(private val db: HodDb, private val clock: () -> Long = System::currentTimeMillis) {
    private val dao = db.dao()
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private fun today() = epochDay(clock(), zone)

    /** Called after every change so widgets, alarms and the live notification follow. */
    var onChange: () -> Unit = {}

    /** Worked out anew, for the present moment, at every change and at each of the [ticks]. */
    fun states(ticks: Flow<Unit>): Flow<List<HabitState>> =
        combine(dao.habits(), dao.entries(), combine(dao.attempts(), dao.stages(), ::Pair), dao.wins(), ticks) { habits, entries, (attempts, stages), wins, _ ->
            build(habits, entries, attempts, wins, stages, clock())
        }

    val badges: Flow<List<Badge>> = dao.badges()

    suspend fun snapshot(now: Long = clock()): List<HabitState> =
        build(dao.habitsNow(), dao.entriesNow(), dao.attemptsNow(), dao.winsNow(), dao.stagesNow(), now)

    private fun build(habits: List<Habit>, entries: List<Entry>, attempts: List<Attempt>, wins: List<Win>, stages: List<Stage>, now: Long): List<HabitState> {
        val byHabit = entries.groupBy { it.habitId }
        return habits.map { h -> Progress.of(h, byHabit[h.id].orEmpty(), attempts, wins.count { it.habitId == h.id }, now, zone, stages) }
    }

    suspend fun save(habit: Habit): Long {
        val id = if (habit.id == 0L) dao.add(habit.copy(sort = dao.lastSort() + 1))
        else habit.id.also { dao.update(habit) }
        // Milestones already behind an earlier start are recorded, not celebrated one by one.
        recordBadges(celebrate = false)
        onChange()
        return id
    }

    /** Returns the milestones this brought. */
    suspend fun setCount(habitId: Long, day: Long, count: Int): List<Badge> {
        if (count <= 0) dao.clearEntry(habitId, day) else dao.put(Entry(habitId, day, count, clock()))
        return recordBadges().also { onChange() }
    }

    /** One tap: adds one toward the target, or clears the day once it is full. */
    suspend fun tap(habitId: Long, day: Long = today()): List<Badge> {
        val habit = dao.habit(habitId)?.takeIf { it.type == HabitType.BUILD } ?: return emptyList()
        val count = dao.count(habitId, day) ?: 0
        return setCount(habitId, day, if (count >= habit.target) 0 else count + 1)
    }

    /** Fills the day; unlike [tap] this never clears it, so a repeated notification action is safe. */
    suspend fun complete(habitId: Long, day: Long = today()): List<Badge> {
        val habit = dao.habit(habitId)?.takeIf { it.type == HabitType.BUILD } ?: return emptyList()
        return setCount(habitId, day, habit.target)
    }

    suspend fun slip(habitId: Long, at: Long, trigger: String, note: String = "") {
        db.withTransaction {
            val habit = dao.habit(habitId) ?: return@withTransaction
            val end = at.coerceIn(habit.startAt, clock())
            dao.add(Attempt(habitId = habitId, startAt = habit.startAt, endAt = end, trigger = trigger, note = note))
            dao.update(habit.copy(startAt = end))
        }
        onChange()
    }

    suspend fun win(habitId: Long) {
        dao.add(Win(habitId = habitId, at = clock()))
        onChange()
    }

    suspend fun setArchived(habitId: Long, archived: Boolean) {
        dao.habit(habitId)?.let { dao.update(it.copy(archived = archived)) }
        onChange()
    }

    /** Opens the next stage. The one behind stays on record. */
    suspend fun setGoal(habitId: Long, days: Int) {
        dao.habit(habitId)?.let { dao.update(it.copy(goalDays = days, endless = false)) }
        recordBadges(celebrate = false)
        onChange()
    }

    /** No goal from here on: only the next milestone and the record. */
    suspend fun goEndless(habitId: Long) {
        dao.habit(habitId)?.let { dao.update(it.copy(endless = true)) }
        onChange()
    }

    suspend fun delete(habitId: Long) {
        db.withTransaction {
            dao.deleteHabit(habitId)
            dao.deleteEntries(habitId)
            dao.deleteAttempts(habitId)
            dao.deleteWins(habitId)
            dao.deleteBadges(habitId)
            dao.deleteStages(habitId)
        }
        onChange()
    }

    suspend fun badgeSeen(habitId: Long) = dao.seen(habitId)

    /** Records milestones and goals reached since last time and returns the new milestones. */
    suspend fun recordBadges(celebrate: Boolean = true): List<Badge> {
        val now = clock()
        return snapshot(now).filterNot { it.habit.archived }.flatMap { s ->
            if (s.goalReached && s.stages.none { it.goal == s.goal }) dao.add(Stage(s.habit.id, s.goal, now))
            val reached = Milestones.reached(s.reached, s.goal)
            reached.map { days ->
                // Only the furthest new milestone is worth interrupting for.
                Badge(s.habit.id, days, now, seen = !celebrate || days != reached.last())
            }.filter { dao.add(it) != -1L }
        }
    }

    suspend fun export(): Backup =
        Backup(dao.habitsNow(), dao.entriesNow(), dao.attemptsNow(), dao.winsNow(), dao.badgesNow(), dao.stagesNow())

    suspend fun import(b: Backup) {
        db.withTransaction {
            dao.clearHabits(); dao.clearEntries(); dao.clearAttempts(); dao.clearWins(); dao.clearBadges(); dao.clearStages()
            dao.putHabits(b.habits)
            dao.putEntries(b.entries)
            dao.putAttempts(b.attempts)
            dao.putWins(b.wins)
            dao.putBadges(b.badges)
            dao.putStages(b.stages)
        }
        onChange()
    }
}
