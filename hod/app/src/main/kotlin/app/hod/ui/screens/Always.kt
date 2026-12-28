package app.hod.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.AlarmManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
import android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
import android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
import android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
import android.provider.Settings.EXTRA_APP_PACKAGE
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.hod.R
import app.hod.data.Settings
import app.hod.domain.Palette
import app.hod.ui.AppModel
import app.hod.ui.components.Cell
import app.hod.ui.components.Gap
import app.hod.ui.components.Glyph
import app.hod.ui.components.Group
import app.hod.ui.components.Page
import app.hod.ui.components.SoftButton
import app.hod.ui.components.Switch
import app.hod.ui.components.block
import app.hod.ui.theme.Hod
import app.hod.ui.theme.Txt
import app.hod.ui.theme.Type
import app.hod.widget.WidgetStore

/** What the system currently allows; everything here affects whether widgets and reminders arrive. */
data class Health(val notifications: Boolean, val battery: Boolean, val exact: Boolean, val background: Boolean) {
    val problems get() = listOf(notifications, battery, exact, background).count { !it }

    companion object {
        fun read(context: Context): Health {
            val power = context.getSystemService(PowerManager::class.java)
            val alarms = context.getSystemService(AlarmManager::class.java)
            return Health(
                notifications = NotificationManagerCompat.from(context).areNotificationsEnabled(),
                battery = power.isIgnoringBatteryOptimizations(context.packageName),
                exact = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms(),
                background = Build.VERSION.SDK_INT < 28 || !context.getSystemService(ActivityManager::class.java).isBackgroundRestricted,
            )
        }
    }
}

/** Re-read whenever the user comes back from a system screen. */
@Composable
fun rememberHealth(): Health {
    val context = LocalContext.current
    var health by remember { mutableStateOf(Health.read(context)) }
    LifecycleResumeEffect(Unit) {
        health = Health.read(context)
        onPauseOrDispose { }
    }
    return health
}

private val autostartScreens = listOf(
    "xiaomi" to ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
    "redmi" to ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
    "poco" to ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
    "oppo" to ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
    "realme" to ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
    "oneplus" to ComponentName("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"),
    "vivo" to ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
    "huawei" to ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
    "honor" to ComponentName("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
    "infinix" to ComponentName("com.transsion.phonemaster", "com.cyin.himgr.autostart.AutoStartActivity"),
    "tecno" to ComponentName("com.transsion.phonemaster", "com.cyin.himgr.autostart.AutoStartActivity"),
    "itel" to ComponentName("com.transsion.phonemaster", "com.cyin.himgr.autostart.AutoStartActivity"),
    "samsung" to ComponentName("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"),
)

private fun tryStart(context: Context, vararg intents: Intent) {
    for (i in intents) if (runCatching { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
}

private fun details(context: Context) = Intent(ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))

@Composable
fun AlwaysChecks(health: Health, settings: Settings, model: AppModel, onAsked: () -> Unit = {}) {
    val s = Hod.s
    val context = LocalContext.current
    var asked by remember { mutableIntStateOf(0) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onAsked()
        // A second refusal is final for Android; only its settings page can undo it.
        if (!granted && ++asked > 1) tryStart(context, Intent(ACTION_APP_NOTIFICATION_SETTINGS).putExtra(EXTRA_APP_PACKAGE, context.packageName))
    }
    val brand = Build.MANUFACTURER.lowercase()
    val autostart = autostartScreens.firstOrNull { brand.contains(it.first) }?.second

    Group(rows = buildList {
        add {
            Check(s.pNotif, s.pNotifD, R.drawable.ic_bell_ringing, 7, health.notifications) {
                if (Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                else tryStart(context, Intent(ACTION_APP_NOTIFICATION_SETTINGS).putExtra(EXTRA_APP_PACKAGE, context.packageName))
            }
        }
        add { Check(s.pBattery, s.pBatteryD, R.drawable.ic_battery_charging, 4, health.battery) { askBattery(context) } }
        if (Build.VERSION.SDK_INT in 31..32 || !health.exact) add {
            Check(s.pExact, s.pExactD, R.drawable.ic_alarm, 5, health.exact) {
                if (Build.VERSION.SDK_INT >= 31) tryStart(context, Intent(ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")), details(context))
            }
        }
        if (!health.background) add { Check(s.pBackground, s.pBackgroundD, R.drawable.ic_warning, 6, false) { tryStart(context, details(context)) } }
        if (autostart != null) add {
            // Phones offer no way to read this one, so it is a doorway rather than a check.
            Cell(s.pAutostart, R.drawable.ic_rocket_launch, Palette.hue(0), s.pAutostartD(Build.MANUFACTURER.replaceFirstChar { it.uppercase() }), chevron = true, onClick = {
                tryStart(context, Intent().setComponent(autostart), details(context))
            })
        }
        add {
            Cell(s.pGuard, R.drawable.ic_timer, Palette.hue(1), s.pGuardD, trailing = { Switch(settings.guard, s.pGuard) { on -> model.update { it.copy(guard = on) } } })
        }
    })
}

@SuppressLint("BatteryLife")
private fun askBattery(context: Context) = tryStart(
    context,
    Intent(ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")),
    Intent(ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), details(context),
)

@Composable
private fun Check(title: String, about: String, icon: Int, hue: Int, ok: Boolean, onFix: () -> Unit) {
    val s = Hod.s
    val c = Hod.colors
    Cell(title, icon, Palette.hue(hue), about, onClick = if (ok) null else onFix, trailing = {
        if (ok) Glyph(R.drawable.ic_check_circle, 25.dp, c.green, label = s.on)
        else Txt(s.fix, Type.head, color = c.accent)
    })
}

@Composable
fun AlwaysScreen(settings: Settings, model: AppModel, onBack: () -> Unit) {
    val s = Hod.s
    val c = Hod.colors
    val context = LocalContext.current
    val health = rememberHealth()
    var beat by remember { mutableIntStateOf(0) }
    val good = health.problems == 0
    Page(
        s.always, onBack = onBack, bottom = 32.dp,
        glow = if (good) Triple(Color(0xFF3FC463), Color(0xFF22BFA6), Color(0xFF3FC463)) else Triple(Color(0xFFF5A623), Color(0xFFFF8A3D), Color(0xFFF5A623)),
    ) {
        block("intro") { Txt(s.alwaysIntro, Type.call, Modifier.fillMaxWidth().padding(horizontal = 4.dp), c.soft) }
        block("checks", top = 18.dp) { AlwaysChecks(health, settings, model) }
        block("beat", top = 22.dp) {
            val last = remember(beat, health) { WidgetStore(context).lastRefresh }
            val minutes = ((System.currentTimeMillis() - last) / 60_000).toInt().coerceAtLeast(0)
            androidx.compose.foundation.layout.Column {
                if (last > 0) Txt(s.lastBeat(minutes), Type.note, Modifier.fillMaxWidth(), c.soft, androidx.compose.ui.text.style.TextAlign.Center)
                Gap(10.dp)
                SoftButton(s.refreshNow, icon = R.drawable.ib_arrows_clockwise) { model.refresh(); beat++ }
            }
        }
    }
}
