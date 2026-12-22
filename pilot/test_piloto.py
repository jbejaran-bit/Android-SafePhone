import unittest, tempfile
from pathlib import Path
from piloto import ADMIN, PKG, run, checksum

class Kit(unittest.TestCase):
    def setUp(self):
        tmp=tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root=Path(tmp.name)
        apk=self.root/'child-pilot.apk'
        apk.write_bytes(b"fixture")
        self.sha=checksum(apk)
        (self.root/'SHA256SUMS.txt').write_text(self.sha+"  child-pilot.apk\n")
        self.responses={"devices":"USB1234 device","getprop ro.product.model":"TEST","getprop ro.build.version.sdk":"35",
            "dpm list-owners":"no owners","pm list users":"UserInfo{0:Owner:13}","am get-current-user":"0",
            "dumpsys account | grep -E 'Accounts: [0-9]+'":"Accounts: 0","pm list packages "+PKG:"",
            "pm path "+PKG:"package:/data/app/test/base.apk","sha256sum /data/app/test/base.apk":self.sha+"  file"}
        self.writes=[]
    def adb(self,*args):
        if args==("devices",):return self.responses["devices"]
        self.assertEqual(args[:2],("-s","USB1234"))
        cmd=" ".join(args[3:] if args[2]=="shell" else args[2:])
        if cmd in self.responses:return self.responses[cmd]
        if cmd.startswith("install -t "):self.responses["pm list packages "+PKG]="package:"+PKG
        elif cmd=="dpm set-device-owner "+ADMIN:self.responses["dpm list-owners"]="User 0: admin="+ADMIN+",DeviceOwner"
        elif cmd=="dpm remove-active-admin "+ADMIN:self.responses["dpm list-owners"]="no owners"
        else:self.fail(cmd)
        self.writes.append(cmd)
        return "Success"
    def call(self,mode,ok=True):
        run(mode,self.adb,lambda _:mode.upper()+" 1234" if ok else "no",self.root)
    def test_roundtrip(self):
        self.call("comprobar")
        self.assertFalse(self.writes)
        for mode in ["instalar","preparar","retirar"]:
            n=len(self.writes)
            with self.assertRaises(ValueError):self.call(mode,False)
            self.assertEqual(len(self.writes),n)
            self.call(mode)
            self.assertEqual(len(self.writes),n+1)
    def test_reject(self):
        for k,bad in [("devices","USB1234 device\nUSB5678 device"),("devices","USB1234 unauthorized"),
          ("devices",""),("dpm list-owners","Other DeviceOwner"),("getprop ro.build.version.sdk","30"),
          ("pm list users","UserInfo{0:} UserInfo{10:}"),("am get-current-user","10"),
          ("dumpsys account | grep -E 'Accounts: [0-9]+'","Accounts: 1"),("pm list packages "+PKG,"package:"+PKG)]:
            old=self.responses[k]; self.responses[k]=bad
            with self.subTest(k=k,bad=bad), self.assertRaises(ValueError):self.call("instalar")
            self.responses[k]=old
        with self.assertRaises(ValueError): self.call("retirar")
        (self.root/"child-pilot.apk").write_bytes(b"changed")
        with self.assertRaises(ValueError): self.call("instalar")
        self.assertFalse(self.writes)
    def test_wrong_installed_apk(self):
        self.call("instalar")
        self.responses["sha256sum /data/app/test/base.apk"]="other"
        with self.assertRaises(ValueError): self.call("preparar")
        self.assertEqual(len(self.writes),1)
