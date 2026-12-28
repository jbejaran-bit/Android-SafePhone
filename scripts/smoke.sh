#!/usr/bin/env bash
set -euo pipefail
[[ "$(adb get-serialno)" == emulator-* && "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]] || exit 2
child=es.safephone.child.lab
parent=es.safephone.parent
runner=androidx.test.runner.AndroidJUnitRunner
home=$child/es.safephone.child.Home
# On any failure, dump enough state to identify the failing stage from CI logs alone.
trap 'rc=$?; echo "SMOKE FAILED rc=$rc line=$LINENO" >&2; ls -l *.txt 2>/dev/null >&2; tail -n 30 instrumentation.txt emergency.txt cycle.txt adult.txt 2>/dev/null >&2; adb shell dumpsys activity activities 2>/dev/null | grep -Ei "locktask|mResumedActivity|topResumedActivity" | tail -12 >&2; adb logcat -d -t 200 2>/dev/null | grep -E "AndroidRuntime|TestRunner|LockTask|FATAL" | tail -40 >&2; exit $rc' ERR
# Deterministic readiness: boot complete + user unlocked (credential-encrypted
# storage, which Policy uses, is unavailable until user 0 unlocks).
adb wait-for-device
for i in {1..90}; do
    [[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]] && break
    sleep 2
done
[[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]] || { echo "boot not completed" >&2; exit 1; }
adb shell input keyevent KEYCODE_WAKEUP || true
adb shell wm dismiss-keyguard || true
for i in {1..60}; do
    adb shell dumpsys user 2>/dev/null | grep -Eq 'State: RUNNING_UNLOCKED|RUNNING_UNLOCKED' && break
    adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
    sleep 2
done
adb install child/build/outputs/apk/debug/child-debug.apk
adb install parent/build/outputs/apk/debug/parent-debug.apk
adb install child/build/outputs/apk/androidTest/debug/child-debug-androidTest.apk
adb install parent/build/outputs/apk/androidTest/debug/parent-debug-androidTest.apk
check_screen() {
    adb shell am start -W -n "$1" || true
    for i in $(seq 1 20); do
        sleep 2
        # Re-issue start: on a slow emulator the first start can land before
        # the package/activity is ready and the screen never appears.
        if (( i % 5 == 0 )); then adb shell am start -W -n "$1" >/dev/null 2>&1 || true; fi
        adb shell uiautomator dump /sdcard/screen.xml >/dev/null 2>&1 || continue
        adb exec-out cat /sdcard/screen.xml > screen.xml 2>/dev/null || continue
        if grep -Fq "$2" screen.xml; then rm screen.xml; return 0; fi
    done
    echo "check_screen: '$2' not found for $1" >&2
    cat screen.xml >&2 || true
    rm -f screen.xml
    return 1
}
check_screen "$parent/.Family" "Mi familia"
check_screen "$home" "Emergencias"
adb shell dpm set-device-owner "$child/es.safephone.child.Admin"
adb shell am force-stop "$child"
check_screen "$home" "Falta vinculación por QR"
adb shell pm grant "$child" android.permission.CAMERA
adb shell am instrument -w -e class es.safephone.child.OwnerTest "$child.test/$runner" | tee instrumentation.txt
grep -Fq 'OK (1 test)' instrumentation.txt
adb shell am instrument -w -e class es.safephone.child.EmergencyTest "$child.test/$runner" | tee emergency.txt
grep -Fq 'OK (1 test)' emergency.txt

adult() {
    local role=$1
    shift
    adb shell am instrument -w -e role "$role" "$@" "$parent.test/$runner" > adult.txt
    grep -Fq 'OK (1 test)' adult.txt || { cat adult.txt >&2; return 1; }
    adb exec-out run-as "$parent" cat files/reply
}
primary=$(adult primary)
backup=$(adult backup)
[[ "$primary" == KEY.* && "$backup" == KEY.* && "$primary" != "$backup" ]]
wait_file() {
    for i in {1..90}; do
        if adb shell run-as "$child" cat "files/$1" >/dev/null 2>&1; then return 0; fi
        kill -0 "$worker" 2>/dev/null || break
        sleep 1
    done
    cat cycle.txt
    adb shell dumpsys activity activities | grep -Ei "locktask|mResumedActivity|topResumedActivity" | tail -12 || true
    adb logcat -d -t 300 | grep -E 'AndroidRuntime|TestRunner|LockTask' | tail -50 || true
    exit 1
}
sign() {
    wait_file "$1"
    local q reply
    q=$(adb exec-out run-as "$child" cat "files/$1")
    [[ "$q" =~ ^SP1\.[A-Za-z0-9_-]{43}\.$3\.[A-Za-z0-9_-]{43}$ ]]
    reply=$(adult "$2" -e expected "$3" -e request "$q")
    [[ "$reply" == "$q".* ]]
    printf %s "$reply" | adb shell -T run-as "$child" tee files/stage >/dev/null
    adb shell run-as "$child" mv files/stage "files/$1.reply"
    echo "Signed $1 by $2"
}
cycle() {
    adb shell am instrument -w -e class es.safephone.child.Cycle -e phase "$1" -e primary "$primary" -e backup "$backup" "$child.test/$runner" >cycle.txt &
    worker=$!
}
locked() {
    adb shell dumpsys activity activities > state.txt
    grep -Eq 'mLockTaskModeState=(LOCKED|LOCK_TASK_MODE_LOCKED|1)' state.txt && grep -q "$child" state.txt
}
wait_locked() {
    for i in {1..30}; do if locked; then return 0; fi; sleep 2; done
    grep -Ei "locktask|mResumedActivity" state.txt >&2 || true
    return 1
}
cycle before
sign activate primary LOCK
wait_file readyToReboot
wait_locked
echo "Dialer opened and returned, Android LOCKED"
boot=$(adb shell cat /proc/sys/kernel/random/boot_id)
adb reboot
wait "$worker" || true
adb wait-for-device
for i in {1..120}; do
    if [[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]; then break; fi
    sleep 2
done
[[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]] || { echo "reboot: boot not completed" >&2; exit 1; }
[[ "$boot" != "$(adb shell cat /proc/sys/kernel/random/boot_id)" ]]
adb shell input keyevent KEYCODE_WAKEUP || true
for i in {1..60}; do
    adb shell dumpsys user 2>/dev/null | grep -Eq 'State: RUNNING_UNLOCKED|RUNNING_UNLOCKED' && break
    adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
    sleep 2
done
wait_locked
echo "Android LOCKED again after reboot before instrumentation"
cycle after
sign open primary OPEN
sign again primary LOCK
sign recover backup OPEN
wait "$worker"
cat cycle.txt
grep -Fq 'OK (1 test)' cycle.txt
echo "Recovery verified, restrictions cleared"
