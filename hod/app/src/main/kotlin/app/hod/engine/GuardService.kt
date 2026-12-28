package app.hod.engine

import android.annotation.SuppressLint
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.hod.HodApp
import app.hod.data.Settings
import app.hod.domain.HabitState

/**
 * Keeps the process warm and the live counter in the notification shade.
 *
 * Widgets do not depend on it; it only makes them faster to follow — it hears
 * the screen turn on, which no manifest receiver can — and gives strict phones
 * a reason to leave the app running. It can be switched off in the settings.
 */
class GuardService : Service() {
    private var lastRefresh = 0L

    private val wake = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val now = System.currentTimeMillis()
            // Screen-on can come many times a minute; the clock on the widgets ticks by itself.
            if (intent.action == Intent.ACTION_SCREEN_ON && now - lastRefresh < 60_000) return
            lastRefresh = now
            HodApp.of(context).engine.launchTick()
        }
    }

    override fun onCreate() {
        super.onCreate()
        running = this
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_CONFIGURATION_CHANGED)
        }
        ContextCompat.registerReceiver(this, wake, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = HodApp.of(this)
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        try {
            ServiceCompat.startForeground(this, Notifier.GUARD_ID, app.notifier.guard(latest), type)
        } catch (_: Exception) {
            // Refused in the background on Android 12+; the next foreground tick starts it again.
            stopSelf()
            return START_NOT_STICKY
        }
        if (!app.prefs.current.guard) {
            stopSelf()
            return START_NOT_STICKY
        }
        // Restarted by the system after a kill: nothing has been loaded yet.
        if (intent == null) app.engine.launchTick()
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        HodApp.of(this).engine.launchTick()
    }

    override fun onDestroy() {
        running = null
        unregisterReceiver(wake)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        @Volatile private var running: GuardService? = null
        @Volatile private var latest: List<HabitState> = emptyList()

        /** Starts, updates or stops the service to match the settings. */
        @SuppressLint("MissingPermission") // Without the permission the update is dropped, which is what the user asked for.
        fun sync(context: Context, settings: Settings, states: List<HabitState>) {
            latest = states
            val wanted = settings.guard && settings.onboarded && states.isNotEmpty()
            val service = running
            when {
                !wanted -> service?.let {
                    ServiceCompat.stopForeground(it, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    it.stopSelf()
                }
                service != null -> runCatching {
                    NotificationManagerCompat.from(context).notify(Notifier.GUARD_ID, HodApp.of(context).notifier.guard(states))
                }
                else -> runCatching { ContextCompat.startForegroundService(context, Intent(context, GuardService::class.java)) }
            }
        }
    }
}
