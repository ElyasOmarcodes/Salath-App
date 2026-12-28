package app.hod.engine

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import app.hod.HodApp
import app.hod.widget.WidgetStore
import app.hod.widget.Widgets
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        HodApp.of(context).engine.launchTick { result?.finish() }
    }

    companion object {
        const val TICK = "app.hod.TICK"
    }
}

/** Boot, app update, clock, time-zone and language changes: all of them invalidate alarms or widgets. */
class SystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        HeartbeatWorker.start(context)
        val result = goAsync()
        HodApp.of(context).engine.launchTick { result?.finish() }
    }
}

/** Taps on widgets and notification buttons. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = HodApp.of(context)
        val id = intent.data?.lastPathSegment?.toLongOrNull() ?: 0L
        val result = goAsync()
        app.scope.launch {
            try {
                when (intent.action) {
                    TOGGLE -> app.repo.tap(id)
                    COMPLETE -> {
                        app.notifier.cancel(id)
                        app.repo.complete(id)
                    }
                    SNOOZE -> {
                        app.notifier.cancel(id)
                        snooze(context, id)
                    }
                    REMIND -> app.repo.snapshot().firstOrNull { it.habit.id == id && (it.isQuit || !it.doneToday) }?.let(app.notifier::reminder)
                    NEXT_QUOTE -> WidgetStore(context).run { put(id.toInt(), get(id.toInt()).let { it.copy(quoteShift = it.quoteShift + 1) }) }
                    PINNED -> {
                        val widget = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
                        if (widget != 0) WidgetStore(context).run { put(widget, pending) }
                    }
                }
                app.engine.tick()
            } finally {
                result?.finish()
            }
        }
    }

    private fun snooze(context: Context, id: Long) {
        val pi = PendingIntent.getBroadcast(context, 0, intent(context, REMIND, id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        context.getSystemService(AlarmManager::class.java)
            .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 20 * 60_000, pi)
    }

    companion object {
        const val TOGGLE = "app.hod.TOGGLE"
        const val COMPLETE = "app.hod.COMPLETE"
        const val SNOOZE = "app.hod.SNOOZE"
        const val REMIND = "app.hod.REMIND"
        const val NEXT_QUOTE = "app.hod.NEXT_QUOTE"
        const val PINNED = "app.hod.PINNED"

        /** The id travels in the data URI so that intents for different habits stay distinct. */
        fun intent(context: Context, action: String, id: Long): Intent =
            Intent(action, Uri.parse("hod://do/$id"), context, ActionReceiver::class.java)
    }
}
