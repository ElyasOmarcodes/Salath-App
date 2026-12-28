#!/usr/bin/env python3
"""Updates the first public version to this build, on one phone, with a habit in it.

The habit and its widget have to survive. Along the way both versions are put
through the same scrolling, tab changes and page openings, so that the log says
whether the app got lighter or heavier. Then the goal is met, and the app has to
ask where to go next.

usage: upgrade.py OLD.apk NEW.apk shots_dir
"""
import os
import re
import sys
import time

from phone import OUT, PKG, adb, finish, first_run, go, nodes, notified, ok, pid, pin, placed, record, see, sh, shot, still_there, tap, until, wake

OLD, NEW = sys.argv[1], sys.argv[2]
HABIT = "سګرټ پرېښودل"
TABS = ["پرمختګ", "روحیه", "ویجټونه", "ترتیبات", "نن"]


def bounds(n):
    return list(map(int, re.findall(r"\d+", n.get("bounds"))))


def label(n):
    return n.get("text", "") + "\n" + n.get("content-desc", "")


# ---- how much work the same minute of use costs

def cpu():
    """Milliseconds of processor time the app has used so far."""
    stat = sh(f"cat /proc/{pid()}/stat").rsplit(")", 1)[-1].split()
    return (int(stat[11]) + int(stat[12])) * 10 if len(stat) > 12 else 0


def measured(action):
    sh(f"dumpsys gfxinfo {PKG} reset")
    before = cpu()
    action()
    used = cpu() - before
    text = sh(f"dumpsys gfxinfo {PKG}")

    def number(pattern):
        m = re.search(pattern, text)
        return float(m.group(1)) if m else -1
    return {
        "cpu ms": used, "frames": number(r"Total frames rendered: (\d+)"), "late %": number(r"Janky frames: \d+ \(([\d.]+)%"),
        "p50 ms": number(r"50th percentile: (\d+)ms"), "p90 ms": number(r"90th percentile: (\d+)ms"), "p99 ms": number(r"99th percentile: (\d+)ms"),
    }


def bench():
    # The installer hands the app its ahead-of-time rules a few seconds after the first start.
    go("home")
    time.sleep(8)
    sh(f"cmd package compile -m speed-profile -f {PKG}")
    cold = []
    for _ in range(4):
        sh("input keyevent KEYCODE_HOME")
        sh(f"am force-stop {PKG}")
        time.sleep(1.5)
        m = re.search(r"TotalTime: (\d+)", sh(f"am start -W -n {PKG}/.MainActivity"))
        cold.append(int(m.group(1)) if m else -1)
        time.sleep(3)
    w, h = map(int, re.findall(r"(\d+)x(\d+)", sh("wm size"))[-1])
    bar, card = {t: None for t in TABS}, None
    for _ in range(6):  # The running seconds can keep the page from being read at the first try.
        page = nodes()
        bar = {t: max((bounds(n) for n in page if t in label(n)), key=lambda b: b[1], default=None) for t in TABS}
        card = next((bounds(n) for n in page if HABIT in label(n)), None)
        if None not in bar.values() and card:
            break
        time.sleep(2)
    if None in bar.values() or card is None:
        ok("the first page can be measured", False, str(bar))
        shot("unmeasured")
        return {}

    def press(b):
        sh(f"input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}")

    def scroll():
        for _ in range(4):
            sh(f"input swipe {w // 2} {h * 7 // 10} {w // 2} {h * 3 // 10} 220")
            time.sleep(0.6)
            sh(f"input swipe {w // 2} {h * 3 // 10} {w // 2} {h * 7 // 10} 220")
            time.sleep(0.6)

    def tabs():
        for _ in range(2):
            for t in TABS:
                press(bar[t])
                time.sleep(0.9)

    def pages():
        # Slow enough that "back" never comes before the page and closes the app instead.
        for _ in range(4):
            press(card)
            time.sleep(2.5)
            sh("input keyevent KEYCODE_BACK")
            time.sleep(2)

    result = {"cold start ms": sorted(cold)[1]}
    for name, action in (("rest", lambda: time.sleep(8)), ("scroll", scroll), ("tabs", tabs), ("open and close", pages)):
        action()  # Once for the caches, once for the clock.
        time.sleep(1)
        for k, v in measured(action).items():
            result[f"{name}: {k}"] = v
    return result


