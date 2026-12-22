#!/usr/bin/env bash
set -euo pipefail
[[ "$(adb get-serialno)" == emulator-* && "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]] || exit 2
child=es.safephone.child.lab
parent=es.safephone.parent
runner=androidx.test.runner.AndroidJUnitRunner
home=$child/es.safephone.child.Home
# Give the system launcher time to finish first-boot setup before installing four APKs.
adb shell am wait-for-broadcast-idle
sleep 10
adb install child/build/outputs/apk/debug/child-debug.apk
adb install parent/build/outputs/apk/debug/parent-debug.apk
adb install child/build/outputs/apk/androidTest/debug/child-debug-androidTest.apk
adb install parent/build/outputs/apk/androidTest/debug/parent-debug-androidTest.apk
check_screen() {
    adb shell am start -W -n "$1"
    sleep 3
    adb shell uiautomator dump /sdcard/screen.xml
    adb exec-out cat /sdcard/screen.xml > screen.xml
    # A slow first boot can show a Pixel Launcher ANR over the first activity.
    # Only choose Wait for that exact system dialog, never for a SafePhone ANR.
    if [[ "$1" == "$parent/.Family" ]] && grep -Fq "Pixel Launcher isn't responding" screen.xml; then
        python3 - <<'PY'
import re, subprocess, xml.etree.ElementTree as ET
nodes = ET.parse("screen.xml").findall(".//node[@package='android'][@text='Wait']")
assert len(nodes)==1
x,y,r,b=map(int,re.findall(r'\d+',nodes[0].attrib["bounds"]))
subprocess.run(["adb","shell","input","tap",str((x+r)//2),str((y+b)//2)],check=True)
PY
        sleep 6
        adb shell uiautomator dump /sdcard/screen.xml
        adb exec-out cat /sdcard/screen.xml > screen.xml
    fi
    grep -Fq "$2" screen.xml || { echo "Missing expected screen: $2"; grep -oE 'text="[^"]+"' screen.xml | head -30 || true; exit 1; }
    rm screen.xml
}
check_screen "$parent/.Family" "Mi familia"
check_screen "$home" "Emergencias"
pilot=es.safephone.child.pilot
python3 pilot/emulator.py comprobar
python3 pilot/emulator.py instalar
adb install parent/build/outputs/apk/pilot/parent-pilot.apk
check_screen "es.safephone.parent.pilot/es.safephone.parent.Family" "Leer prueba o solicitud"
check_screen "$pilot/es.safephone.child.Home" "Falta Device Owner"
adb shell dpm list-owners
python3 pilot/emulator.py preparar
check_screen "$pilot/es.safephone.child.Home" "Escanear clave del adulto principal"
adb shell dpm list-owners
python3 pilot/emulator.py retirar
check_screen "$pilot/es.safephone.child.Home" "Falta Device Owner"
adb uninstall "$pilot"
adb uninstall es.safephone.parent.pilot
echo "Pilot startup, owner enrollment and supervised removal verified"
adb shell dpm set-device-owner "$child/es.safephone.child.Admin"
adb shell am force-stop "$child"
check_screen "$home" "Falta vinculación por QR"
adb shell pm grant "$child" android.permission.CAMERA
adb shell am instrument -w -e class es.safephone.child.OwnerTest "$child.test/$runner" | tee instrumentation.txt
grep -Fq 'OK (1 test)' instrumentation.txt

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
    local phase=$1
    local task=${2:-}
    local -a args=(-w -e class es.safephone.child.Cycle -e phase "$phase" -e primary "$primary" -e backup "$backup")
    if [[ -n "$task" ]]; then args+=(-e expectedTask "$task"); fi
    # The post-boot Home is already running inside the locked task. Starting
    # normal instrumentation force-stops the target process; attach instead.
    # Preserve the assertions in Cycle: same task, lock state, signed recovery.
    if [[ "$phase" == after ]]; then args=(--no-restart "${args[@]}"); fi
    adb shell am instrument "${args[@]}" "$child.test/$runner" >cycle.txt &
    worker=$!
}
locked() {
    adb shell dumpsys activity activities > state.txt
    grep -Eq 'mLockTaskModeState=(LOCKED|LOCK_TASK_MODE_LOCKED|1)' state.txt && grep -q "$child" state.txt
}
cycle before
sign activate primary LOCK
wait_file readyToReboot
locked || { grep -Ei "locktask|mResumedActivity" state.txt; exit 1; }
echo "Dialer opened and returned, Android LOCKED"
boot=$(adb shell cat /proc/sys/kernel/random/boot_id)
adb reboot
wait "$worker" || true
adb wait-for-device
for i in {1..120}; do
    if [[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]; then break; fi
    sleep 2
done
[[ "$boot" != "$(adb shell cat /proc/sys/kernel/random/boot_id)" ]]
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
for i in {1..40}; do if locked; then break; fi; sleep 2; done
locked || { grep -Ei 'locktask|mResumedActivity' state.txt; exit 1; }
echo "Android LOCKED again after reboot before instrumentation"
task=$(grep -F 'topResumedActivity=' state.txt | grep -F "$child/es.safephone.child.Home" |
    sed -E 's/.* t([0-9]+).*/\1/' | tr -d '\r')
[[ "$task" =~ ^[0-9]+$ ]]
echo "Rebooted SafePhone Home task id $task"
pre_instrument_pid=$(adb shell pidof "$child" | tr -d '\r')
[[ "$pre_instrument_pid" =~ ^[0-9]+$ ]]
cycle after "$task"
wait_file open
post_instrument_pid=$(adb shell pidof "$child" | tr -d '\r')
[[ "$pre_instrument_pid" == "$post_instrument_pid" ]] || { echo "Instrumentation restarted locked Home: $pre_instrument_pid -> $post_instrument_pid"; exit 1; }
echo "Post-reboot instrumentation retained Home process $post_instrument_pid"
locked || { echo "Lock Task lost before signed unlock"; exit 1; }
grep -F "topResumedActivity=" state.txt | grep -F "$child/es.safephone.child.Home" | grep -Eq " t${task}([ }]|$)" || { echo "Rebooted Home task not foreground before signed unlock"; exit 1; }
echo "Confirmed locked foreground task $task before signed unlock"
sign open primary OPEN
sign again primary LOCK
sign recover backup OPEN
wait "$worker"
cat cycle.txt
grep -Fq 'OK (1 test)' cycle.txt
echo "Recovery verified, restrictions cleared"
