#!/bin/sh
# The emulator's own launcher sometimes freezes, and Android's box about it then takes every tap and
# swipe meant for the app. Android only reads this setting when its configuration changes, so
# dark mode is switched on and off to make it look.
adb shell settings put global hide_error_dialogs 1
adb shell cmd uimode night yes
sleep 2
adb shell cmd uimode night no
sleep 2
