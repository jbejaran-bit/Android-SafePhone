#!/usr/bin/env bash
set -euo pipefail
[[ "$(adb get-serialno)" == emulator-* && "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]] || exit 2
adb install easy/app/build/outputs/apk/debug/app-debug.apk
adb install easy/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell cmd role add-role-holder --user 0 android.app.role.HOME es.safephone.easy
adb shell dpm set-active-admin es.safephone.easy/.FamilyAdmin
adb shell am instrument -w -e class es.safephone.easy.Flow#filterAndExit es.safephone.easy.test/androidx.test.runner.AndroidJUnitRunner | tee run.txt
grep -Fq 'OK (1 test)' run.txt
pkg=$(adb exec-out run-as es.safephone.easy cat files/fixture)
[[ "$pkg" =~ ^com\.[a-z.]+$ ]]
adb shell settings put secure enabled_accessibility_services es.safephone.easy/es.safephone.easy.Guard
adb shell cmd role add-role-holder --user 0 android.app.role.HOME es.safephone.easy
adb shell settings put secure accessibility_enabled 1
adb shell input keyevent KEYCODE_HOME
fail=0
foreground() { adb shell dumpsys activity activities | grep -E 'topResumedActivity=|mResumedActivity:' | head -2 || true; }
check_filter() {
    adb shell settings get secure enabled_accessibility_services
    adb shell dumpsys accessibility | grep -i Guard | cut -c1-180 | head -3 || true
    adb shell am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p "$pkg"
    sleep 4
    foreground
    foreground | grep -Fq 'es.safephone.easy/' || fail=1
}
sleep 12
echo "PRE_REBOOT $pkg"
check_filter
for cycle in 1 2; do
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
echo STARTUP_10S
foreground
adb logcat -d -s SafePhoneState | tail -4
echo POST_REBOOT_"$cycle"
adb shell dumpsys window policy | grep -Ei 'keyguard|showing=|occluded=' | head -15 || true
foreground
check_filter
echo STABILIZED
sleep 15
adb shell input keyevent KEYCODE_HOME
sleep 1
check_filter
done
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

echo WEB_PROBE
adb logcat -c
adb shell am start -a android.intent.action.VIEW -d https://example.org -n es.safephone.easy.test/.Probe
sleep 4
foreground
foreground | grep -Fq 'es.safephone.easy/' || fail=1
adb logcat -d -s SafePhoneProbe | tee web.txt
grep -Fq android.intent.action.VIEW web.txt || fail=1
adb shell pm grant es.safephone.easy.test android.permission.POST_NOTIFICATIONS
adb shell am start -n es.safephone.easy.test/.Probe -a qa.NOTIFY
sleep 4
adb shell cmd statusbar expand-notifications
sleep 2
adb shell uiautomator dump /sdcard/qa.xml
adb pull /sdcard/qa.xml qa.xml
python3 - <<'PY'
import re, subprocess, xml.etree.ElementTree as ET
for n in ET.parse("qa.xml").iter():
    if "OpenSafePhoneProbe" in n.get("text",""):
        bounds=n.get("bounds")
        print("TAP_BOUNDS",bounds,flush=True)
        a,b,c,d=map(int,re.findall(r'\d+',bounds))
        subprocess.run(["adb","shell","input","tap",str((a+c)//2),str((b+d)//2)],check=True)
        break
else: print("NOTIFICATION NOT FOUND")
PY
sleep 5
echo NOTIFICATION_RESULT
foreground
adb logcat -d -s SafePhoneProbe | tee probe.txt
grep -q qa.CLICK probe.txt
foreground | grep -Fq 'es.safephone.easy/' || fail=1
echo POST_BOOT_RECOVERY
adb shell am instrument -w -e class es.safephone.easy.Flow#exitAfterBoot es.safephone.easy.test/androidx.test.runner.AndroidJUnitRunner | tee cold.txt
grep -Fq 'OK (1 test)' cold.txt
exit "$fail"
