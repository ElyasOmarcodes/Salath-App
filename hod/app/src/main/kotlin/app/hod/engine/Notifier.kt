package app.hod.engine

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.hod.MainActivity
import app.hod.R
import app.hod.core.Strings
import app.hod.data.Prefs
import app.hod.domain.HabitState
import app.hod.domain.HabitType
import app.hod.domain.Milestones
import app.hod.domain.Mood
import app.hod.domain.Palette
import app.hod.domain.Quotes
import app.hod.widget.WidgetPainter

class Notifier(private val context: Context, private val prefs: Prefs) {
    private val manager = NotificationManagerCompat.from(context)
    private val s get() = Strings(prefs.current)

    /** Safe to call again: it also renames the channels after a language change. */
    fun channels() {
        val s = s
        fun channel(id: String, name: String, importance: Int, quiet: Boolean = false) =
            NotificationChannel(id, name, importance).apply {
                setShowBadge(!quiet)
                if (quiet) lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        context.getSystemService(NotificationManager::class.java).createNotificationChannels(
            listOf(
                channel(REMINDERS, s.chReminders, NotificationManager.IMPORTANCE_HIGH),
                channel(COURAGE, s.chCourage, NotificationManager.IMPORTANCE_DEFAULT),
                channel(MILESTONES, s.chMilestones, NotificationManager.IMPORTANCE_HIGH),
                channel(GUARD, s.chGuard, NotificationManager.IMPORTANCE_LOW, quiet = true),
            ),
        )
    }

    private fun open(uri: String): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(Intent.ACTION_VIEW, Uri.parse(uri), context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun action(name: String, id: Long): PendingIntent = PendingIntent.getBroadcast(
        context, 0, ActionReceiver.intent(context, name, id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun base(channel: String, title: String, text: String, color: Int) =
        NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_mountains)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setColor(color)
            .setAutoCancel(true)

    @SuppressLint("MissingPermission")
    private fun show(tag: String, id: Int, n: Notification) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        manager.notify(tag, id, n)
    }

    fun cancel(habitId: Long) = manager.cancel("habit", habitId.toInt())

    fun reminder(x: HabitState) {
        val s = s
        val quote = s.quote(Quotes.forHabit(x.habit.type, System.currentTimeMillis() / 3_600_000))
        val title = if (x.isQuit) s.remindQuit(x.habit.name, x.days) else s.remindBuild(x.habit.name)
        val b = base(REMINDERS, title, x.habit.why.ifBlank { quote }, Palette.hue(x.habit.color).light)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open("hod://habit/${x.habit.id}"))
        if (x.isQuit) {
            b.addAction(0, s.sos, open("hod://sos/${x.habit.id}"))
        } else {
            b.addAction(0, s.markDone, action(ActionReceiver.COMPLETE, x.habit.id))
            b.addAction(0, s.snooze, action(ActionReceiver.SNOOZE, x.habit.id))
        }
        show("habit", x.habit.id.toInt(), b.build())
    }

    fun milestone(x: HabitState, days: Int) {
        val s = s
        val picture = WidgetPainter.poster(context, x, days, s, 720)
        val n = base(MILESTONES, s.milestoneTitle(days), s.celebrateBody(x.habit.name, days), Palette.hue(x.habit.color).light)
            .setStyle(NotificationCompat.BigPictureStyle().bigPicture(picture).setSummaryText(s.celebrateBody(x.habit.name, days)))
            .setLargeIcon(picture)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open("hod://habit/${x.habit.id}"))
            .build()
        show("milestone", x.habit.id.toInt(), n)
    }

    fun courage(due: Due.Courage, states: List<HabitState>) {
        val s = s
        val day = due.at / 86_400_000
        val hour = java.time.Instant.ofEpochMilli(due.at).atZone(java.time.ZoneId.systemDefault()).hour
        val q = when {
            day % 4 == 0L && hour in 4..10 -> Quotes.from(Mood.MORNING, day / 4)
            day % 4 == 0L && hour >= 20 -> Quotes.from(Mood.EVENING, day / 4)
            else -> Quotes.at(day * 3 + due.slot)
        }
        val lead = states.firstOrNull { it.habit.type == HabitType.QUIT } ?: states.firstOrNull()
        val title = lead?.let { "${it.habit.name} • ${s.days(it.days)}" } ?: s.app
        show("courage", 1, base(COURAGE, title, s.quote(q), Palette.hue(0).light).setContentIntent(open("hod://courage")).build())
    }

    fun evening(openHabits: List<HabitState>) {
        val s = s
        val names = openHabits.take(4).joinToString(if (s.rtl) "، " else ", ") { it.habit.name }
        val b = base(REMINDERS, s.eveningTitle, s.eveningBody(names), Palette.hue(0).light).setContentIntent(open("hod://home"))
        openHabits.singleOrNull()?.let { b.addAction(0, s.markDone, action(ActionReceiver.COMPLETE, it.habit.id)) }
        show("evening", 1, b.build())
    }

    /** The ongoing counter. On Android 16 it is promoted to a live update with a status-bar chip. */
    fun guard(states: List<HabitState>): Notification {
        val s = s
        val x = states.firstOrNull { it.isQuit } ?: states.firstOrNull()
        val b = NotificationCompat.Builder(context, GUARD)
            .setSmallIcon(R.drawable.ic_mountains)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (x == null) {
            return b.setContentTitle(s.guardIdle).setContentText(s.tagline).setContentIntent(open("hod://home")).build()
        }
        val hue = Palette.hue(x.habit.color)
        b.setContentTitle(s.guardTitle(x.habit.name, x.days))
            .setContentText(if (x.goalReached) s.goalReached else "${s.nextStop(x.nextMilestone)} • ${s.daysLeft(x.remaining)}")
            .setColor(hue.light)
            .setContentIntent(open("hod://habit/${x.habit.id}"))
            .setShortCriticalText(s.days(x.days))
            .setRequestPromotedOngoing(true)
        if (x.isQuit) {
            b.setUsesChronometer(true).setShowWhen(true).setWhen(x.now - x.elapsedMs % app.hod.domain.DAY_MS)
            b.addAction(0, s.sos, open("hod://sos/${x.habit.id}"))
        } else {
            b.setShowWhen(false)
        }
        if (Build.VERSION.SDK_INT >= 36) {
            val style = NotificationCompat.ProgressStyle()
                .setProgressSegments(listOf(NotificationCompat.ProgressStyle.Segment(1000).setColor(hue.light)))
                .setProgress((x.fraction * 1000).toInt())
            // The platform draws at most four points on the bar.
            Milestones.forGoal(x.goal).filter { it < x.goal }.takeLast(4).forEach {
                style.addProgressPoint(NotificationCompat.ProgressStyle.Point((it * 1000f / x.goal).toInt().coerceAtLeast(1)).setColor(hue.top))
            }
            b.setStyle(style)
        } else {
            b.setProgress(1000, (x.fraction * 1000).toInt(), false)
        }
        return b.build()
    }

    companion object {
        const val REMINDERS = "reminders"
        const val COURAGE = "courage"
        const val MILESTONES = "milestones"
        const val GUARD = "guard"
        const val GUARD_ID = 7
    }
}
