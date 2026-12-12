"""Check actual DEX contents and application IDs, with a positive debug control."""
import os, subprocess, zipfile, re
from pathlib import Path
base=Path("child/build/outputs/apk")
aapt=Path(os.environ["ANDROID_HOME"])/"build-tools/35.0.0/aapt"
for lab in (True,False):
    apk=base/("debug/child-debug.apk" if lab else "release/child-release-unsigned.apk")
    package="es.safephone.child"+(".lab" if lab else "")
    info=subprocess.check_output([aapt,"dump","badging",apk],text=True)
    assert ("package: name='"+package+"'") in info
    assert ("application-debuggable" in info)==lab
    with zipfile.ZipFile(apk) as f:
        dex=b"".join(f.read(n) for n in f.namelist() if re.fullmatch(r'classes\d*\.dex',n))
        assert b'Les/safephone/child/Home;' in dex
        for marker in (b'Les/safephone/child/CableEnrollment;',b'Leer clave principal',b'Leer clave de reserva'):
            assert (marker in dex)==lab,marker
        assert b'Les/safephone/child/Cycle;' not in dex
    print(package,"lab enrollment present:",lab)
