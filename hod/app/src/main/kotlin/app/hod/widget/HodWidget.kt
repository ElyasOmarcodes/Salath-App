package app.hod.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.SizeF
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.edit
import app.hod.HodApp
import app.hod.MainActivity
import app.hod.R
import app.hod.core.Strings
import app.hod.data.Settings
import app.hod.data.enumOr
import app.hod.domain.HabitState
import app.hod.domain.epochDay
import app.hod.engine.ActionReceiver
import java.time.ZoneId
import kotlin.math.sqrt

/** What each placed widget shows. Kept apart from the database: widgets come and go with the launcher. */
class WidgetStore(context: Context) {
    private val sp = context.getSharedPreferences("widgets", Context.MODE_PRIVATE)

    fun get(id: Int) = WidgetConfig(
        habitId = sp.getLong("$id.habit", 0),
        style = sp.getString("$id.style", null)?.let { enumOr(it, WidgetStyle.AUTO) },
        quoteShift = sp.getInt("$id.quote", 0),
    )

    fun put(id: Int, c: WidgetConfig) = sp.edit(commit = true) {
        putLong("$id.habit", c.habitId)
        putString("$id.style", c.style?.name)
        putInt("$id.quote", c.quoteShift)
    }

    fun remove(id: Int) = sp.edit { remove("$id.habit"); remove("$id.style"); remove("$id.quote") }

    /** The choice made in the gallery for the next widget the launcher confirms. */
    var pending: WidgetConfig
        get() = get(-1)
        set(value) = put(-1, value)

    var lastRefresh: Long
        get() = sp.getLong("lastRefresh", 0)
        set(value) = sp.edit { putLong("lastRefresh", value) }
}

object Widgets {
    private val classes: Map<WidgetKind, Class<out HodWidget>> = mapOf(
        WidgetKind.COUNTER to CounterWidget::class.java,
        WidgetKind.LIVE to LiveWidget::class.java,
        WidgetKind.COURAGE to CourageWidget::class.java,
        WidgetKind.TODAY to TodayWidget::class.java,
        WidgetKind.JOURNEY to JourneyWidget::class.java,
        WidgetKind.RINGS to RingsWidget::class.java,
        WidgetKind.WEEK to WeekWidget::class.java,
        WidgetKind.PILL to PillWidget::class.java,
    )

    fun component(context: Context, kind: WidgetKind) = ComponentName(context, classes.getValue(kind))

    fun kindOf(context: Context, id: Int): WidgetKind? {
        val name = AppWidgetManager.getInstance(context).getAppWidgetInfo(id)?.provider ?: return null
        return classes.keys.firstOrNull { component(context, it) == name }
    }

    fun data(states: List<HabitState>, settings: Settings, now: Long): WidgetData = WidgetData(
        states = states.filterNot { it.habit.archived },
        strings = Strings(settings),
        now = now,
        today = epochDay(now, ZoneId.systemDefault()),
        quoteSlot = quoteSlot(now, settings.quoteHours),
        name = settings.name,
    )

    /** Counts whole periods of local time, so a new line arrives at midnight and evenly after it. */
    fun quoteSlot(now: Long, hours: Int): Long {
        val local = now + ZoneId.systemDefault().rules.getOffset(java.time.Instant.ofEpochMilli(now)).totalSeconds * 1000L
        return Math.floorDiv(local, hours * 3_600_000L)
    }

    fun placed(context: Context): List<Pair<Int, WidgetKind>> {
        val manager = AppWidgetManager.getInstance(context) ?: return emptyList()
        return classes.keys.flatMap { kind -> manager.getAppWidgetIds(component(context, kind)).map { it to kind } }
    }

    fun updateAll(context: Context, data: WidgetData) {
        for ((id, kind) in placed(context)) update(context, id, kind, data)
        WidgetStore(context).lastRefresh = System.currentTimeMillis()
    }

