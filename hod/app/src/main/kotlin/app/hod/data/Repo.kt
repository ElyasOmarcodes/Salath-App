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

    /** [ticks] re-evaluates the states as time passes; each value is an epoch milli. */
    fun states(ticks: Flow<Long>): Flow<List<HabitState>> =
        combine(dao.habits(), dao.entries(), dao.attempts(), dao.wins(), ticks) { habits, entries, attempts, wins, now ->
            build(habits, entries, attempts, wins, now)
        }

    val badges: Flow<List<Badge>> = dao.badges()

    suspend fun snapshot(now: Long = clock()): List<HabitState> =
        build(dao.habitsNow(), dao.entriesNow(), dao.attemptsNow(), dao.winsNow(), now)

    private fun build(habits: List<Habit>, entries: List<Entry>, attempts: List<Attempt>, wins: List<Win>, now: Long) =
        habits.map { h -> Progress.of(h, entries, attempts, wins.count { it.habitId == h.id }, now, zone) }

    suspend fun save(habit: Habit): Long {
        val id = if (habit.id == 0L) dao.add(habit.copy(sort = dao.lastSort() + 1))
        else habit.id.also { dao.update(habit) }
        // Milestones already behind an earlier start are recorded, not celebrated one by one.
        recordBadges(celebrate = false)
        onChange()
        return id
    }

    suspend fun setCount(habitId: Long, day: Long, count: Int) {
        if (count <= 0) dao.clearEntry(habitId, day) else dao.put(Entry(habitId, day, count, clock()))
        recordBadges()
        onChange()
    }

    /** One tap: adds one toward the target, or clears the day once it is full. */
    suspend fun tap(habitId: Long, day: Long = today()) {
        val habit = dao.habit(habitId) ?: return
        if (habit.type != HabitType.BUILD) return
        val count = dao.count(habitId, day) ?: 0
        setCount(habitId, day, if (count >= habit.target) 0 else count + 1)
    }

    /** Fills the day; unlike [tap] this never clears it, so a repeated notification action is safe. */
    suspend fun complete(habitId: Long, day: Long = today()) {
        val habit = dao.habit(habitId) ?: return
        if (habit.type == HabitType.BUILD) setCount(habitId, day, habit.target)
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

    suspend fun setGoal(habitId: Long, days: Int) {
        dao.habit(habitId)?.let { dao.update(it.copy(goalDays = days)) }
        onChange()
    }

    suspend fun delete(habitId: Long) {
        db.withTransaction {
            dao.deleteHabit(habitId)
            dao.deleteEntries(habitId)
            dao.deleteAttempts(habitId)
            dao.deleteWins(habitId)
            dao.deleteBadges(habitId)
        }
        onChange()
    }

    suspend fun badgeSeen(habitId: Long) = dao.seen(habitId)

    /** Records milestones reached since last time and returns the new ones. */
    suspend fun recordBadges(celebrate: Boolean = true): List<Badge> {
        val now = clock()
        return snapshot(now).filterNot { it.habit.archived }.flatMap { s ->
            val reached = Milestones.reached(maxOf(s.days, if (s.isQuit) s.best else 0), s.goal)
            reached.map { days ->
                // Only the furthest new milestone is worth interrupting for.
                Badge(s.habit.id, days, now, seen = !celebrate || days != reached.last())
            }.filter { dao.add(it) != -1L }
        }
    }

    suspend fun export(): Backup =
        Backup(dao.habitsNow(), dao.entriesNow(), dao.attemptsNow(), dao.winsNow(), dao.badgesNow())

    suspend fun import(b: Backup) {
        db.withTransaction {
            dao.clearHabits(); dao.clearEntries(); dao.clearAttempts(); dao.clearWins(); dao.clearBadges()
            dao.putHabits(b.habits)
            dao.putEntries(b.entries)
            dao.putAttempts(b.attempts)
            dao.putWins(b.wins)
            dao.putBadges(b.badges)
        }
        onChange()
    }
}
