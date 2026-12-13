package es.safephone.easy

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/** Opt-in system confirmation only. No password, lock, camera or wipe policies. */
class FamilyAdmin:DeviceAdminReceiver()

class Administration(context:Context) {
    private val service=context.getSystemService(DevicePolicyManager::class.java)
    private val receiver=ComponentName(context,FamilyAdmin::class.java)
    val active get()=service?.isAdminActive(receiver)==true
    fun request()=Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
        .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN,receiver)
        .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
            "Opcional. Android puede exigir desactivar este administrador antes de desinstalar. SafePhone no solicita borrar datos ni cambiar la contraseña. Puedes retirarlo desde Acceso familiar o Ajustes.")
    fun release() {
        if(active) service?.removeActiveAdmin(receiver)
    }
}
