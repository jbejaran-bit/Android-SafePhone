"""CI only. Separate from the kit. Use a disposable Android 35 AVD."""
import os
import subprocess
import sys
from pathlib import Path
import piloto

serial = subprocess.check_output(["adb","get-serialno"],text=True).strip()
if os.environ.get("GITHUB_ACTIONS")!="true" or not serial.startswith("emulator-"):
    raise SystemExit("CI emulator required")
if subprocess.check_output(["adb","-s",serial,"shell","getprop","ro.kernel.qemu"],text=True).strip()!="1":
    raise SystemExit("Emulator required")
def avd(*args):
    if args==("devices",):return "CI1234 device"
    if args[:2]!=("-s","CI1234"):raise ValueError("unexpected test transport")
    p=subprocess.run(["adb","-s",serial,*args[2:]],text=True,capture_output=True,timeout=90,check=True)
    if args[2:]==("shell","dpm","list-owners"):print(p.stdout.strip())
    return p.stdout.strip()
mode=sys.argv[1]
piloto.run(mode,avd,lambda _: mode.upper()+" 1234",Path("kit"))
print("AVD installer verified",mode)
