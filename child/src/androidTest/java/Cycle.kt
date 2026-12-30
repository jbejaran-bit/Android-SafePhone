package es.safephone.child

import android.app.ActivityManager
import android.content.Intent
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import java.util.concurrent.FutureTask

class Cycle {
    private val test=InstrumentationRegistry.getInstrumentation()
    private val ctx=test.targetContext
    private val args=InstrumentationRegistry.getArguments()
    private val p=Policy(ctx)
    private val am=ctx.getSystemService(ActivityManager::class.java)!!
    private val dir=ctx.filesDir
    private lateinit var home:Home
    private fun main(block:()->Unit) {
        val task=FutureTask<Unit> { block() }
        test.runOnMainSync(task)
        task.get()
    }
    private fun until(label:String,seconds:Int=45,ok:()->Boolean) {
        repeat(seconds*5) {
            if(ok()) return
            SystemClock.sleep(200)
        }
        error("Timeout $label, mode="+am.lockTaskModeState+", locked="+p.locked)
    }
    private fun mode(active:Boolean) {
        until("lock=$active") {
            p.locked==active && am.lockTaskModeState==(if(active) ActivityManager.LOCK_TASK_MODE_LOCKED else ActivityManager.LOCK_TASK_MODE_NONE)
        }
    }
    private fun order(step:String,lock:Boolean) {
        val reply=dir.resolve("$step.reply")
        reply.delete()
        main {
            home.begin()
            check(home.qr.split('.')[2]==if(lock) "LOCK" else "OPEN")
            dir.resolve("$step.tmp").apply { writeText(home.qr); check(renameTo(dir.resolve(step))) }
        }
        until(step,95) { reply.exists() }
        main { home.receive(reply.readText().trim()) }
        mode(lock)
    }
    @Test fun cycle() {
        check(virtualLab && p.owner && ctx.packageName=="es.safephone.child.lab")
        val initial=args.getString("phase")=="before"
        if(initial) {
            val first=args.getString("primary")!!
            val second=args.getString("backup")!!
            CableEnrollment.enroll(p,first,second)
            check(runCatching { CableEnrollment.enroll(p,second,first) }.isFailure)
            check(p.issues().isEmpty()) { p.issues().joinToString() }
        } else check(p.locked)
        home=test.startActivitySync(Intent(ctx,Home::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)) as Home
        until("foreground") { home.hasWindowFocus() }
        if(initial) {
            order("activate",true)
            val candidates=p.emergencyPackages()
            check(candidates.isNotEmpty())
            val d=ctx.getSystemService(android.app.admin.DevicePolicyManager::class.java)!!
            val admin=android.content.ComponentName(ctx,Admin::class.java)
            check(d.getLockTaskPackages(admin).toSet().containsAll(candidates)) {
                "Lock Task must allowlist every emergency fallback: $candidates"
            }
            val applied=d.getUserRestrictions(admin)
            for(flag in listOf(android.os.UserManager.DISALLOW_CONFIG_WIFI,
                android.os.UserManager.DISALLOW_CONFIG_TETHERING,
                android.os.UserManager.DISALLOW_CONFIG_VPN,
                android.os.UserManager.DISALLOW_CONFIG_DATE_TIME,
                android.os.UserManager.DISALLOW_CONFIG_CELL_BROADCASTS,
                android.os.UserManager.DISALLOW_NETWORK_RESET))
                check(applied.getBoolean(flag)) { "restriction not applied: $flag" }
            check(d.getKeyguardDisabledFeatures(admin) and
                android.app.admin.DevicePolicyManager.KEYGUARD_DISABLE_SECURE_CAMERA != 0)
            lateinit var dialer:String
            main {
                val intent=p.emergency()
                dialer=checkNotNull(intent.`package`)
                check(intent.action==Intent.ACTION_DIAL && dialer in candidates)
                home.startActivity(intent)
            }
            until("dialer $dialer") { test.uiAutomation.rootInActiveWindow?.packageName?.toString()==dialer }
            mode(true)
            // HOME can create a new Home instance. Check the visible package, not the old window.
            val ui=test.uiAutomation
            fun returned()=ui.rootInActiveWindow?.packageName?.toString()==ctx.packageName
            repeat(3) {
                if(!returned()) {
                    ui.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
                    SystemClock.sleep(900)
                }
            }
            if(!returned()) ui.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME)
            until("back home") { returned() }
            mode(true)
            dir.resolve("readyToReboot").writeText("LOCKED")
            // Reboot with a live locked task. The host checks Android state before restarting instrumentation.
            SystemClock.sleep(90000)
            error("Host did not reboot")
        } else {
            mode(true)
            order("open",false)
            order("again",true)
            order("recover",false)
            val d=ctx.getSystemService(android.app.admin.DevicePolicyManager::class.java)!!
            val admin=android.content.ComponentName(ctx,Admin::class.java)
            check(d.getLockTaskPackages(admin).isEmpty())
            check(!d.isUninstallBlocked(admin,ctx.packageName))
            check(!d.getUserRestrictions(admin).getBoolean(android.os.UserManager.DISALLOW_FACTORY_RESET))
            // Hardening must fully reverse on authorized unlock: connectivity
            // restrictions cleared, lockscreen surfaces restored.
            val restrictions=d.getUserRestrictions(admin)
            for(flag in listOf(android.os.UserManager.DISALLOW_CONFIG_WIFI,
                android.os.UserManager.DISALLOW_CONFIG_TETHERING,
                android.os.UserManager.DISALLOW_CONFIG_VPN,
                android.os.UserManager.DISALLOW_CONFIG_DATE_TIME,
                android.os.UserManager.DISALLOW_CONFIG_CELL_BROADCASTS,
                android.os.UserManager.DISALLOW_NETWORK_RESET))
                check(!restrictions.getBoolean(flag)) { "restriction not cleared: $flag" }
            check(d.getKeyguardDisabledFeatures(admin)==
                android.app.admin.DevicePolicyManager.KEYGUARD_DISABLE_FEATURES_NONE)
        }
    }
}
