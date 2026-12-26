#!/usr/bin/env python3
"""
Walks through CuttleTube on an Android emulator, taking screenshots and
collecting crashes, so the app can be checked without a phone.
Usage: python3 ci/smoke.py CuttleTube-x86_64.apk [CuttleTube.apk CuttleTube-arm64-v8a.apk]

The first APK gets the whole tour. The others are installed over it, as an update would be, and
opened. Exits with an error if the app crashed, didn't open or didn't load any videos.
"""
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PKG = "io.github.shoalapps.swordfish"
OUT = "shots"
os.makedirs(OUT, exist_ok=True)
log_lines = []
step = 0
problems = []


def sh(cmd, timeout=60):
    try:
        r = subprocess.run(cmd, shell=True, capture_output=True, text=True, timeout=timeout)
        return r.stdout + r.stderr
    except subprocess.TimeoutExpired:
        return "TIMEOUT"


def adb(c, timeout=60):
    return sh(f"adb {c}", timeout)


def note(msg):
    print(msg, flush=True)
    log_lines.append(msg)


def require(ok, problem):
    if not ok:
        note(f"[PROBLEM] {problem}")
        problems.append(problem)


def dismiss_welcome():
    """What's new comes first, and the error report question only once that is closed."""
    for _ in range(5):
        if not (tap("Done", exact=True) or tap("No thanks", exact=True)):
            return


def app_crashes(logcat):
    """The crash reports in the log that belong to the app, each with its stack trace."""
    lines = [l for l in logcat.splitlines() if "E/AndroidRuntime" in l]
    starts = [i for i, l in enumerate(lines) if "FATAL EXCEPTION" in l] + [len(lines)]
    reports = ["\n".join(lines[a:b]) for a, b in zip(starts, starts[1:])]
    return [r for r in reports if f"Process: {PKG}," in r]


def app_freezes(logcat):
    """Android's own record of this app not responding. The emulator's launcher does it too, now and then."""
    return [l for l in logcat.splitlines() if re.search(rf"ANR in {re.escape(PKG)}\b", l)]


def size():
    m = re.search(r"(\d+)x(\d+)", adb("shell wm size"))
    return (int(m.group(1)), int(m.group(2))) if m else (1080, 2400)


W, H = 1080, 2400


def shot(name):
    global step
    step += 1
    path = f"{OUT}/{step:02d}_{name}.png"
    sh(f"adb exec-out screencap -p > {path}")
    note(f"[shot] {path} alive={alive()}")


def alive():
    return bool(adb(f"shell pidof {PKG}").strip())


def dump():
    """
    Returns a list of (text, desc, cx, cy) for every node on screen. When Android's own "isn't
    responding" box is in the way, it is told to wait first. It only counts against the app when
    the app is the one named: the emulator's launcher freezes now and then too.
    The question about error reports comes when the app is next opened, which can be at any point
    of the tour, and covers everything. It is answered as soon as it is seen.
    """
    for _ in range(3):
        nodes = read_screen()
        frozen = next((t for t, _, _, _ in nodes if t.endswith("isn't responding")), None)
        if not frozen:
            answer = next(((x, y) for t, _, x, y in nodes if t == "No thanks"), None)
            if not answer or not any(t == "Help fix bugs?" for t, _, _, _ in nodes):
                break
            note("[question] about error reports, answered")
            tap_xy(*answer)
            time.sleep(2)
            continue
        note(f"[frozen] {frozen}")
        require(not frozen.startswith("CuttleTube"), "The app stopped responding")
        for t, _, x, y in nodes:
            if t == "Wait":
                tap_xy(x, y)
        time.sleep(3)
    return nodes


def search_lengths():
    """How long the videos on screen are, in seconds."""
    found = [t for t, _, _, _ in dump() if re.fullmatch(r"(\d+:)?\d?\d:\d\d", t)]
    return [sum(int(p) * 60 ** i for i, p in enumerate(reversed(t.split(":")))) for t in found]


