package es.safephone.child

import android.app.*
import android.app.admin.*
import android.app.admin.DevicePolicyManager.*
import android.content.*
import android.content.pm.ApplicationInfo
import android.os.*
import android.os.UserManager.*
import android.provider.Telephony
import android.telecom.TelecomManager
import es.safephone.*

class Admin : DeviceAdminReceiver() {
    override fun onProfileProvisioningComplete(context:Context,intent:Intent) {
        runCatching { Policy(context).bind(intent) }
    }
}

class Setup : Activity() {
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        when(intent.action) {
            ACTION_GET_PROVISIONING_MODE -> {
                val modes=intent.getIntegerArrayListExtra(EXTRA_PROVISIONING_ALLOWED_PROVISIONING_MODES)
                if(modes?.contains(PROVISIONING_MODE_FULLY_MANAGED_DEVICE)==true)
                    setResult(RESULT_OK,Intent().putExtra(EXTRA_PROVISIONING_MODE,PROVISIONING_MODE_FULLY_MANAGED_DEVICE))
            }
            ACTION_ADMIN_POLICY_COMPLIANCE -> {
                val policy=Policy(this)
                if(runCatching { policy.bind(intent); policy.ready }.getOrDefault(false)) setResult(RESULT_OK)
            }
        }
        finish()
    }
}

class Boot : BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent) {
        val p=Policy(context)
        if(intent.action==Intent.ACTION_BOOT_COMPLETED && p.locked) runCatching { p.enforce() }
    }
}

