"""Check actual DEX contents and application IDs, with a positive debug control."""
import os, subprocess, zipfile, re
from pathlib import Path
base=Path("child/build/outputs/apk")
aapt=Path(os.environ["ANDROID_HOME"])/"build-tools/35.0.0/aapt"
for lab in (True,False):
    apk=base/("debug/child-debug.apk" if lab else "release/child-release-unsigned.apk")
    package="es.safephone.child"+(".lab" if lab else "")
    info=subprocess.check_output([aapt,"dump","badging",apk],text=True)
    manifest=subprocess.check_output([aapt,"dump","xmltree",apk,"AndroidManifest.xml"],text=True)
    assert ("package: name='"+package+"'") in info
    assert ("application-debuggable" in info)==lab
    # Positive control: the emulator-only signed broadcast receiver exists in
    # the debug variant. Its class, permission and actions must not be present
    # in the production manifest or bytecode.
    for marker in ("LabControl", "es.safephone.child.lab.permission.LAB_CONTROL"):
        assert (marker in manifest)==lab,marker
    with zipfile.ZipFile(apk) as f:
        dex=b"".join(f.read(n) for n in f.namelist() if re.fullmatch(r'classes\d*\.dex',n))
        assert b'Les/safephone/child/Home;' in dex
        for marker in (b'Les/safephone/child/CableEnrollment;',b'Leer clave principal',b'Leer clave de reserva'):
            assert (marker in dex)==lab,marker
        for marker in (b'Les/safephone/child/LabControl;',b'es.safephone.child.lab.BEGIN',b'es.safephone.child.lab.RECEIVE'):
            assert (marker in dex)==lab,marker
        assert b'Les/safephone/child/Cycle;' not in dex
    print(package,"lab enrollment and control receiver present:",lab)