def read_screen():
    for _ in range(3):
        out = adb("shell uiautomator dump /sdcard/ui.xml", timeout=30)
        if "dumped" in out:
            break
        time.sleep(2)
    adb("pull /sdcard/ui.xml /tmp/ui.xml")
    nodes = []
    try:
        root = ET.parse("/tmp/ui.xml").getroot()
    except Exception:
        return nodes
    for n in root.iter("node"):
        b = re.findall(r"\d+", n.get("bounds", ""))
        if len(b) != 4:
            continue
        x1, y1, x2, y2 = map(int, b)
        nodes.append((n.get("text", ""), n.get("content-desc", ""), (x1 + x2) // 2, (y1 + y2) // 2))
    return nodes


def screen_text():
    return " | ".join(t or d for t, d, _, _ in dump() if (t or d))


def shows_videos():
    """Live videos have no view count, so a video's length or its LIVE mark counts as well."""
    return any("views" in t or t == "LIVE" or re.fullmatch(r"(\d+:)?\d+:\d\d", t) for t, _, _, _ in dump())


def tap_xy(x, y):
    adb(f"shell input tap {x} {y}")


def tap(label, exact=False, wait=2.5, bottom=False):
    nodes = dump()
    if bottom:
        nodes = sorted(nodes, key=lambda n: -n[3])
    for t, d, x, y in nodes:
        for v in (t, d):
            if v and ((v == label) if exact else (label.lower() in v.lower())):
                tap_xy(x, y)
                note(f"[tap] '{label}' at {x},{y}")
                time.sleep(wait)
                return True
    note(f"[miss] could not find '{label}'")
    return False


def swipe_up(n=1, dur=300):
    for _ in range(n):
        adb(f"shell input swipe {W // 2} {int(H * 0.75)} {W // 2} {int(H * 0.3)} {dur}")
        time.sleep(0.8)


def swipe_down(n=1, dur=300):
    for _ in range(n):
        adb(f"shell input swipe {W // 2} {int(H * 0.3)} {W // 2} {int(H * 0.75)} {dur}")
        time.sleep(0.8)


def back(wait=1.5):
    adb("shell input keyevent 4")
    time.sleep(wait)


def check_text(label, *needles):
    txt = screen_text()
    found = [n for n in needles if n.lower() in txt.lower()]
    note(f"[check] {label}: found={found} text={txt[:600]}")
    return found


def wait_for_android():
    """The emulator's Android sometimes restarts itself. Until it is back, nothing can be installed or opened."""
    for tried in range(60):
        if "package:android" in adb("shell pm list packages android", timeout=20):
            if tried:
                note(f"[android] ready after {tried} more tries. Why it restarted, if it says:")
                note(adb("logcat -b crash,system -d -t 4000 | grep -E 'FATAL EXCEPTION IN SYSTEM|WATCHDOG|system_server.*(died|exit)|Fatal signal' | tail -8"))
            return
        time.sleep(3)
    note("[android] did not come back within three minutes")


def main():
    global W, H
    apk = sys.argv[1]
    wait_for_android()
    installed = adb(f"install -r -g {apk}", timeout=180).strip()
    note(installed)
    require("Success" in installed, "The APK did not install")
    adb(f"shell pm grant {PKG} android.permission.POST_NOTIFICATIONS")
    adb("shell settings put system screen_off_timeout 1800000")
    adb("shell svc power stayon true")
    # Freezes of this app are read from the log, since the boxes about them are hidden.
    sh("sh ci/hide_launcher_freezes.sh")
    adb("logcat -c")
    W, H = size()
    note(f"screen {W}x{H}")
    for _ in range(30):
        if "1 received" in adb("shell ping -c 1 -W 2 www.youtube.com", timeout=10):
            note("network ready")
            break
        time.sleep(2)

    # 1. Home (light)
    adb("shell cmd uimode night no")
    adb(f"shell am start -n {PKG}/.MainActivity")
    time.sleep(20)
    dismiss_welcome()
    shot("home_light")
    for _ in range(6):
        if shows_videos():
            break
        time.sleep(10)
    found = check_text("home", "CuttleTube", "Shorts", "Subscriptions")
    require("Shorts" in found and "Subscriptions" in found, "Home did not open")
    require(shows_videos(), "Home did not load any videos")

    # 2. Scroll down and back up: thumbnails should still be there
    swipe_up(5)
    time.sleep(3)
    shot("home_scrolled")
    swipe_down(4, dur=250)
    time.sleep(0.3)
    shot("home_back_up_immediate")
    swipe_down(1, dur=600)
    time.sleep(1)

    # 3. Open the first video
    tap_xy(W // 2, int(H * 0.30))
    time.sleep(12)
    shot("player_opened")
    time.sleep(12)
    shot("player_after_24s")
    check_text("player", "not a bot", "Playback error", "Try again", "Comments", "Share")
    # Runs yt-dlp. YouTube may refuse this machine, so only a broken build counts as a problem.
    tap("Download", exact=True, wait=1)
    swipe_up(1)
    time.sleep(1)
    shot("watch_page_scrolled")

    # 4. Shrink to the mini player
    back(2)
    shot("mini_player")

    # 4b. The reported crash: search while a video is minimised, scroll, go back, reopen the video
    if tap("Search", exact=True, wait=3):
        adb("shell input text music")
        adb("shell input keyevent 66")
        time.sleep(10)
        swipe_up(8)
        time.sleep(4)
        swipe_up(6)
        time.sleep(4)
        shot("search_scrolled")
        note(f"[crash-check] after search scroll alive={alive()}")
        back(2)
        back(2)
        shot("back_from_search")
    mini_y = int(H * 0.842)
    tap_xy(W // 2, mini_y)
    time.sleep(4)
    shot("mini_reopened")
    note(f"[crash-check] after reopening alive={alive()}")
    back(2)
    shot("collapsed_again")
    # Leave the app and come back
    adb("shell input keyevent 3")
    time.sleep(4)
    adb(f"shell am start -n {PKG}/.MainActivity")
    time.sleep(5)
    shot("returned_to_app")
    note(f"[crash-check] after leaving and returning alive={alive()}")

    # 5. Shorts
    if tap("Shorts", exact=True, wait=18, bottom=True):
        shot("shorts_first")
        swipe_up(1)
        time.sleep(6)
        shot("shorts_second")
        swipe_up(1)
        time.sleep(4)
        shot("shorts_third")
    else:
        tap_xy(int(W * 0.375), H - 120)
        time.sleep(15)
        shot("shorts_fallback")

    # 6. Subscriptions, You
    # The screen can't be read while a Short plays, so the first tab is found by its place.
    tap_xy(int(W * 0.625), int(H * 0.958))
    time.sleep(6)
    shot("subscriptions")
    tap("You", exact=True, wait=4, bottom=True)
    shot("you")
    require("Settings" in check_text("you", "Settings", "Downloads", "History"), "The You tab did not open")

    # 7. About + unlock developer settings
    swipe_up(3)
    if tap("About CuttleTube", wait=5):
        shot("about")
        time.sleep(2)
        shot("about_morph_2s_later")
        for _ in range(7):
            tap("Version", wait=0.4)
        shot("about_after_taps")
        back()

    # 8. Settings + developer settings
    tap("Settings", exact=True, wait=3)
    shot("settings_top")
    swipe_up(3)
    shot("settings_middle")
    swipe_up(6)
    shot("settings_bottom")
    if tap("Developer settings", wait=3):
        shot("developer_top")
        swipe_up(4)
        shot("developer_bottom")
        back()
    back()

    # 9. Feed switcher: Learning feed
    tap("Home", exact=True, wait=3)
    if tap("Choose feed", wait=3):
        shot("feed_sheet")
        tap("Learning", exact=True, wait=2)
        tap_xy(W // 2, int(H * 0.12))  # tap above the sheet to close it
        time.sleep(15)
        shot("learning_feed")
        if tap("Choose feed", wait=3):
            tap("Recommended", exact=True, wait=2)
            tap_xy(W // 2, int(H * 0.12))
            time.sleep(12)
            shot("recommended_again")

    # 9b. Chart chips
    if tap("Music", exact=True, wait=10):
        shot("chip_music")
        tap("All", exact=True, wait=8)

    # 10. Search, opened by its shortcut so that it runs whatever is on screen
    adb(f"shell am start -a android.intent.action.VIEW -d materialtube://search -n {PKG}/.MainActivity")
    time.sleep(3)
    adb("shell input text android")
    adb("shell input keyevent 66")
    time.sleep(10)
    shot("search_results")
    plain = search_lengths()
    require(tap("Filters", exact=True, wait=2), "Search results had no Filters button")
    tap("This week", exact=True, wait=1)
    tap("Over 20 minutes", exact=True, wait=1)
    shot("search_filters")
    tap("Show results", exact=True, wait=10)
    shot("search_filtered")
    filtered = search_lengths()
    note(f"[search] lengths before {plain}, over 20 minutes {filtered}")
    # Only when YouTube answered the plain search: then the filtered one has to work too.
    if plain:
        require(filtered and all(s >= 1200 for s in filtered), "Search filters gave the wrong videos")
    back()
    back()

    # 10b. A channel opened from a link, its tabs, and one of its playlists
    adb(f"shell am start -a android.intent.action.VIEW -d https://www.youtube.com/@Google -n {PKG}/.MainActivity")
    time.sleep(12)
    shot("channel")
    if "Playlists" in check_text("channel", "Playlists", "Shorts", "subscribers"):
        require(tap("Search this channel", exact=True, wait=3), "A channel had no search button")
        adb("shell input text android")
        adb("shell input keyevent 66")
        time.sleep(8)
        shot("channel_search")
        require("android" in " ".join(t for t, _, _, _ in dump() if t != "android").lower() and shows_videos(), "Searching a channel found nothing")
        # Once for the keyboard, if it is still up, and once for the search.
        for _ in range(2):
            if not check_text("after channel search", "Playlists"):
                back()
        if tap("Shorts", exact=True, wait=8):
            shot("channel_shorts")
        tap("Playlists", exact=True, wait=8)
        shot("channel_playlists")
        require(re.search(r"\d+ videos", screen_text()), "A channel's playlists did not load")
        tap(" videos", wait=10)
        shot("channel_playlist")
        require(check_text("playlist", "Play all"), "A channel's playlist did not open")
        back()
    else:
        # YouTube may refuse this machine. Anything else is a broken page.
        require(check_text("channel refused", "Try again"), "A channel link did not open its page")
    back()

    # 11. Dark theme
    adb("shell cmd uimode night yes")
    time.sleep(6)
    shot("home_dark")
    tap("Shorts", exact=True, wait=12, bottom=True)
    shot("shorts_dark")
    tap("Home", exact=True, wait=3)
    adb("shell cmd uimode night no")

    # Swipe the mini player away
    adb(f"shell input swipe {int(W * 0.3)} {int(H * 0.842)} {int(W * 0.98)} {int(H * 0.842)} 200")
    time.sleep(2)
    shot("mini_swiped_away")

    # Launcher shortcut
    adb(f"shell am start -a android.intent.action.VIEW -d materialtube://search -n {PKG}/.MainActivity")
    time.sleep(3)
    shot("shortcut_search")

    # Opening again from nothing: how long it takes, and whether last time's videos are there
    for _ in range(3):
        adb(f"shell am force-stop {PKG}")
        time.sleep(2)
        launch = adb(f"shell am start -W -n {PKG}/.MainActivity")
        note("[launch] " + " ".join(re.findall(r"(?:LaunchState|TotalTime): \w+", launch)))
        time.sleep(1)
    shot("reopened_after_1s")
    # Opened a second time, the app asks about error reports
    dismiss_welcome()
    shot("reopened")
    # The opening animation, slowed down enough to photograph
    scale = adb("shell settings get global animator_duration_scale").strip()
    adb("shell settings put global animator_duration_scale 8")
    adb(f"shell am force-stop {PKG}")
    time.sleep(2)
    adb(f"shell am start -n {PKG}/.MainActivity")
    for i in range(8):
        shot(f"opening_{i}")
    adb(f"shell settings put global animator_duration_scale {scale if re.fullmatch(r'[0-9.]+', scale) else 1}")
    time.sleep(5)
    dismiss_welcome()
    require(shows_videos(), "Home had no videos after opening again")

    # Logs
    logcat = adb("logcat -d -v time", timeout=120)
    with open(f"{OUT}/logcat_full.txt", "w") as f:
        f.write(logcat)
    crashes = app_crashes(logcat)
    app_lines = [l for l in logcat.splitlines() if PKG in l or "materialtube" in l.lower() or " E/" in l]
    with open(f"{OUT}/logcat_app.txt", "w") as f:
        f.write("\n".join(app_lines[-3000:]))
    with open(f"{OUT}/crashes.txt", "w") as f:
        f.write("\n\n".join(crashes) if crashes else "no crashes")
    for line in logcat.splitlines():
        if "StreamFallback" in line or "PoToken" in line:
            note(f"[blocked video] {line[:300]}")
    # The worker handles every ordinary failure itself, so one that escapes means the build is broken.
    workers = [l for l in logcat.splitlines() if "W/VideoDownload" in l or "E/WM-WorkerWrapper" in l]
    for line in workers[:40]:
        note(f"[download] {line[:400]}")
    offline = re.compile(r"\b(403|429|5\d\d)\b|FileNotFound|UnknownHost|ConnectException|Timeout|not a bot", re.I)
    refused = [l for l in workers if "DOWNLOADER_UPDATE_FAILED" in l]
    require(all(offline.search(l) for l in refused), "The downloader's update broke, and not because of the network")
    require(not any("E/WM-WorkerWrapper" in l for l in workers), "Saving a video broke instead of failing politely")
    require(alive(), "The app was not running at the end")
    require(not crashes, f"The app crashed {len(crashes)} times")
    freezes = app_freezes(logcat)
    require(not freezes, f"The app stopped responding: {freezes[:3]}")
    for crash in crashes:
        note(crash)

    for other in sys.argv[2:]:
        adb("logcat -c")
        installed = adb(f"install -r -g {other}", timeout=180).strip()
        if "NO_MATCHING_ABIS" in installed:
            note(f"[skip] this emulator can't run {other}")
            continue
        require("Success" in installed, f"{other} did not install as an update: {installed}")
        adb(f"shell am start -n {PKG}/.MainActivity")
        time.sleep(25)
        dismiss_welcome()
        shot("updated_" + os.path.basename(other).removesuffix(".apk"))
        require(alive(), f"{other} was not running after 25 seconds")
        logcat = adb("logcat -d -v time", timeout=120)
        for crash in app_crashes(logcat):
            require(False, f"{other} crashed\n{crash}")
        require(not app_freezes(logcat), f"{other} stopped responding")

    with open(f"{OUT}/summary.txt", "w") as f:
        f.write("\n".join(log_lines))


if __name__ == "__main__":
    try:
        main()
    finally:
        with open(f"{OUT}/summary.txt", "w") as f:
            f.write("\n".join(log_lines))
    if problems:
        sys.exit("\n".join(["The smoke test failed:"] + problems))
