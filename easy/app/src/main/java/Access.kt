package es.safephone.easy

import android.accessibilityservice.AccessibilityService
import android.app.role.RoleManager
import android.content.*
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import android.view.accessibility.AccessibilityEvent
import androidx.compose.runtime.mutableStateOf
import java.security.SecureRandom
import java.util.Base64

fun Context.ownsHome() = getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_HOME)==true

class Access(c:Context) {
    private val data=c.getSharedPreferences("access",Context.MODE_PRIVATE)
    val configured get()=data.contains("digest")
    val enabled get()=data.getBoolean("on",false)
    val remaining get()=(data.getLong("retry",0)-System.currentTimeMillis()).coerceIn(0,60000)
    fun enable(on:Boolean) = data.edit().putBoolean("on",on && configured).commit()
    fun create(pin:String) {
        check(!configured)
        val salt=ByteArray(16).also { SecureRandom().nextBytes(it) }
        val encoder=Base64.getEncoder()
        check(data.edit().putString("salt",encoder.encodeToString(salt))
            .putString("digest",encoder.encodeToString(Rules.derive(pin,salt))).commit())
    }
    fun verify(pin:String):Boolean {
        if(!configured || remaining>0) return false
        fun bytes(name:String)=Base64.getDecoder().decode(data.getString(name,null)!!)
        val ok=Rules.matches(pin,bytes("salt"),bytes("digest"))
        val count=if(ok) 0 else data.getInt("fails",0)+1
        check(data.edit().putInt("fails",count%5)
            .putLong("retry",if(count>=5) System.currentTimeMillis()+60000 else 0L).commit())
        return ok
    }
}

class Catalog(private val c:Context) {
    private val pm=c.packageManager
    private val phone=c.getSystemService(TelecomManager::class.java)
    val dialer=phone?.defaultDialerPackage
    private val sms=Telephony.Sms.getDefaultSmsPackage(c)
    fun system(pkg:String)=runCatching {
        pm.getApplicationInfo(pkg,0).flags and ApplicationInfo.FLAG_SYSTEM!=0
    }.getOrDefault(false)
    private fun installed(vararg options:String)=options.firstOrNull {
        system(it) && pm.getLaunchIntentForPackage(it)!=null
    }
    private fun whatsapp()=runCatching {
        val certs=listOf("3987D043D10AEFAF5A8710B3671418FE57E0E19B653C9DF82558FEB5FFCE5D44",
            "FB920D381BEE1B2093F27DC8F13D994DA629DC91887D0529B35C9A2DC4F4A6C2")
        "com.whatsapp".takeIf { pkg -> certs.any { hex ->
            pm.hasSigningCertificate(pkg,hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray(),
                android.content.pm.PackageManager.CERT_INPUT_SHA256)
        } }
    }.getOrNull()
    val apps=linkedMapOf(
        "Llamadas" to dialer,
        "SMS" to sms,
        "WhatsApp" to whatsapp(),
        "Cámara" to installed("com.google.android.GoogleCamera","com.sec.android.app.camera","com.android.camera","com.android.camera2","com.android.cameraextensions"),
        "Galería" to installed("com.sec.android.gallery3d","com.miui.gallery","com.google.android.apps.photos","com.android.gallery3d"),
        "Calculadora" to installed("com.google.android.calculator","com.sec.android.app.popupcalculator","com.miui.calculator","com.android.calculator2")
    )
    val free=apps.values.filterNotNull().toSet()+listOfNotNull(c.packageName,phone?.systemDialerPackage,
        Intent(Settings.ACTION_SETTINGS).resolveActivity(pm)?.packageName,
        "android","com.android.systemui","com.android.settings","com.android.phone","com.android.server.telecom",
        "com.android.emergency","com.google.android.apps.safetyhub","com.samsung.android.incallui",
        "com.android.incallui","com.android.permissioncontroller","com.google.android.permissioncontroller")
    fun visible()=pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)
        .map { it.activityInfo.packageName }.toSet()
    fun emergency()=Intent(Intent.ACTION_DIAL,Uri.parse("tel:112"))
}

class Guard:AccessibilityService() {
    companion object {
        val connected=mutableStateOf(false)
        private var instance:Guard?=null
        fun stop() { instance?.disableSelf() }
        fun refresh() { instance?.reload() }
    }
    private val access by lazy { Access(this) }
    private var visible=emptySet<String>()
    private var free=emptySet<String>()
    private var last=0L
    private var loaded=0L
    private fun reload() {
        val apps=Catalog(this)
        visible=apps.visible()
        free=apps.free
        loaded=SystemClock.elapsedRealtime()
    }
    override fun onServiceConnected() {
        reload()
        instance=this
        connected.value=true
    }
    override fun onAccessibilityEvent(event:AccessibilityEvent?) {
        if(event?.eventType!=AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || !access.enabled) return
        val pkg=event.packageName?.toString() ?: return
        val now=SystemClock.elapsedRealtime()
        if(now-loaded>15000 || (pkg !in free && pkg !in visible)) reload()
        if(pkg in free || pkg !in visible || now-last<300) return
        if(Rules.redirect(pkg,true,ownsHome(),visible,free)) {
            last=now
            performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }
    override fun onInterrupt() {}
    override fun onDestroy() {
        if(instance===this) {
            connected.value=false
            instance=null
        }
        super.onDestroy()
    }
}