class Policy(private val c:Context) {
    private val d=c.getSystemService(DevicePolicyManager::class.java)!!
    private val telecom=c.getSystemService(TelecomManager::class.java)!!
    private val pm=c.packageManager
    private val admin=ComponentName(c,Admin::class.java)
    private val prefs=c.getSharedPreferences("trust",Context.MODE_PRIVATE)
    val owner get()=d.isDeviceOwnerApp(c.packageName)
    val id get()=prefs.getString("id","").orEmpty()
    val server get()=prefs.getString("server","").orEmpty()
    val ready get()=owner && Wire.validId(id)
    val locked get()=ready && prefs.getBoolean("lock",false)
    val keys get()=listOf("primary","backup").map { Wire.key(prefs.getString(it,"").orEmpty()) }
    fun bind(intent:Intent) {
        check(owner)
        if(ready) return
        @Suppress("DEPRECATION")
        val b=(if(Build.VERSION.SDK_INT>=33)
            intent.getParcelableExtra(EXTRA_PROVISIONING_ADMIN_EXTRAS_BUNDLE,PersistableBundle::class.java)
        else intent.getParcelableExtra<PersistableBundle>(EXTRA_PROVISIONING_ADMIN_EXTRAS_BUNDLE)) ?: error("QR")
        val first=b.getString("primary")!!
        val second=b.getString("backup")!!
        val channel=b.getString("id")!!
        val host=b.getString("server").orEmpty()
        require(Wire.key(first)!=Wire.key(second) && Wire.validId(channel) && (host.isEmpty() || Relay.valid(host)))
        check(prefs.edit().putString("primary",first).putString("backup",second)
            .putString("id",channel).putString("server",host).commit())
    }
    private fun system(pkg:String):Boolean = runCatching {
        pm.getApplicationInfo(pkg,0).flags and ApplicationInfo.FLAG_SYSTEM != 0
    }.getOrDefault(false)
    private fun trusted(pkg:String) = if(pkg=="com.whatsapp")
        runCatching {
            // SHA-256 signing certificates from whatsapp.com/.well-known/assetlinks.json.
            listOf("3987D043D10AEFAF5A8710B3671418FE57E0E19B653C9DF82558FEB5FFCE5D44",
                "FB920D381BEE1B2093F27DC8F13D994DA629DC91887D0529B35C9A2DC4F4A6C2").any { hex ->
                pm.hasSigningCertificate(pkg,hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray(),
                    android.content.pm.PackageManager.CERT_INPUT_SHA256)
            }
        }.getOrDefault(false)
        else system(pkg)
    fun apps():Map<String,String?> {
        val dialer=telecom.defaultDialerPackage
        val sms=Telephony.Sms.getDefaultSmsPackage(c)
        return linkedMapOf(
            "Llamadas" to listOf("com.google.android.dialer","com.samsung.android.dialer","com.android.dialer","com.android.contacts").filter { it==dialer },
            "SMS" to listOf("com.google.android.apps.messaging","com.samsung.android.messaging","com.android.mms").filter { it==sms },
            "WhatsApp" to listOf("com.whatsapp"),
            "Cámara" to listOf("com.google.android.GoogleCamera","com.sec.android.app.camera","com.android.camera","com.android.camera2"),
            "Galería" to listOf("com.sec.android.gallery3d","com.miui.gallery","com.google.android.apps.photos","com.android.gallery3d"),
            "Calculadora" to listOf("com.google.android.calculator","com.sec.android.app.popupcalculator","com.miui.calculator","com.android.calculator2")
        ).mapValues { (_,choices)->choices.firstOrNull { trusted(it) && pm.getLaunchIntentForPackage(it)!=null } }
    }
    private fun emergencyIntent()=Intent(Intent.ACTION_DIAL,android.net.Uri.parse(
        if(c.getSystemService(android.telephony.TelephonyManager::class.java)?.isEmergencyNumber("112")==true)
            "tel:112" else "tel:"))
    // Every enabled system package that can open the emergency dialer, best first:
    // the default dialer, then known dialers, then any other system handler.
    // Emergency access must not depend on one package being present and healthy.
    fun emergencyPackages():List<String> = runCatching {
        val known=listOf("com.google.android.dialer","com.samsung.android.dialer","com.android.dialer",
            "com.android.contacts","com.android.emergency")
        val found=(if(Build.VERSION.SDK_INT>=33) pm.queryIntentActivities(emergencyIntent(),
                android.content.pm.PackageManager.ResolveInfoFlags.of(
                    android.content.pm.PackageManager.MATCH_ALL.toLong()))
            else @Suppress("DEPRECATION") pm.queryIntentActivities(emergencyIntent(),
                android.content.pm.PackageManager.MATCH_ALL))
            .map { it.activityInfo }
            .filter { it.exported && it.enabled && it.applicationInfo.enabled && system(it.packageName) }
            .map { it.packageName }.distinct()
        val rank={ pkg:String -> when {
            pkg==telecom.defaultDialerPackage -> 0
            pkg in known -> 1+known.indexOf(pkg)
            else -> 1+known.size
        } }
        found.sortedBy(rank)
    }.getOrDefault(emptyList())
    fun emergency(): Intent {
        // ACTION_DIAL only: the user always confirms the call. Pin to the best
        // system candidate; with none, leave unpinned so Android can still route
        // it instead of failing before the system gets a chance.
        val intent=emergencyIntent()
        emergencyPackages().firstOrNull()?.let { intent.setPackage(it) }
        return intent
    }
    fun issues():List<String> = buildList {
        if(!owner) add("Falta Device Owner")
        if(!ready) add("Falta vinculación por QR")
        if(c.checkSelfPermission(android.Manifest.permission.CAMERA)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
            add("Autoriza la cámara para poder leer firmas sin internet")
        if(emergencyPackages().isEmpty()) add("Sin marcador de emergencia confirmado")
        if(requireAllApps()) apps().filterValues { it==null }.keys.forEach { add("Revisar $it") }
    }
    private val restrictions=applicable(listOf(DISALLOW_SAFE_BOOT,DISALLOW_FACTORY_RESET,DISALLOW_INSTALL_APPS,
        DISALLOW_INSTALL_UNKNOWN_SOURCES_GLOBALLY,DISALLOW_UNINSTALL_APPS,DISALLOW_APPS_CONTROL,
        DISALLOW_DEBUGGING_FEATURES,DISALLOW_ADD_USER,DISALLOW_USER_SWITCH,DISALLOW_USB_FILE_TRANSFER))
    fun enforce() {
        check(locked)
        // Allowlist every emergency candidate, not just the current best, so
        // Lock Task can never block the fallback dialer.
        val emergency=emergencyPackages()
        check(emergency.isNotEmpty())
        val allowed=(apps().values.filterNotNull()+c.packageName+emergency).distinct().toTypedArray()
        d.setLockTaskPackages(admin,allowed)
        d.setLockTaskFeatures(admin,LOCK_TASK_FEATURE_HOME or LOCK_TASK_FEATURE_GLOBAL_ACTIONS or
            LOCK_TASK_FEATURE_KEYGUARD or LOCK_TASK_FEATURE_BLOCK_ACTIVITY_START_IN_TASK)
        d.addPersistentPreferredActivity(admin,IntentFilter(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addCategory(Intent.CATEGORY_DEFAULT)
        },ComponentName(c,Home::class.java))
        d.setUninstallBlocked(admin,c.packageName,true)
        restrictions.forEach { d.addUserRestriction(admin,it) }
        val applied=d.getUserRestrictions(admin)
        check(restrictions.all { applied.getBoolean(it) })
        check(d.getLockTaskPackages(admin).toSet()==allowed.toSet())
        check(d.isUninstallBlocked(admin,c.packageName))
    }
    fun enter(activity:Activity) {
        check(locked && d.isLockTaskPermitted(c.packageName))
        val am=c.getSystemService(ActivityManager::class.java)!!
        if(am.lockTaskModeState==ActivityManager.LOCK_TASK_MODE_NONE) activity.startLockTask()
        // The system posts the transition asynchronously. Home observes the result.
    }
    fun confirmed() = locked && c.getSystemService(ActivityManager::class.java)!!
        .lockTaskModeState==ActivityManager.LOCK_TASK_MODE_LOCKED

    fun rollbackUnconfirmed(activity:Activity) {
        if(locked && !confirmed()) restore(activity)
    }
    fun change(activity:Activity,lock:Boolean) {
        check(ready)
        if(lock) {
            require(issues().isEmpty())
            check(prefs.edit().putBoolean("lock",true).commit())
            try { enforce(); enter(activity) }
            catch(e:Exception) { restore(activity); throw e }
        } else restore(activity)
    }
    private fun restore(activity:Activity) {
        restrictions.reversed().forEach { d.clearUserRestriction(admin,it) }
        d.setUninstallBlocked(admin,c.packageName,false)
        d.clearPackagePersistentPreferredActivities(admin,c.packageName)
        runCatching { activity.stopLockTask() }
        d.setLockTaskPackages(admin,emptyArray())
        d.setLockTaskFeatures(admin,LOCK_TASK_FEATURE_GLOBAL_ACTIONS)
        check(prefs.edit().putBoolean("lock",false).commit())
    }
}
