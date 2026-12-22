package es.safephone.child

import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import android.telecom.TelecomManager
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
    private var expectedTask=args.getString("expectedTask")?.toIntOrNull()
    private fun main(block:()->Unit) {
        val task=FutureTask<Unit> { block() }
        test.runOnMainSync(task)
        task.get()
    }
    private fun launchHome():Home {
        val monitor=test.addMonitor(Home::class.java.name,null,false)
        try {
            val intent=Intent(ctx,Home::class.java).addFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            main {
                ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            return test.waitForMonitorWithTimeout(monitor,5000) as? Home
                ?: error("SafePhone Home did not launch")
        } finally {
            test.removeMonitor(monitor)
        }
    }
    private fun until(label:String,seconds:Int=12,ok:()->Boolean) {
        repeat(seconds*5) {
            if(ok()) return
            SystemClock.sleep(200)
        }
        val activeHome=if(::home.isInitialized) "${home.taskId}/${home.isTaskRoot}" else "not-in-test-process"
        error("Timeout $label, policyLock=${p.locked}, confirmed=${p.confirmed()}, mode=${am.lockTaskModeState}, home=$activeHome")
    }
    // The accessible window tree can be temporarily null or stale around system
    // blocked-app dialogs and after reboot. Query ActivityTaskManager directly
    // to assert the actual resumed activity instead of weakening the allowlist.
    private fun resumedComponent():String? {
        val fd=test.uiAutomation.executeShellCommand("dumpsys activity activities")
        val dump=android.os.ParcelFileDescriptor.AutoCloseInputStream(fd)
            .bufferedReader().use { it.readText() }
        val resumed=dump.lineSequence().firstOrNull {
            it.trimStart().startsWith("topResumedActivity=")
        } ?: return null
        return Regex("""\bu\d+\s+([^\s]+/[^\s]+)""").find(resumed)?.groupValues?.get(1)
    }
    private fun homeResumed()=resumedComponent()=="${ctx.packageName}/es.safephone.child.Home"
    private fun mode(active:Boolean) {
        until("lock=$active") {
            p.locked==active && am.lockTaskModeState==(if(active) ActivityManager.LOCK_TASK_MODE_LOCKED else ActivityManager.LOCK_TASK_MODE_NONE)
        }
    }
    private fun order(step:String,lock:Boolean) {
        val reply=dir.resolve("$step.reply")
        val request=dir.resolve(step)
        val task=dir.resolve("$step.task")
        val done=dir.resolve("$step.done")
        val failure=dir.resolve("$step.error")
        reply.delete()
        request.delete()
        task.delete()
        done.delete()
        failure.delete()
        ctx.sendBroadcast(Intent(ctx,LabControl::class.java).setAction(LabControl.ACTION_BEGIN)
            .putExtra("step",step))
        until(step) { request.exists() || failure.exists() }
        check(!failure.exists()) { failure.readText() }
        val qr=request.readText().trim()
        check(qr.split('.')[2]==if(lock) "LOCK" else "OPEN")
        if(expectedTask!=null) {
            check(task.readText().toInt()==expectedTask) {
                "Home action ran in task ${task.readText()}, expected $expectedTask"
            }
        }
        until(step,95) { reply.exists() }
        ctx.sendBroadcast(Intent(ctx,LabControl::class.java).setAction(LabControl.ACTION_RECEIVE)
            .putExtra("step",step))
        until("$step response") { done.exists() || failure.exists() }
        check(!failure.exists()) { failure.readText() }
        check(done.readText()=="received")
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
        if(initial) {
            home=launchHome()
            until("foreground") { home.hasWindowFocus() }
        } else {
            checkNotNull(expectedTask) { "Missing expected reboot task id" }
            mode(true)
            // UiAutomation may have no window snapshot immediately after attaching.
            // Require Home to become observable without starting or resetting its task.
            until("post-reboot Home foreground") {
                homeResumed()
            }
        }
        if(initial) {
            order("activate",true)
            val dpm=ctx.getSystemService(DevicePolicyManager::class.java)!!
            check(!dpm.isLockTaskPermitted("com.android.settings"))
            main {
                runCatching { home.startActivity(Intent(Settings.ACTION_SETTINGS)) }
            }
            SystemClock.sleep(1500)
            check(p.confirmed())
            val ui=test.uiAutomation
            var foreground:String?=null
            val safeHome="${ctx.packageName}/es.safephone.child.Home"
            val blocked="android/com.android.internal.app.BlockedAppActivity"
            until("blocked Settings resumed activity") {
                foreground=resumedComponent()
                foreground!=null
            }
            check(foreground?.substringBefore('/')!="com.android.settings") {
                "System Settings escaped the Lock Task allowlist"
            }
            check(foreground==safeHome || foreground==blocked) {
                "Unexpected foreground component after blocked Settings launch: $foreground"
            }
            if(foreground==blocked) {
                ui.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
                until("home after blocked Settings") { homeResumed() }
            }
            mode(true)
            val dialer=checkNotNull(ctx.getSystemService(TelecomManager::class.java)?.defaultDialerPackage)
            main {
                val intent=p.emergency()
                check(intent.action==Intent.ACTION_DIAL && intent.`package`==dialer)
                home.startActivity(intent)
            }
            until("dialer $dialer") { test.uiAutomation.rootInActiveWindow?.packageName?.toString()==dialer }
            mode(true)
            // HOME can create a new Home instance. Check the visible package, not the old window.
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
            // A valid unlock removes our HOME preference. Android can finish the
            // old task as the stock launcher returns. Never sign a new LOCK in
            // a disappearing activity. Only reopen after verifying full exit.
            check(p.ready && !p.locked && !p.confirmed())
            val manager=ctx.getSystemService(DevicePolicyManager::class.java)!!
            check(manager.getLockTaskPackages(android.content.ComponentName(ctx,Admin::class.java)).isEmpty())
            test.uiAutomation.waitForIdle(1000,15000)
            if(!homeResumed()) {
                val component="${ctx.packageName}/es.safephone.child.Home"
                val start=test.uiAutomation.executeShellCommand("am start -W -n $component")
                val result=android.os.ParcelFileDescriptor.AutoCloseInputStream(start)
                    .bufferedReader().use { it.readText() }
                check("Status: ok" in result) { result }
                until("reopened after signed exit") { homeResumed() }
                val fd=test.uiAutomation.executeShellCommand("dumpsys activity activities")
                val resumed=android.os.ParcelFileDescriptor.AutoCloseInputStream(fd)
                    .bufferedReader().use { it.readText() }.lineSequence()
                    .first { it.trimStart().startsWith("topResumedActivity=") }
                check(component in resumed)
                expectedTask=checkNotNull(Regex("""\bt(\d+)\b""").find(resumed)).groupValues[1].toInt()
            }
            mode(false)
            order("again",true)
            until("locked Home before backup recovery") { homeResumed() }
            order("recover",false)
            val d=ctx.getSystemService(android.app.admin.DevicePolicyManager::class.java)!!
            val admin=android.content.ComponentName(ctx,Admin::class.java)
            check(d.getLockTaskPackages(admin).isEmpty())
            check(!d.isUninstallBlocked(admin,ctx.packageName))
            check(!d.getUserRestrictions(admin).getBoolean(android.os.UserManager.DISALLOW_FACTORY_RESET))
        }
    }
}