    fun update(context: Context, id: Int, kind: WidgetKind, data: WidgetData) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val config = WidgetStore(context).get(id)
        val sizes = sizes(manager.getAppWidgetOptions(id), kind)
        val density = density(context, sizes)
        val made = sizes.distinct().associateWith { views(context, id, kind, config, data, it, density) }
        val views = when {
            made.size == 1 -> made.values.first()
            Build.VERSION.SDK_INT >= 31 -> RemoteViews(made)
            else -> RemoteViews(made.getValue(sizes[1]), made.getValue(sizes[0]))
        }
        runCatching { manager.updateAppWidget(id, views) }
    }

    /** Portrait first, then landscape. */
    private fun sizes(options: Bundle, kind: WidgetKind): List<SizeF> {
        if (Build.VERSION.SDK_INT >= 31) {
            @Suppress("DEPRECATION")
            val list = options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            if (!list.isNullOrEmpty()) return list.distinct().take(3)
        }
        val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val maxW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
        val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        if (minW <= 0 || maxH <= 0) return listOf(SizeF(kind.previewW.toFloat(), kind.previewH.toFloat()))
        val portrait = SizeF(minW.toFloat(), maxH.toFloat())
        return if (maxW > 0 && minH > 0) listOf(portrait, SizeF(maxW.toFloat(), minH.toFloat())) else listOf(portrait)
    }

    /** A RemoteViews may carry 1.5 screens of pixels; stay well below that across every size. */
    private fun density(context: Context, sizes: List<SizeF>): Float {
        val m = context.resources.displayMetrics
        val budget = m.widthPixels.toFloat() * m.heightPixels * 1.1f
        val wanted = sizes.sumOf { (it.width * it.height * m.density * m.density).toDouble() }.toFloat() * 2
        return if (wanted <= budget) m.density else m.density * sqrt(budget / wanted)
    }

    fun radius(context: Context): Float {
        if (Build.VERSION.SDK_INT >= 31) {
            val px = runCatching { context.resources.getDimension(android.R.dimen.system_app_widget_background_radius) }.getOrDefault(0f)
            if (px > 0) return px / context.resources.displayMetrics.density
        }
        return 24f
    }

    private val zoneIds = intArrayOf(R.id.z0, R.id.z1, R.id.z2, R.id.z3, R.id.z4, R.id.z5, R.id.z6, R.id.z7)
    private val tapIds = intArrayOf(R.id.t0, R.id.t1, R.id.t2, R.id.t3, R.id.t4, R.id.t5, R.id.t6, R.id.t7)

    private fun views(context: Context, id: Int, kind: WidgetKind, config: WidgetConfig, data: WidgetData, size: SizeF, density: Float): RemoteViews {
        val radius = radius(context)
        val auto = (config.style ?: kind.defaultStyle) == WidgetStyle.AUTO
        val dark = isDark(context.resources)
        fun paint(d: Boolean) = WidgetPainter.paint(context, kind, config, data, size.width, size.height, density, radius, d)

        val main = paint(dark)
        val v = RemoteViews(context.packageName, R.layout.widget)
        // Given both, the launcher switches with the system theme by itself.
        val other = if (auto && Build.VERSION.SDK_INT >= 31) paint(!dark) else null
        if (other != null && Build.VERSION.SDK_INT >= 31) {
            val (day, night) = if (dark) other to main else main to other
            v.setIcon(R.id.image, "setImageIcon", Icon.createWithBitmap(day.bitmap), Icon.createWithBitmap(night.bitmap))
        } else {
            v.setImageViewBitmap(R.id.image, main.bitmap)
        }
        v.setContentDescription(R.id.image, main.description)
        v.setOnClickPendingIntent(R.id.root, pending(context, id, main.root))

        val c = main.clock
        if (c == null) v.setViewVisibility(R.id.clock, View.GONE)
        else {
            val px = context.resources.displayMetrics.density
            v.setViewVisibility(R.id.clock, View.VISIBLE)
            val late = System.currentTimeMillis() - data.now
            v.setChronometer(R.id.clock, SystemClock.elapsedRealtime() - late - c.elapsedToday, null, true)
            v.setTextViewTextSize(R.id.clock, TypedValue.COMPLEX_UNIT_DIP, c.size)
            v.setTextColor(R.id.clock, c.color)
            if (other?.clock != null && Build.VERSION.SDK_INT >= 31) {
                val (day, night) = if (dark) other.clock.color to c.color else c.color to other.clock.color
                v.setColorInt(R.id.clock, "setTextColor", day, night)
            }
            v.setInt(R.id.clock, "setGravity", Gravity.CENTER_VERTICAL or (if (c.side == Side.LEFT) Gravity.LEFT else Gravity.RIGHT))
            v.setViewPadding(
                R.id.clock, (c.rect.left * px).toInt(), (c.rect.top * px).toInt(),
                ((size.width - c.rect.right) * px).toInt(), ((size.height - c.rect.bottom) * px).toInt(),
            )
        }

        for (i in zoneIds.indices) {
            val z = main.zones.getOrNull(i)
            if (z == null) {
                v.setViewVisibility(zoneIds[i], View.GONE)
                continue
            }
            val px = context.resources.displayMetrics.density
            v.setViewVisibility(zoneIds[i], View.VISIBLE)
            v.setViewPadding(
                zoneIds[i], (z.rect.left.coerceAtLeast(0f) * px).toInt(), (z.rect.top.coerceAtLeast(0f) * px).toInt(),
                ((size.width - z.rect.right).coerceAtLeast(0f) * px).toInt(), ((size.height - z.rect.bottom).coerceAtLeast(0f) * px).toInt(),
            )
            v.setOnClickPendingIntent(tapIds[i], pending(context, id, z.tap))
            v.setContentDescription(tapIds[i], z.label)
        }
        return v
    }

    private fun pending(context: Context, widgetId: Int, tap: Tap): PendingIntent {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        fun screen(uri: String) = PendingIntent.getActivity(
            context, 0,
            Intent(Intent.ACTION_VIEW, Uri.parse(uri), context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            flags,
        )
        return when (tap) {
            Tap.App -> screen("hod://home")
            is Tap.Open -> screen("hod://habit/${tap.habitId}")
            is Tap.Sos -> screen("hod://sos/${tap.habitId}")
            is Tap.Toggle -> PendingIntent.getBroadcast(context, 0, ActionReceiver.intent(context, ActionReceiver.TOGGLE, tap.habitId), flags)
            Tap.NextQuote -> PendingIntent.getBroadcast(context, 0, ActionReceiver.intent(context, ActionReceiver.NEXT_QUOTE, widgetId.toLong()), flags)
        }
    }

    fun isDark(r: Resources) = r.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    /** Asks the launcher to place a widget; false when it does not support being asked. */
    fun pin(context: Context, kind: WidgetKind, config: WidgetConfig, data: WidgetData): Boolean {
        val manager = AppWidgetManager.getInstance(context) ?: return false
        if (!manager.isRequestPinAppWidgetSupported) return false
        WidgetStore(context).pending = config
        // Mutable: the launcher adds the new widget's id to it.
        val done = PendingIntent.getBroadcast(
            context, 0, ActionReceiver.intent(context, ActionReceiver.PINNED, 0),
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0),
        )
        val picture = WidgetPainter.paint(
            context, kind, config, data, kind.previewW.toFloat(), kind.previewH.toFloat(),
            context.resources.displayMetrics.density, radius(context), isDark(context.resources), stillClock = true,
        )
        val preview = RemoteViews(context.packageName, R.layout.widget).apply {
            setImageViewBitmap(R.id.image, picture.bitmap)
            (zoneIds + R.id.clock).forEach { setViewVisibility(it, View.GONE) }
        }
        val extras = Bundle().apply { putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, preview) }
        return manager.requestPinAppWidget(component(context, kind), extras, done)
    }
}

abstract class HodWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = refresh(context)

    override fun onDeleted(context: Context, ids: IntArray) {
        val store = WidgetStore(context)
        ids.forEach(store::remove)
    }

    override fun onRestored(context: Context, old: IntArray, new: IntArray) {
        val store = WidgetStore(context)
        old.map(store::get).forEachIndexed { i, c -> store.put(new[i], c) }
        old.filterNot { it in new }.forEach(store::remove)
    }

    private fun refresh(context: Context) {
        val result = goAsync()
        HodApp.of(context).engine.launchTick { result?.finish() }
    }
}

class CounterWidget : HodWidget()
class LiveWidget : HodWidget()
class CourageWidget : HodWidget()
class TodayWidget : HodWidget()
class JourneyWidget : HodWidget()
class RingsWidget : HodWidget()
class WeekWidget : HodWidget()
class PillWidget : HodWidget()
