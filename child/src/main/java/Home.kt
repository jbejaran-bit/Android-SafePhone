package es.safephone.child

import android.os.*
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import es.safephone.*

class Home : Screen() {
    private val camera = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {
        checks=policy.issues()
    }
    private val policy by lazy { Policy(this) }
    private var pending by mutableStateOf<Pending?>(null)
    private var active by mutableStateOf(false)
    private var checks by mutableStateOf(emptyList<String>())
    private var apps by mutableStateOf(emptyMap<String,String?>())
    private var tested by mutableStateOf(false)

    private var transition=0
    private fun observeLock(initial:Boolean) {
        val token=++transition
        // 30s, not 8s: on a slow emulator/OEM the async Lock Task transition
        // can exceed 8s, and rolling back then leaves the phone unlocked
        // (Actions run #81 attempt 2: Cycle Timeout lock=true, mode=NONE).
        val deadline=SystemClock.elapsedRealtime()+30000L
        var nextRetry=0L
        fun verify() {
            if(isDestroyed || token!=transition || !policy.locked) return
            // Retry entering: startLockTask() is fire-and-forget and can be
            // dropped if the activity was not yet top-resumed; enter() is
            // idempotent (no-op unless mode is NONE). Throttled to 2s so a
            // slow transition is not spammed with startLockTask() calls
            // every poll (100ms) on OEM builds.
            val now=SystemClock.elapsedRealtime()
            if(!policy.confirmed() && now>=nextRetry) {
                nextRetry=now+2000L
                runCatching { policy.enter(this) }
            }
            if(policy.confirmed()) {
                if(pending==null) notice="Modo básico activo"
            } else if(SystemClock.elapsedRealtime()<deadline) {
                window.decorView.postDelayed({ verify() },100)
            } else {
                if(initial) runCatching { policy.rollbackUnconfirmed(this) }
                active=policy.locked
                notice=if(active) "No se pudo confirmar la protección. Solicita desbloqueo." else "Android no confirmó el bloqueo. Se retiraron las restricciones."
            }
        }
        notice="Verificando el bloqueo…"
        verify()
    }
    internal fun begin() {
        val q=Wire.challenge(policy.id,if(policy.locked) "OPEN" else "LOCK")
        pending=Pending(q,policy.keys,SystemClock.elapsedRealtime())
        qr=q
        notice="Pide autorización a un adulto. El código caduca en dos minutos."
        if(policy.server.isNotEmpty()) exchange(policy.server,policy.id,"request",q) {
            if(pending?.request==q) notice="Solicitud enviada. Espera la firma del adulto."
        }
    }
    internal fun receive(s:String) {
        val p=pending ?: return
        if(!p.accept(s,SystemClock.elapsedRealtime())) {
            notice="Firma incorrecta o caducada. Solicita otra autorización."
            return
        }
        pending=null
        qr=""
        val lock=Wire.checkRequest(p.request)=="LOCK"
        check(lock!=policy.locked)
        policy.change(this,lock)
        active=policy.locked
        tested=false
        if(active) observeLock(true)
        else notice="Restricciones retiradas. La administración sigue instalada."
    }
    override fun onResume() {
        super.onResume()
        active=policy.locked
        runCatching {
            apps=policy.apps()
            checks=policy.issues()
        }
        if(active) {
            // Fail closed: a policy re-apply failure (e.g. dialer broke)
            // must never skip entering Lock Task.
            val applied=runCatching { policy.enforce(requireEmergency=false) }.isSuccess
            runCatching { policy.enter(this) }
            if(pending==null) observeLock(false)
            if(!applied) notice="No se pudo confirmar la protección. Contacta con el adulto."
        }
    }
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        setContent {
            Page("Mi teléfono", top = {
                Button(onClick={
                    runCatching { startActivity(policy.emergency()) }.onFailure {
                        notice="No se ha abierto el marcador. Usa la opción de emergencia del sistema."
                    }
                },modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Color(0xFFA72B31))) {
                    Text("Emergencias")
                }
            }) {
                apps.entries.chunked(2).forEach { row ->
                    Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        row.forEach { (name,pkg) ->
                            FilledTonalButton(enabled=pkg!=null,modifier=Modifier.weight(1f).heightIn(min=76.dp),onClick={
                                attempt { startActivity(checkNotNull(packageManager.getLaunchIntentForPackage(pkg!!))) }
                            }) { Text(name) }
                        }
                    }
                }
                HorizontalDivider()
                Text("${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE}")
                if(!active) {
                    Text("Sin restricciones · solo pruebas")
                    checks.forEach { Text(it) }
                    VariantPanel(this@Home,policy)
                    if(policy.ready && checkSelfPermission(android.Manifest.permission.CAMERA)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
                        OutlinedButton(onClick={camera.launch(android.Manifest.permission.CAMERA)}) { Text("Permitir lectura de QR") }
                    if(checks.isEmpty() && policy.ready) {
                        Text("Antes de activar, verifica llamadas, marcador de emergencia sin llamar, accesibilidad y cámara para leer QR. La versión de publicación desactiva la depuración USB.")
                        FilterChip(tested,{tested=!tested},{Text("He realizado las comprobaciones")})
                    }
                }
                if(policy.ready) {
                    Text("Familia · "+policy.id.take(10))
                    OutlinedButton(enabled=active || (tested && checks.isEmpty()),onClick={attempt { begin() }}) {
                        Text(if(active) "Solicitar desbloqueo" else "Solicitar activación")
                    }
                    if(pending!=null) {
                        Button(onClick={scan { receive(it) }}) { Text("Leer firma del adulto") }
                        if(policy.server.isNotEmpty()) OutlinedButton(onClick={
                            exchange(policy.server,policy.id,"answer"){ receive(it) }
                        }) { Text("Comprobar respuesta remota") }
                        TextButton(onClick={pending=null; qr="";notice=""}) { Text("Cancelar solicitud") }
                    }
                }
            }
        }
    }
}
