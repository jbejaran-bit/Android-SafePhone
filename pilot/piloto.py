"""SafePhone Piloto - Windows, Python 3.9+. No external Python dependencies."""
import hashlib
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
ADB = ROOT / "platform-tools" / ("adb.exe" if sys.platform == "win32" else "adb")
PKG = "es.safephone.child.pilot"
ADMIN = PKG + "/es.safephone.child.Admin"

def require(ok, msg):
    if not ok:
        raise ValueError(msg)

def bridge(*args):
    require(ADB.is_file(), "Falta platform-tools/adb. Consulta LEEME.txt.")
    p = subprocess.run([str(ADB), *args], capture_output=True, timeout=90, encoding="utf-8", errors="replace")
    require(p.returncode == 0, "Fallo de ADB. Comprueba el cable y la autorizacion. Revisa el estado antes de repetir.")
    return p.stdout.strip()

def checksum(file):
    return hashlib.sha256(file.read_bytes()).hexdigest()

def run(mode, adb=bridge, ask=input, root=ROOT):
    require(mode in ("comprobar","instalar","preparar","retirar"), "Modo desconocido.")
    rows = [r for r in adb("devices").splitlines() if r.strip() and not r.startswith("List of devices")]
    require(len(rows)==1, "Conecta un solo movil de prueba por USB. Cierra los emuladores.")
    match = re.fullmatch(r"([a-zA-Z0-9_-]+)\s+device", rows[0])
    require(match and not match[1].startswith(("emulator-", "adb-")), "Usa un movil USB autorizado y desbloqueado.")
    serial = match[1]
    def device(*args):
        return adb("-s", serial, *args)
    def shell(*args):
        return device("shell", *args)
    def owners():
        return shell("dpm","list-owners")
    def free(o):
        return re.fullmatch(r"(?:no|0) owners:?", o.strip(), re.I)
    def ours(o):
        return any(ADMIN in line and re.search(r"Device\s*Owner",line,re.I) for line in o.splitlines())
    def confirm():
        token = mode.upper()+" "+serial[-4:]
        require(ask("Escribe "+token+" para confirmar en este movil: ").strip()==token,"Cancelado.")
    print("Modelo:",shell("getprop","ro.product.model")," / Serie termina en",serial[-4:])
    owner = owners()
    if mode=="retirar":
        require(ours(owner),"No se ha identificado el administrador del piloto.")
        print("Retirar la administracion de prueba. Desbloquea primero desde Familia si es posible.")
        confirm()
        result = shell("dpm","remove-active-admin",ADMIN)
        require("Success" in result and free(owners()), "Retirada sin confirmar. Comprueba el movil.")
        print("Administrador retirado. Comprueba Inicio y Ajustes. Desinstala el piloto antes de repetir.")
        return
    if mode=="comprobar" and ours(owner):
        print("Piloto administrado. Para terminar usa Retirar.")
        return
    require(free(owner), "No se confirma que el movil este libre de administracion. No continues.")
    sdk = shell("getprop","ro.build.version.sdk")
    require(sdk.isdigit() and int(sdk)>=31,"Se requiere Android 12 o superior.")
    users = shell("pm","list","users")
    require(users.count("UserInfo{")==1 and "UserInfo{0:" in users and shell("am","get-current-user")=="0",
            "Hace falta un unico usuario principal, sin otros perfiles.")
    count = shell("dumpsys account | grep -E 'Accounts: [0-9]+'")
    require(re.fullmatch(r"Accounts:\s*0",count),"No se confirma que este libre de cuentas. No borres nada.")
    if mode=="comprobar":
        print("Comprobaciones iniciales superadas. No se ha instalado ni activado nada.")
        return
    apk = root/"child-pilot.apk"
    sha = checksum(apk)
    require(sha+"  child-pilot.apk" in (root/"SHA256SUMS.txt").read_text().splitlines(),"El APK no coincide con el kit.")
    present = shell("pm","list","packages",PKG)
    if mode=="instalar":
        require(not present,"Ya hay una instalacion. No se reemplazara.")
        confirm()
        require("Success" in device("install","-t",str(apk)), "No se confirma la instalacion.")
        print("Instalado sin administrar. Abre SafePhone Piloto y revisa las aplicaciones.")
        return
    require(present=="package:"+PKG, "Instala primero el piloto.")
    path = re.fullmatch(r"package:(/data/app/[A-Za-z0-9_./=+~-]+/base\.apk)",shell("pm","path",PKG))
    require(path and shell("sha256sum",path[1]).split(" ")[0]==sha,"No se ha verificado el APK instalado.")
    print("Conceder administracion completa al piloto. Solo en un dispositivo vacio de pruebas.")
    confirm()
    result = shell("dpm","set-device-owner",ADMIN)
    require("Success" in result and ours(owners()),"Alta sin confirmar. Revisa el estado antes de continuar.")
    print("Administracion confirmada. Ensaya Retirar antes de vincular los dos adultos.")

if __name__=="__main__":
    try:
        run(sys.argv[1].lower() if len(sys.argv)==2 else "comprobar")
    except (ValueError, OSError, subprocess.SubprocessError, EOFError) as err:
        print("DETENIDO:",err)
        sys.exit(1)
