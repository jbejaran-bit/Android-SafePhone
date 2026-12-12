#!/usr/bin/env bash
set -euo pipefail
adb install child/build/outputs/apk/debug/child-debug.apk
adb install parent/build/outputs/apk/debug/parent-debug.apk
check_screen() {
    adb shell am start -W -n "$1"
    sleep 3
    adb shell uiautomator dump /sdcard/screen.xml
    adb exec-out cat /sdcard/screen.xml > screen.xml
    grep -Fq "$2" screen.xml
    rm screen.xml
}
check_screen es.safephone.parent/.Family "Mi familia"
check_screen es.safephone.child/.Home "Emergencias"
adb shell dpm set-device-owner es.safephone.child/.Admin
adb shell am force-stop es.safephone.child
check_screen es.safephone.child/.Home "Falta vinculación por QR"
adb shell dumpsys device_policy > policy.txt
grep -Fq 'es.safephone.child' policy.txt
echo "Installed both apps, tested start and unpaired owner state"
adb install child/build/outputs/apk/androidTest/debug/child-debug-androidTest.apk
adb shell am instrument -w es.safephone.child.test/androidx.test.runner.AndroidJUnitRunner | tee instrumentation.txt
grep -Fq 'OK (1 test)' instrumentation.txt
