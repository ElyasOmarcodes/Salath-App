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
import app.hod.domain.NextStage
import app.hod.domain.Nudge
import app.hod.domain.Palette
import app.hod.domain.Quotes
import app.hod.domain.WeekGoal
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
    fun cancelStage(habitId: Long) = manager.cancel("milestone", habitId.toInt())

    /** One tap to go on, one to look at the other ways. */
    private fun NotificationCompat.Builder.askNext(x: HabitState) = apply {
        val goal = NextStage.big(x.days)
        setContentIntent(open("hod://next/${x.habit.id}"))
        addAction(0, s.accept(goal), action(ActionReceiver.NEXT_STAGE, x.habit.id))
        addAction(0, s.more, open("hod://next/${x.habit.id}"))
    }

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
        val title = if (x.choosing) s.stageTitle else s.milestoneTitle(days)
        val body = if (x.choosing) s.chooseBody(NextStage.big(x.days)) else s.celebrateBody(x.habit.name, days)
        val b = base(MILESTONES, title, body, Palette.hue(x.habit.color).light)
            .setStyle(NotificationCompat.BigPictureStyle().bigPicture(picture).setSummaryText(body))
            .setLargeIcon(picture)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open("hod://habit/${x.habit.id}"))
        if (x.choosing) b.askNext(x)
        show("milestone", x.habit.id.toInt(), b.build())
    }

    fun record(x: HabitState) {
        val s = s
        val b = base(MILESTONES, s.newRecord, s.recordDone(x.habit.name, x.run), Palette.hue(x.habit.color).light)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open("hod://habit/${x.habit.id}"))
        show("milestone", x.habit.id.toInt(), b.build())
    }

    /** Replaces the question with its answer once the next stage was taken from the shade. */
    fun stageBegun(x: HabitState) {
        val b = base(MILESTONES, x.habit.name, s.accepted(x.goal, x.remaining), Palette.hue(x.habit.color).light)
            .setOnlyAlertOnce(true).setTimeoutAfter(20_000).setContentIntent(open("hod://habit/${x.habit.id}"))
        show("milestone", x.habit.id.toInt(), b.build())
    }

    fun nudge(n: Nudge) {
        val s = s
        val x = n.x
        val name = x.habit.name
        val (title, body) = when (n) {
            is Nudge.Choose -> s.chooseTitle(name, x.goal) to s.chooseBody(NextStage.big(x.days))
            is Nudge.Record -> s.recordTitle(n.left) to s.recordBody(name, x.record)
            is Nudge.Near -> s.nearTitle(n.left, x.target) to s.nearBody(name)
            is Nudge.Return -> s.returnTitle to s.returnBody(name)
        }
        val b = base(MILESTONES, title, body, Palette.hue(x.habit.color).light).setContentIntent(open("hod://habit/${x.habit.id}"))
        when (n) {
            is Nudge.Choose -> b.askNext(x)
            is Nudge.Return -> b.addAction(0, s.markDone, action(ActionReceiver.COMPLETE, x.habit.id))
            else -> Unit
        }
        show("milestone", x.habit.id.toInt(), b.build())
    }

    fun week(w: WeekGoal) {
        val s = s
        val body = if (w.met) s.weekWonBody(w.done, (w.done + 1).coerceIn(3, 7)) else s.weekBody(w.done, w.target)
        show("week", 1, base(MILESTONES, s.weekTitle, body, Palette.hue(0).light).setContentIntent(open("hod://progress")).build())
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
            .setContentText("${s.lead(x)} • ${s.ahead(x)}")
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
        if (x.choosing) b.addAction(0, s.nextStage, open("hod://next/${x.habit.id}"))
        if (Build.VERSION.SDK_INT >= 36) {
            val style = NotificationCompat.ProgressStyle()
                .setProgressSegments(listOf(NotificationCompat.ProgressStyle.Segment(1000).setColor(hue.light)))
                .setProgress((x.fraction * 1000).toInt())
            // The platform draws at most four points on the bar.
            Milestones.forGoal(x.goal).filter { it < x.target }.takeLast(4).forEach {
                style.addProgressPoint(NotificationCompat.ProgressStyle.Point((it * 1000f / x.target).toInt().coerceAtLeast(1)).setColor(hue.top))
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
