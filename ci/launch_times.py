#!/usr/bin/env python3
"""
Compares how fast the last release and this build open, on the same emulator one after the other.
Usage: python3 ci/launch_times.py last-release.apk this-build.apk
Only prints the times: emulators vary too much to fail a build over them.
"""
import re
import statistics
import subprocess
import sys
import time

PKG = "io.github.shoalapps.swordfish"


def adb(*args):
    return subprocess.run(["adb", *args], capture_output=True, text=True, timeout=240).stdout


def opening_ms(apk):
    trial = apk.partition("@")[2]
    activity = "TrialActivity" if trial == "oldsplash" else "MainActivity"
    adb("shell", "am", "force-stop", PKG)
    adb("logcat", "-c")
    time.sleep(3)
    found = re.search(r"TotalTime: (\d+)", adb("shell", "am", "start", "-W", "-n", f"{PKG}/.{activity}", *(["--es", "trial", trial] if trial else [])))
    full = None
    deadline = time.time() + (4 if "106" in apk else 12)
    while not full and time.time() < deadline:
        time.sleep(1)
        full = re.search(r"Fully drawn " + re.escape(PKG) + r"\S*: \+(?:(\d+)s)?(\d+)ms", adb("logcat", "-d", "-s", "ActivityTaskManager"))
    if full:
        ready[apk].append(int(full.group(1) or 0) * 1000 + int(full.group(2)))
    else:
        missing[apk] += 1
    notes = re.findall(r"StartTrial\s*(?:\(\s*\d+\))?: (.*)", adb("logcat", "-d", "-s", "StartTrial"))
    if notes:
        print(f"[launch times] {trial or 'as is'}: {found.group(1) if found else None} ms; {', '.join(n.strip() for n in notes)}")
    return int(found.group(1)) if found else None


# Tests switch animations off, but people have them on.
scale = adb("shell", "settings", "get", "global", "animator_duration_scale").strip()
adb("shell", "settings", "put", "global", "animator_duration_scale", "1")
# Taking turns, and turns at going first: a runner that slows down part way affects both.
times = {apk: [] for apk in sys.argv[1:]}
first = {apk: [] for apk in sys.argv[1:]}
ready = {apk: [] for apk in sys.argv[1:]}
missing = {apk: 0 for apk in sys.argv[1:]}
for turn in range(4):
    for apk in sys.argv[1:] if turn % 2 == 0 else sys.argv[:0:-1]:
        adb("uninstall", PKG)
        if "Success" not in adb("install", "-g", apk.partition("@")[0]):
            print(f"[launch times] {apk} did not install")
            continue
        first[apk].append(opening_ms(apk))
        times[apk] += [t for t in (opening_ms(apk) for _ in range(4)) if t]
adb("uninstall", PKG)
adb("shell", "settings", "put", "global", "animator_duration_scale", scale if re.fullmatch(r"[0-9.]+", scale) else "1")
for apk, all_times in times.items():
    if all_times:
        print(f"[launch times] {apk}: median {statistics.median(all_times):.0f} ms, all {sorted(all_times)}, first after installing {first[apk]}")
for apk in sys.argv[1:]:
    print(f"[launch times] {apk}: Home ready {sorted(ready[apk])}, not within 15 s {missing[apk]} times")
