#!/usr/bin/env python3
"""Temporary: repeats the first run until the emulator dies, and keeps the evidence."""
import glob, os, re, subprocess, sys, time
import xml.etree.ElementTree as ET
APK, OUT, ROUNDS = sys.argv[1], sys.argv[2], int(sys.argv[3])
os.makedirs(OUT, exist_ok=True)
PKG = "app.hod"

def adb(*a, t=40):
    try:
        r = subprocess.run(["adb", *a], capture_output=True, timeout=t)
        return r.stdout.decode(errors="replace") + ("" if r.returncode == 0 else "\n!adb " + r.stderr.decode(errors="replace"))
    except subprocess.TimeoutExpired:
        return "!adb timeout"

def alive(): return "yes" in adb("shell", "echo yes", t=15)
def qemu(): return subprocess.run("pgrep -f qemu-system", shell=True, capture_output=True).stdout.decode().split()

def tap(label):
    for _ in range(12):
        x = adb("shell", "uiautomator dump /sdcard/u.xml >/dev/null 2>&1; cat /sdcard/u.xml")
        if "<hierarchy" in x:
            for n in ET.fromstring(x[x.index("<?xml"):x.index("</hierarchy>") + 12]).iter("node"):
                if label in n.get("text", "") + n.get("content-desc", ""):
                    a, b, c, d = map(int, re.findall(r"\d+", n.get("bounds")))
                    adb("shell", f"input tap {(a + c) // 2} {(b + d) // 2}")
                    time.sleep(1.2)
                    return True
        if not qemu(): return False
        time.sleep(1)
    return False

time.sleep(3)
print(adb("install", "-r", APK, t=300).strip())
adb("shell", f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
log = subprocess.Popen(f"adb logcat -v threadtime > {OUT}/logcat.txt", shell=True)
result = "survived"
for i in range(1, ROUNDS + 1):
    adb("shell", f"pm clear {PKG}"); adb("shell", f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
    adb("shell", f"am start -W -n {PKG}/.MainActivity"); time.sleep(3)
    steps = [tap(x) for x in ("دوام", "دوام", "سګرټ", "دوام", "هوډ مې وکړ")]
    time.sleep(6)
    ok = alive()
    print(f"round {i}: steps={steps} alive={ok} qemu={len(qemu())}", flush=True)
    if not ok:
        result = f"DIED in round {i} after step {sum(steps)}"
        break
print("RESULT", result, flush=True)
time.sleep(3)
log.kill()
if result != "survived":
    time.sleep(5)
    print("--- last guest lines")
    print("\n".join(open(f"{OUT}/logcat.txt", errors="replace").read().splitlines()[-60:]))
