package app.hod.engine

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.hod.HodApp
import app.hod.data.Prefs
import app.hod.data.Repo
import app.hod.domain.HabitState
import app.hod.domain.Milestones
import app.hod.widget.Widgets
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The one heartbeat of the app.
 *
 * Every source of wake-ups — alarms, WorkManager, boot, screen-on, widget
 * callbacks, a change in the database — ends in [tick], which handles what has
 * come due, repaints the widgets and arms the next alarm. Any single source is
 * enough to bring everything back if the others were killed.
 */
class Engine(
    private val context: Context,
    private val prefs: Prefs,
    private val repo: Repo,
    private val notifier: Notifier,
    private val scope: CoroutineScope,
) {
    private val mutex = Mutex()
    private var poke: Job? = null

    /** Coalesces bursts of changes into one tick. */
    @Synchronized
    fun poke() {
        poke?.cancel()
        poke = scope.launch {
            delay(60)
            withContext(NonCancellable) { tick() }
        }
    }

    fun launchTick(then: () -> Unit = {}) {
        scope.launch {
            try { tick() } finally { then() }
        }
    }

    suspend fun tick() = mutex.withLock {
        runCatching {
            val now = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            val settings = prefs.current
            val states = repo.snapshot(now).filterNot { it.habit.archived }

            // A clock set backwards, or a first run, starts afresh from now.
            val last = prefs.lastTick.let { if (it == 0L || it > now) now else maxOf(it, now - MEMORY) }
            if (settings.onboarded) handle(Planner.between(last, now, states, settings, zone), states, now)
            prefs.lastTick = now
            repo.recordBadges()

            Widgets.updateAll(context, Widgets.data(states, settings, now))
            arm(Planner.next(now, states, settings, zone))
            GuardService.sync(context, settings, states)
        }.onFailure { Log.e("Hod", "tick failed", it) }
        Unit
    }

    private fun handle(due: List<Due>, states: List<HabitState>, now: Long) {
        val byId = states.associateBy { it.habit.id }
        fun fresh(d: Due, hours: Double) = now - d.at < hours * 3_600_000

        // If several piled up while the phone was off, only the latest of each is worth showing.
        due.filterIsInstance<Due.Reminder>().filter { fresh(it, 2.0) }.groupBy { it.habitId }.keys.forEach { id ->
            byId[id]?.let { if (it.isQuit || !it.doneToday) notifier.reminder(it) }
        }
        due.filterIsInstance<Due.DayTurn>().filter { fresh(it, 20.0) }.groupBy { it.habitId }.forEach { (id, turns) ->
            val x = byId[id] ?: return@forEach
            val days = turns.last().days
            if (days in Milestones.forGoal(x.goal)) notifier.milestone(x, days)
        }
        due.filterIsInstance<Due.Courage>().lastOrNull { fresh(it, 3.0) }?.let { notifier.courage(it, states) }
        due.filterIsInstance<Due.Evening>().lastOrNull { fresh(it, 2.0) }?.let {
            val open = states.filter { !it.isQuit && it.scheduledToday && !it.doneToday }
            if (open.isNotEmpty()) notifier.evening(open)
        }
    }

    private fun arm(at: Long) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            context, 1, Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.TICK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val exact = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()
        try {
            if (exact) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (_: SecurityException) {
            // The permission can be withdrawn between the check and the call.
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    companion object {
        /** Older events than this are history, not news. */
        private const val MEMORY = 36 * 3_600_000L
    }
}

/** The safety net under the alarms: runs about every fifteen minutes and survives reboots. */
class HeartbeatWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        HodApp.of(applicationContext).engine.tick()
        return Result.success()
    }

    companion object {
        fun start(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "heartbeat", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<HeartbeatWorker>(15, TimeUnit.MINUTES).build(),
            )
        }
    }
}
