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


def opening_ms():
    adb("shell", "am", "force-stop", PKG)
    time.sleep(3)
    found = re.search(r"TotalTime: (\d+)", adb("shell", "am", "start", "-W", "-n", f"{PKG}/.MainActivity"))
    time.sleep(4)
    return int(found.group(1)) if found else None


# Old, new, old, new: a runner that slows down part way affects both.
times = {apk: [] for apk in sys.argv[1:]}
first = {apk: [] for apk in sys.argv[1:]}
for _ in range(2):
    for apk in sys.argv[1:]:
        adb("uninstall", PKG)
        if "Success" not in adb("install", "-g", apk):
            print(f"[launch times] {apk} did not install")
            continue
        first[apk].append(opening_ms())
        times[apk] += [t for t in (opening_ms() for _ in range(6)) if t]
adb("uninstall", PKG)
for apk, all_times in times.items():
    if all_times:
        print(f"[launch times] {apk}: median {statistics.median(all_times):.0f} ms, all {sorted(all_times)}, first after installing {first[apk]}")
