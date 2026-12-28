#!/usr/bin/env python3
"""Drives the release APK on a real Android system through adb.

Walks first run, every page, pins widgets, then attacks the "never sleeps"
promise: kills the process, moves the clock a day ahead and replays a boot,
checking after each that the counter, the alarm and the widgets are alive.
"""
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PKG = "app.hod"
APK, OUT = sys.argv[1], sys.argv[2]
os.makedirs(OUT, exist_ok=True)
failures = []


def adb(*args, check=False, raw=False, timeout=90):
    r = subprocess.run(["adb", *args], capture_output=True, timeout=timeout)
    if check and r.returncode:
        sys.exit(f"adb {' '.join(args)} failed: {r.stderr.decode()} {r.stdout.decode()}")
    return r.stdout if raw else r.stdout.decode(errors="replace")


def sh(command, **kw):
    return adb("shell", command, **kw)


def ok(name, passed, detail=""):
    print(("PASS " if passed else "FAIL ") + name + (f"  [{detail}]" if detail and not passed else ""), flush=True)
    if not passed:
        failures.append(name)


def until(name, probe, seconds=25):
    end = time.time() + seconds
    while time.time() < end:
        if probe():
            return ok(name, True)
        time.sleep(1)
    ok(name, False, "timed out")


def shot(name):
    with open(f"{OUT}/{name}.png", "wb") as f:
        f.write(adb("exec-out", "screencap", "-p", raw=True))


def nodes():
    for _ in range(4):
        sh("rm -f /sdcard/ui.xml; uiautomator dump /sdcard/ui.xml")
        text = adb("exec-out", "cat", "/sdcard/ui.xml")
        if "<hierarchy" in text:
            return list(ET.fromstring(text[text.index("<?xml"):]).iter("node"))
        time.sleep(1)
    return []


def tap(*labels, seconds=20, required=True):
    """Taps the first node whose text or description contains one of the labels."""
    end = time.time() + seconds
    while time.time() < end:
        for label in labels:
            for n in nodes():
                if label.lower() in (n.get("text", "") + "\n" + n.get("content-desc", "")).lower():
                    x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
                    sh(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2}")
                    time.sleep(1.6)
                    return True
        time.sleep(1)
    if required:
        ok(f"found on screen: {labels[0]}", False)
        shot("missing-" + str(len(failures)))
    return False


def go(link):
    sh(f"am start -W -a android.intent.action.VIEW -d hod://{link} -n {PKG}/.MainActivity")
    time.sleep(2.2)


def pid():
    return sh(f"pidof {PKG}").strip()


def guard_alive():
    return "GuardService" in sh(f"dumpsys activity services {PKG}") and "isForeground=true" in sh(f"dumpsys activity services {PKG}")


def alarm_armed():
    return f"{PKG}.TICK" in sh("dumpsys alarm")


def notified(channel):
    return bool(re.search(rf"pkg={PKG}.*?channel={channel}|{PKG}[\s\S]{{0,900}}?channelId='?{channel}|channel={channel}[ ,]", sh("dumpsys notification --noredact")))


api = int(sh("getprop ro.build.version.sdk"))
print("Android API", api, sh("wm size").strip(), sh("wm density").strip())
adb("root")
time.sleep(3)
adb("wait-for-device")
sh("settings put global window_animation_scale 1")
adb("install", "-r", APK, check=True, timeout=300)
if api >= 33:
    sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
sh(f"dumpsys deviceidle whitelist +{PKG}")
adb("logcat", "-c")

# ---- first run
start = sh(f"am start -W -n {PKG}/.MainActivity")
print(start.strip())
time.sleep(4)
ok("starts", bool(pid()))
shot("01-welcome")
tap("دوام")
tap("دوام")
tap("سګرټ")
shot("02-pick")
tap("دوام")
shot("03-ready")
tap("هوډ مې وکړ")
time.sleep(3)
shot("04-today")

# ---- the heartbeat
until("live notification service runs", guard_alive)
until("exact alarm is armed", alarm_armed)
ok("heartbeat job is scheduled", PKG in sh("dumpsys jobscheduler"))

# ---- every page
for link in ("habit/1", "sos/1", "progress", "courage", "widgets", "settings", "always", "new", "home"):
    go(link)
    shot("10-" + link.replace("/", "-"))
    ok(f"page {link}", bool(pid()) and PKG in sh("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'"))

# ---- widgets
go("widgets")
if tap("کور پاڼې ته یې ورزیاته کړه"):
    shot("20-pin-dialog")
    tap("add to home", "add automatically", "add widget", "add", seconds=15)
    sh("input keyevent KEYCODE_HOME")
    time.sleep(3)
    until("widget is on the home screen", lambda: re.search(rf"{PKG}/\S*Widget", sh("dumpsys appwidget").split("Widgets:")[-1]) is not None)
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
time.sleep(1)
shot("42-celebration")

# ---- a reboot: everything the app had scheduled is gone, only the broadcast arrives
sh(f"am force-stop {PKG}")
ok("force stop clears the alarm", not alarm_armed())
sh(f"am broadcast -a android.intent.action.BOOT_COMPLETED --include-stopped-packages -p {PKG}")
until("alarm is armed after boot", alarm_armed)
until("service runs after boot", guard_alive)

log = adb("logcat", "-d", "-v", "time")
with open(f"{OUT}/logcat.txt", "w") as f:
    f.write(log)
crashes = [l for l in log.splitlines() if "FATAL EXCEPTION" in l or f"ANR in {PKG}" in l]
ours = [l for l in log.splitlines() if re.search(rf"Process: {PKG}|ANR in {PKG}|Hod\s*\(|tick failed", l)]
ok("no crash, no failed tick", not ours, "; ".join(ours[:4]))
print("crash lines on the device:", crashes[:4])
sys.exit(f"{len(failures)} failed: {failures}" if failures else 0)
