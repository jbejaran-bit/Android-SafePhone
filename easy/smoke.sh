#!/usr/bin/env bash
set -euo pipefail
[[ "$(adb get-serialno)" == emulator-* && "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]] || exit 2
adb install easy/app/build/outputs/apk/debug/app-debug.apk
adb install easy/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell cmd role add-role-holder --user 0 android.app.role.HOME es.safephone.easy
adb shell dpm set-active-admin es.safephone.easy/.FamilyAdmin
adb shell am instrument -w es.safephone.easy.test/androidx.test.runner.AndroidJUnitRunner | tee run.txt
grep -Fq 'OK (1 test)' run.txt
pkg=$(adb exec-out run-as es.safephone.easy cat files/fixture)
[[ "$pkg" =~ ^com\.[a-z.]+$ ]]
adb shell settings put secure enabled_accessibility_services es.safephone.easy/es.safephone.easy.Guard
adb shell cmd role add-role-holder --user 0 android.app.role.HOME es.safephone.easy
foreground() { adb shell dumpsys activity activities | grep -E 'topResumedActivity=|mResumedActivity:' | head -2 || true; }
check_filter() {
    adb shell monkey -p "$pkg" -c android.intent.category.LAUNCHER 1 >/dev/null
    sleep 4
    foreground
    foreground | grep -Fq 'es.safephone.easy/'
}
sleep 4
echo "PRE_REBOOT $pkg"
check_filter
old=$(adb shell cat /proc/sys/kernel/random/boot_id)
adb reboot
adb wait-for-device
for i in {1..100}; do
    if [[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]; then break; fi
    sleep 2
done
[[ "$old" != "$(adb shell cat /proc/sys/kernel/random/boot_id)" ]]
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
sleep 10
echo POST_REBOOT
check_filter
for panel in expand-notifications expand-settings; do
    adb shell cmd statusbar "$panel"
    sleep 2
    echo "$panel"
    adb shell dumpsys window | grep 'mCurrentFocus=' | head -1 || true
    adb shell cmd statusbar collapse
    sleep 1
    check_filter
done
adb shell input keyevent KEYCODE_APP_SWITCH
sleep 2
echo RECENTS
foreground
adb shell input keyevent KEYCODE_HOME
sleep 1
check_filter
echo SPLIT_REQUEST
adb shell am start --windowingMode 3 -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p "$pkg" || true
sleep 3
foreground
adb shell dumpsys activity activities | grep -E 'mode=(multi-window|split-screen)' | head -2 || true
echo WEB_RESOLVER
adb shell cmd package resolve-activity --brief -a android.intent.action.VIEW -d https://example.org
echo SYSTEM_SETTINGS
for action in ACCESSIBILITY_SETTINGS HOME_SETTINGS APPLICATION_DETAILS_SETTINGS; do
    if [[ "$action" == APPLICATION_DETAILS_SETTINGS ]]; then
        adb shell am start -a "android.settings.$action" -d package:es.safephone.easy
    else
        adb shell am start -a "android.settings.$action"
    fi
    sleep 2
    foreground
    adb shell input keyevent KEYCODE_HOME
done
