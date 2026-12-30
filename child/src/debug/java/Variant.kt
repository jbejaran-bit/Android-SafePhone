package es.safephone.child

import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.os.Build
import android.os.PersistableBundle
import android.os.UserManager
import androidx.compose.material3.*
import androidx.compose.runtime.*
import es.safephone.Wire

internal val virtualLab = Build.HARDWARE in setOf("ranchu","goldfish") && Build.MODEL.contains("sdk",true)

internal object CableEnrollment {
    fun enroll(p:Policy, first:String, second:String) {
        check(virtualLab && p.owner && !p.ready)
        require(first.startsWith("KEY.") && second.startsWith("KEY."))
        val extras=PersistableBundle().apply {
            putString("primary",first.drop(4))
            putString("backup",second.drop(4))
            putString("id",Wire.nonce())
        }
        p.bind(Intent().putExtra(DevicePolicyManager.EXTRA_PROVISIONING_ADMIN_EXTRAS_BUNDLE,extras))
        check(p.ready)
    }
}

@Composable internal fun VariantPanel(home:Home,p:Policy) {
    if(!virtualLab || !p.owner || p.ready) return
    var first by remember { mutableStateOf("") }
    Text("Emulador de laboratorio · conserva ADB y admite apps ausentes.")
    OutlinedButton(onClick={home.scan { code ->
        require(code.startsWith("KEY."))
        Wire.key(code.drop(4))
        if(first.isEmpty()) first=code
        else {
            CableEnrollment.enroll(p,first,code)
            home.recreate()
        }
    }}) { Text(if(first.isEmpty()) "Leer clave principal" else "Leer clave de reserva") }
}

internal fun applicable(flags:List<String>) =
    if(virtualLab) flags - UserManager.DISALLOW_DEBUGGING_FEATURES else flags
internal fun requireAllApps() = !virtualLab
internal fun requireSecureLock() = !virtualLab
