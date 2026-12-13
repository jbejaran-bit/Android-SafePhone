package es.safephone.easy

import android.app.UiAutomation
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test

class Flow {
    private val inst=InstrumentationRegistry.getInstrumentation()
    private val ctx=inst.targetContext
    private val ui by lazy { inst.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES) }
    private fun waitFor(label:String,ok:()->Boolean) {
        repeat(75) {
            if(ok()) return
            SystemClock.sleep(200)
        }
        error("Timeout $label, foreground="+ui.rootInActiveWindow?.packageName+" nodes="+nodes().mapNotNull{it.text}.take(15))
    }
    private fun nodes():List<AccessibilityNodeInfo> {
        val results=mutableListOf<AccessibilityNodeInfo>()
        fun walk(n:AccessibilityNodeInfo?) {
            if(n==null) return
            results.add(n)
            repeat(n.childCount) { walk(n.getChild(it)) }
        }
        walk(ui.rootInActiveWindow)
        return results
    }
    private fun click(label:String) {
        waitFor(label) {
            var n=nodes().firstOrNull { it.text?.toString()==label }
            while(n!=null && !n.isClickable) n=n.parent
            n?.performAction(AccessibilityNodeInfo.ACTION_CLICK)==true
        }
    }
    private fun input(index:Int,value:String) {
        waitFor("field $index") {
            nodes().filter { it.isEditable }.getOrNull(index)?.performAction(
                AccessibilityNodeInfo.ACTION_SET_TEXT,Bundle().apply {
                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value)
                })==true
        }
        SystemClock.sleep(400)
    }
    @Test fun filterAndExit() {
        check(ctx.ownsHome())
        check(android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
        val access=Access(ctx)
        inst.startActivitySync(Intent(ctx,Home::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        input(0,"450316")
        input(1,"450316")
        click("Guardar PIN")
        waitFor("PIN saved") { access.configured }
        check(!access.verify("000000"))
        ui.executeShellCommand("settings put secure enabled_accessibility_services es.safephone.easy/es.safephone.easy.Guard").close()
        waitFor("service connected") { Guard.connected.value }
        click("Activar modo infantil")
        waitFor("active") { access.enabled }
        val catalog=Catalog(ctx)
        val pkg=listOf("com.android.deskclock","com.google.android.deskclock","com.android.calendar","com.google.android.calendar","com.android.contacts","com.android.quicksearchbox")
            .first { it in catalog.visible() && it !in catalog.free }
        fun launch() {
            ctx.startActivity(ctx.packageManager.getLaunchIntentForPackage(pkg)!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        launch()
        SystemClock.sleep(3000)
        waitFor("returned from $pkg") { ui.rootInActiveWindow?.packageName==ctx.packageName }
        click("Emergencias")
        waitFor("dialer") { ui.rootInActiveWindow?.packageName==catalog.dialer }
        ui.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME)
        click("Acceso familiar")
        input(0,"450316")
        click("Desactivar")
        waitFor("filter disabled") { !access.enabled }
        waitFor("service disconnected") { !Guard.connected.value }
        ui.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME)
        SystemClock.sleep(1000)
        launch()
        waitFor("allowed after exit") { ui.rootInActiveWindow?.packageName==pkg }
        android.util.Log.i("SafePhoneTest","Filter checked before and after exit for $pkg")
    }
}
