#!/usr/bin/env bash
set -euo pipefail
[[ "$(adb get-serialno)" == emulator-* && "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]] || exit 2
adb install easy/app/build/outputs/apk/debug/app-debug.apk
adb install easy/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell cmd role add-role-holder --user 0 android.app.role.HOME es.safephone.easy
adb shell am instrument -w es.safephone.easy.test/androidx.test.runner.AndroidJUnitRunner | tee run.txt
grep -Fq 'OK (1 test)' run.txt
