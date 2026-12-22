package es.safephone.child

import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.os.PersistableBundle
import android.os.SystemClock
import android.os.UserManager
import androidx.compose.material3.*
import androidx.compose.runtime.*
import es.safephone.Wire

@Composable internal fun VariantPanel(home:Home, p:Policy) {
    Text("Piloto supervisado · conserva la depuración USB. Solo para un móvil de prueba.")
    if (!p.owner) {
        Text("Conecta el móvil de prueba al PC. Ejecuta Comprobar antes de Preparar. No borres datos.")
        return
    }
    if (p.ready) return
    var pairing by remember { mutableStateOf(Pairing()) }
    var step by remember { mutableIntStateOf(0) }
    var challenge by remember { mutableStateOf("") }
    val adult = if (step == 0) "principal" else "de reserva"
    HorizontalDivider()
    if (step < 2) {
        Text("Paso ${step + 1} de 2 · Adulto $adult", style=MaterialTheme.typography.titleLarge)
        if (challenge.isEmpty()) {
            Text("En Familia Piloto, pulsa «Mostrar mi clave pública». Usa dos móviles distintos.")
            Button(onClick={ home.scan { code ->
                challenge = pairing.challenge(code, SystemClock.elapsedRealtime())
                home.qr = challenge
                home.notice = "En Familia Piloto, lee este código y confirma la prueba de firma."
            } }) { Text("Escanear clave del adulto $adult") }
        } else {
            if (home.qr.isEmpty()) OutlinedButton(onClick={home.qr=challenge}) { Text("Mostrar prueba") }
            Button(onClick={ home.scan { code ->
                if (pairing.confirm(code, SystemClock.elapsedRealtime())) {
                    step = pairing.count
                    challenge = ""
                    home.qr = ""
                    home.notice = "Firma verificada. El teléfono sigue sin restricciones."
                } else home.notice = "Firma incorrecta o caducada. Vuelve a leer la clave."
            } }) { Text("Leer firma de prueba") }
            TextButton(onClick={ challenge=""; home.qr=""; home.notice="" }) { Text("Volver a leer la clave") }
        }
    } else {
        Text("Ambas firmas verificadas. Vincular no activa el bloqueo.")
        Button(onClick={ home.attempt {
            check(p.owner && !p.ready)
            val keys=pairing.keys()
            val extras=PersistableBundle().apply {
                putString("primary",keys[0])
                putString("backup",keys[1])
                putString("id",Wire.nonce())
            }
            p.bind(Intent().putExtra(DevicePolicyManager.EXTRA_PROVISIONING_ADMIN_EXTRAS_BUNDLE,extras))
            check(p.ready)
            home.recreate()
        } }) { Text("Vincular a los dos adultos") }
    }
    TextButton(onClick={ pairing=Pairing(); step=0; challenge=""; home.qr=""; home.notice="" }) { Text("Reiniciar vinculación") }
}

// This test-only build deliberately retains the supervised USB exit.
internal fun applicable(flags:List<String>) = flags - setOf(UserManager.DISALLOW_DEBUGGING_FEATURES,
    UserManager.DISALLOW_USB_FILE_TRANSFER, UserManager.DISALLOW_SAFE_BOOT, UserManager.DISALLOW_FACTORY_RESET)
internal fun requireAllApps() = false
