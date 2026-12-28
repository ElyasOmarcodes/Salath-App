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


def still_there():
    """A dead emulator answers every question with nothing, which must not read as a broken app."""
    if "yes" not in adb("shell", "echo yes"):
        sys.exit("The emulator itself is gone; nothing after this point says anything about the app. See logcat.txt")


def until(name, probe, seconds=25):
    end = time.time() + seconds
    while time.time() < end:
        if probe():
            return ok(name, True)
        time.sleep(1)
    still_there()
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


def see(label, name, seconds=30):
    """Waits for a text to appear: emulators draw in software, so fixed pauses mislead."""
    until(name, lambda: any(label in n.get("text", "") + n.get("content-desc", "") for n in nodes()), seconds)


def go(link):
    sh(f"am start -W -a android.intent.action.VIEW -d hod://{link} -n {PKG}/.MainActivity")
    time.sleep(2.2)


def pid():
    return sh(f"pidof {PKG}").strip()


def guard_alive():
    return "GuardService" in sh(f"dumpsys activity services {PKG}") and "isForeground=true" in sh(f"dumpsys activity services {PKG}")


def alarm_armed():
    # Only alarms still waiting count: newer Androids also print the removed ones.
    return re.search(rf"Alarm\{{[^}}\n]*\b{re.escape(PKG)}\}}\s*\n\s*tag=\S*{re.escape(PKG)}\.TICK", sh("dumpsys alarm")) is not None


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
# Written as it happens, so it survives the emulator.
live_log = subprocess.Popen(f"adb logcat -v time > '{OUT}/logcat.txt'", shell=True)

# ---- first run
start = sh(f"am start -W -n {PKG}/.MainActivity")
print(start.strip())
time.sleep(4)
ok("starts", bool(pid()))
see("ژوندي ویجټونه", "welcome page is drawn")
time.sleep(2)
shot("01-welcome")
tap("دوام")
tap("دوام")
tap("سګرټ")
shot("02-pick")
tap("دوام")
shot("03-ready")
tap("هوډ مې وکړ")
time.sleep(3)
still_there()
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
    time.sleep(3)
    shot("20-pin-dialog")
    # Older launchers title the window "Add to Home screen", so their button comes first.
    tap("add automatically", "add to home", "add widget", "add", seconds=15)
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
live_log.terminate()
with open(f"{OUT}/logcat.txt", errors="replace") as f:
    log = f.read()
crashes = [l for l in log.splitlines() if "FATAL EXCEPTION" in l or f"ANR in {PKG}" in l]
ours = [l for l in log.splitlines() if re.search(rf"Process: {PKG}|ANR in {PKG}|Hod\s*\(|tick failed", l)]
ok("no crash, no failed tick", not ours, "; ".join(ours[:4]))
print("crash lines on the device:", crashes[:4])
sys.exit(f"{len(failures)} failed: {failures}" if failures else 0)
