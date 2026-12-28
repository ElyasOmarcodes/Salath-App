#!/usr/bin/env python3
"""Drives the release APK on a real Android system through adb.

Walks first run, every page, pins widgets, then attacks the "never sleeps"
promise: kills the process, moves the clock a day ahead and replays a boot,
checking after each that the counter, the alarm and the widgets are alive.
"""
import re
import sys
import time

from phone import OUT, PKG, alarm_armed, finish, first_run, go, guard_alive, notified, ok, pid, pin, record, see, sh, shot, still_there, tap, until, wake

APK = sys.argv[1]

api = wake(APK)
live_log = record()

# ---- first run
start = sh(f"am start -W -n {PKG}/.MainActivity")
print(start.strip())
time.sleep(4)
ok("starts", bool(pid()))
first_run()
shot("04-today")

# ---- the heartbeat
until("live notification service runs", guard_alive)
until("exact alarm is armed", alarm_armed)
ok("heartbeat job is scheduled", PKG in sh("dumpsys jobscheduler"))

# ---- every page
for link in ("habit/1", "sos/1", "progress", "courage", "widgets", "settings", "always", "new", "stages/1", "next/1", "home"):
    go(link)
    shot("10-" + link.replace("/", "-"))
    ok(f"page {link}", bool(pid()) and PKG in sh("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'"))

# ---- widgets
pin()
shot("21-home")

# ---- killed by the system
before = pid()
sh(f"kill -9 {before}")
time.sleep(1)
shot("30-home-after-kill")
until("comes back by itself after a kill", lambda: pid() not in ("", before), 60)
until("service is back after a kill", guard_alive, 60)
ok("alarm survives a kill", alarm_armed())

# ---- a day passes
sh("settings put global auto_time 0")
now = int(sh("date +%s"))
sh(f"date @{now + 86400 + 120}")
until("the day turns and the milestone is announced", lambda: notified("milestones"), 60)
until("alarm is armed for the new day", alarm_armed)
shot("40-home-next-day")
sh("cmd statusbar expand-notifications")
time.sleep(2)
shot("41-notifications")
sh("cmd statusbar collapse")
go("home")
see("مبارک شه", "the milestone is celebrated in the app")
time.sleep(2)
shot("42-celebration")
tap("مخ پر وړاندې")
see("بېړنۍ مرسته", "a link opens its own page after a restart")
shot("43-today-next-day")

# ---- how quickly it opens, once the system has compiled it as it does after an install
sh(f"cmd package compile -m speed-profile -f {PKG}")


def cold(component):
    times = []
    for _ in range(3):
        sh("input keyevent KEYCODE_HOME")
        time.sleep(1)
        sh(f"am force-stop {component.split('/')[0]}")
        time.sleep(1)
        found = re.search(r"TotalTime: (\d+)", sh(f"am start -W -n {component}"))
        times.append(int(found.group(1)) if found else -1)
        time.sleep(2)
    return times


print("cold start ms:", PKG, cold(f"{PKG}/.MainActivity"), "| system settings", cold("com.android.settings/.Settings"))

# ---- a reboot: everything the app had scheduled is gone, only the broadcast arrives
sh("input keyevent KEYCODE_HOME")
sh(f"am force-stop {PKG}")
time.sleep(1)
ok("force stop clears the alarm", not alarm_armed())
sh(f"am broadcast -a android.intent.action.BOOT_COMPLETED --include-stopped-packages -p {PKG}")
until("alarm is armed after boot", alarm_armed)
until("service runs after boot", guard_alive)

with open(f"{OUT}/alarms.txt", "w") as f:
    f.write(sh("dumpsys alarm"))
finish(live_log)
