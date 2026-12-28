# هوډ · Hod

An Android app for changing habits: quit a bad one or grow a good one, count every
day from the first to the last, and keep courage on the home screen. Kotlin and
Jetpack Compose, in Pashto (default, right to left) and English, with an iOS 27
Liquid Glass look. It works offline and has no internet permission.

| Page | What it does |
|---|---|
| نن Today | Live counters for habits being quit, one-tap checks for habits being built, week strip, line of the day |
| پرمختګ Progress | Totals, this week, a 17-week heat map, badges, every habit against its goal |
| روحیه Courage | Lines of courage to swipe through, keep and share |
| ویجټونه Widgets | Live previews of all eight widgets, choice of habit and look, looks to be earned, one-tap placing |
| ترتیبات Settings | Theme, glass, language, calendar, digits, messages, backup |
| Habit | Journey map from day 1 to the goal, milestones, calendar, statistics, past runs |
| بله مرحله Next stage | After a goal: a bigger climb, a little more, the open road or a number of one's own |
| د هوډ غر The mountain | Eleven ranks from the first day to the thousandth on one winding path, and the stages behind |
| بېړنۍ مرسته Urge help | Guided 4-4-6 breathing and the user's own reason, for the hard minute |

A missed day of a habit being built never erases progress: it stays on the map and
the road grows by one day. A slip closes a run and keeps it in the history.

## After the goal

Meeting a goal never ends a habit. The count goes on to the next milestone, the app asks
where to go next, on the first page, in the shade and on widgets, and keeps the question
open until it is answered. The rules live in [`Stages.kt`](app/src/main/kotlin/app/hod/domain/Stages.kt):

- `NextStage`: the climb to the next rank, or a small step
- `Rank`: earned by days, never lost to a slip
- `Reward`: widget looks that open at 7, 40, 90 and 365 days
- `Coach`: at most one message a day: the next stage, a record within reach, a goal that
  is near, a day missed yesterday, and a recap on Friday
- `WeekGoal`: one full day more than the week before

## Widgets of any size

Every widget is painted for the exact size the launcher gives it, from a single 40 dp cell
to a whole page, and picks a layout to suit: a disc, a row, a column, a square or a full
card. `WidgetSizesTest` photographs all of them at seventeen sizes.

## Build

```bash
./gradlew :app:testDebugUnitTest   # logic, database, notifications, widgets, page screenshots
./gradlew :app:assembleRelease     # app/build/outputs/apk/release/app-release.apk
```

JDK 17 or newer and Android platform 37.2 are needed. Page screenshots land in
`app/build/shots`.

[`hod-android.yml`](../.github/workflows/hod-android.yml) does the same on every push
that touches this folder, attaches the APK to the run as `hod-apk`, then installs that
APK on emulators and drives it with [`ci/smoke.py`](ci/smoke.py): first run, every page,
placing a widget, killing the process, moving the clock a day, and a boot.
[`ci/upgrade.py`](ci/upgrade.py) updates the first version with a habit and a widget in
it, measures both versions at the same tasks (the table is in the run's summary), shrinks
the widget by hand and meets a ninety-day goal.

## Signing

`signing/sideload-debug.keystore` is a **public debug key**. It exists only so that each
APK installs over the previous one. Anyone can sign with it, so do not publish with it.
For the Play Store, create a private key and add the repository secrets
`HOD_KEYSTORE_BASE64`, `HOD_KEYSTORE_PASSWORD`, `HOD_KEY_ALIAS` and `HOD_KEY_PASSWORD`;
the workflow then uses it. An app signed with a new key must be reinstalled, so export
a backup from Settings first.

Google Play also reviews `USE_EXACT_ALARM`, the battery-optimisation request and the
`specialUse` foreground service; each needs a declaration in the Play Console.

## How it stays awake

Everything ends in one function, `Engine.tick()`: handle what has come due since the
last tick, repaint the widgets, arm the next alarm. A late wake-up delays an event and
never loses it. Any one of these sources is enough to bring the others back:

- an exact alarm for the next event (day turn, midnight, reminder, new line)
- WorkManager, about every 15 minutes
- the launcher's own widget update, every 30 minutes
- boot, app update, clock, time-zone and language changes
- `GuardService`: a live notification that also hears the screen turn on

The seconds on widgets are a `Chronometer` drawn by the launcher, so they tick even while
the app's process is gone. The "تل فعال" page checks the permissions that matter and opens
the autostart settings of Xiaomi, Oppo, Vivo, Huawei, Honor, Tecno and Samsung phones.
Android itself does not let any app run again after the user force-stops it, until they
open it once.

## Credits

[Vazirmatn](https://github.com/rastikerdar/vazirmatn) (OFL), [Phosphor Icons](https://phosphoricons.com)
(MIT), [Backdrop](https://github.com/Kyant0/AndroidLiquidGlass) (Apache 2.0). Smoking recovery
facts: WHO fact sheet on the health benefits of smoking cessation.