def widget_bounds():
    """The place of the pinned widget on the home screen."""
    for n in nodes():
        if "AppWidgetHostView" in n.get("class", "") or n.get("resource-id", "").startswith(f"{PKG}:id/"):
            return bounds(n)
    return None


def resize():
    """Long-press, then drag the lower and the inner edge in, as a finger would."""
    sh("input keyevent KEYCODE_HOME")
    time.sleep(2)
    a = widget_bounds()
    if a is None:
        print("INFO the launcher does not tell where the widget is")
        return
    cx, cy = (a[0] + a[2]) // 2, (a[1] + a[3]) // 2
    sh(f"input swipe {cx} {cy} {cx} {cy} 1300")
    time.sleep(1.5)
    shot("60-resize-frame")
    sh(f"input swipe {cx} {a[3]} {cx} {a[1] + (a[3] - a[1]) // 3} 900")
    time.sleep(1.5)
    shot("61-lower")
    sh(f"input swipe {a[2]} {(a[1] + cy) // 2} {a[0] + (a[2] - a[0]) // 3} {(a[1] + cy) // 2} 900")
    time.sleep(1.5)
    shot("62-narrower")
    sh("input keyevent KEYCODE_HOME")
    time.sleep(2)
    b = widget_bounds()
    shot("63-small-widget")
    ok("the widget can be made much smaller by hand", b is not None and (b[2] - b[0]) < 0.7 * (a[2] - a[0]) and (b[3] - b[1]) < 0.7 * (a[3] - a[1]), f"{a} -> {b}")


api = wake(OLD)
live_log = record()
sh(f"am start -W -n {PKG}/.MainActivity")
first_run(shots=False)
shot("01-old-today")
pin()
shot("02-old-widget")
old = bench()

# ---- the update
adb("install", "-r", NEW, check=True, timeout=300)
time.sleep(4)
ok("the widget survives the update", placed())
sh(f"am start -W -n {PKG}/.MainActivity")
see(HABIT, "the habit survives the update")
still_there()
shot("10-new-today")
new = bench()
shot("11-new-after-bench")

lines = ["| | first version | this build |", "|---|---|---|"] + [f"| {k} | {old.get(k)} | {new.get(k)} |" for k in new]
print("\n".join(lines))
if os.environ.get("GITHUB_STEP_SUMMARY"):
    with open(os.environ["GITHUB_STEP_SUMMARY"], "a") as f:
        f.write(f"### Android API {api}\n" + "\n".join(lines) + "\n")

resize()

# ---- the goal is met
go("habit/1")
shot("30-habit")
sh("settings put global auto_time 0")
goal = 90
sh(f"date @{int(sh('date +%s')) + goal * 86400 + 600}")
time.sleep(5)
until("the goal is announced", lambda: notified("milestones"), 60)
sh("cmd statusbar expand-notifications")
time.sleep(2)
shot("31-notifications")
sh("cmd statusbar collapse")
sh("input keyevent KEYCODE_HOME")
time.sleep(2)
shot("32-home")
go("home")
see("بلې مرحلې ته دوام ورکړو", "the app asks about the next stage", 40)
time.sleep(2)
shot("33-question")
if tap("ورځو ته ځم"):
    time.sleep(2)
    go("habit/1")
    see("له ۱۸۰ ورځو څخه", "the next stage has begun")
    shot("34-next-stage")
go("stages/1")
see("د هوډ غر", "the mountain opens")
shot("35-mountain")
finish(live_log)
