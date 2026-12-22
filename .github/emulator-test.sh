#!/usr/bin/env bash
# Installs the app on the running emulator, tests it and collects screenshots.
set -x
adb install -r composeApp/build/outputs/apk/debug/composeApp-debug.apk
adb install -r composeApp/build/outputs/apk/androidTest/debug/composeApp-debug-androidTest.apk
# The emulator is slow; its own "isn't responding" pop-ups would cover the app.
adb shell settings put global hide_error_dialogs 1
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS
adb logcat -c
adb shell am instrument -w com.mjolnir.musicplayer.test/androidx.test.runner.AndroidJUnitRunner | tee test.log
adb logcat -d > logcat.txt
adb pull /sdcard/Android/data/com.mjolnir.musicplayer/files/screenshots screenshots
set +x
for f in screenshots/*.jpg; do echo "SHOT $(basename "$f") $(base64 -w0 "$f")"; done
grep -q "^OK (" test.log
