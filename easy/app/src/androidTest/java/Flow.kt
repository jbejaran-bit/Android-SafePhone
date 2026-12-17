package es.safephone.easy

import android.app.UiAutomation
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import java.util.concurrent.atomic.AtomicBoolean

class Flow {
    private val inst=InstrumentationRegistry.getInstrumentation()
    private val ctx=inst.targetContext
    private val ui by lazy { inst.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES) }
    private fun waitFor(label:String,ok:()->Boolean) {
        repeat(300) {
            if(ok()) return
            SystemClock.sleep(200)
        }
        error("Timeout $label, foreground="+ui.rootInActiveWindow?.packageName+" visibleNodes="+nodes().size)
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
            n?.isEnabled==true && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)==true
        }
    }
    private fun input(index:Int,value:String) {
        waitFor("field $index") {
            nodes().filter { it.isEditable }.getOrNull(index)?.performAction(
                AccessibilityNodeInfo.ACTION_SET_TEXT,Bundle().apply {
                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value)
                })==true
        }
        SystemClock.sleep(600)
        waitFor("filled field $index") {
            nodes().filter { it.isEditable }.getOrNull(index)?.text?.length==value.length
        }
    }
    @Test fun exitAfterBoot() {
        check(android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
        val access=Access(ctx)
        check(access.enabled && ctx.ownsHome())
        inst.startActivitySync(Intent(ctx,Home::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        click("Acceso familiar")
        click("He olvidado el PIN")
        waitFor("cold recovery") { nodes().any { it.text?.toString()=="Recuperar" } }
        SystemClock.sleep(600)
        input(0,"398411872126")
        click("Recuperar")
        waitFor("cleared after boot") { !access.enabled && !access.configured && !access.recoverable }
        waitFor("service released") { !Guard.connected.value }
    }
    @Test fun reconnectAfterBoot() {
        check(android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
        val access=Access(ctx)
        check(access.enabled && ctx.ownsHome())
        inst.startActivitySync(Intent(ctx,Home::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        waitFor("active filter after boot") { nodes().any { it.text?.toString()=="Filtro activo" } }
        val pkg=ctx.filesDir.resolve("fixture").readText()
        val catalog=Catalog(ctx)
        check(pkg in catalog.visible() && pkg !in catalog.free)
        val launch=checkNotNull(ctx.packageManager.getLaunchIntentForPackage(pkg))
        val opened=AtomicBoolean(false)
        ui.setOnAccessibilityEventListener { event ->
            if(event.eventType==android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
                event.packageName?.toString()==pkg) opened.set(true)
        }
        try {
            ctx.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            waitFor("restricted app opened after boot") { opened.get() }
            waitFor("restricted app returned home after boot") {
                opened.get() && ui.rootInActiveWindow?.packageName==ctx.packageName
            }
        } finally {
            ui.setOnAccessibilityEventListener(null)
        }
    }
    @Test fun notificationOpensProbe() {
        ui.executeShellCommand(
            "am start -n es.safephone.easy.test/.Probe -a qa.NOTIFY"
        ).close()
        ui.executeShellCommand("cmd statusbar expand-notifications").close()
        click("OpenSafePhoneProbe")
        waitFor("notification action") { nodes().any { it.text?.toString()=="qa.CLICK" } }
    }
    @Test fun filterAndExit() {
        check(ctx.ownsHome())
        check(android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
        val access=Access(ctx)
        inst.startActivitySync(Intent(ctx,Home::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        var recovery=""
        waitFor("recovery key") {
            recovery=nodes().mapNotNull { it.text?.toString()?.replace(" ","") }.firstOrNull { Rules.recoveryOk(it) }.orEmpty()
            recovery.isNotEmpty()
        }
        click("Ya la he guardado")
        SystemClock.sleep(1200)
        input(0,recovery)
        click("Confirmar clave")
        waitFor("PIN form") { nodes().count { it.isEditable }==2 }
        SystemClock.sleep(500)
        input(0,"450316")
        input(1,"450316")
        click("Guardar PIN")
        waitFor("PIN saved") { access.configured }
        check(!access.verify("000000"))
        check(!access.verify("450316",true))
        val admin=Administration(ctx)
        check(admin.active)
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
        check(catalog.emergency().action==Intent.ACTION_DIAL && catalog.emergency().dataString=="tel:112")
        val dialer=checkNotNull(catalog.dialer)
        val dialerLaunch=checkNotNull(ctx.packageManager.getLaunchIntentForPackage(dialer))
        ctx.startActivity(dialerLaunch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        waitFor("phone app") { ui.rootInActiveWindow?.packageName==dialer }
        ui.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME)
        waitFor("SafePhone after phone app") { ui.rootInActiveWindow?.packageName==ctx.packageName }
        click("Emergencias")
        waitFor("emergency dialer") { ui.rootInActiveWindow?.packageName==dialer }
        ui.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME)
        click("Acceso familiar")
        click("Accesibilidad")
        waitFor("PIN gate") { nodes().any { it.text?.toString()=="Autorizar ajustes" } }
        input(0,"000000")
        click("Continuar")
        waitFor("incorrect PIN denied") { nodes().any { it.text?.toString()?.startsWith("PIN incorrecto")==true } }
        check(access.enabled && admin.active)
        click("He olvidado el PIN")
        waitFor("recovery form") { nodes().any { it.text?.toString()=="Recuperar" } }
        SystemClock.sleep(600)
        input(0,recovery)

        click("Recuperar")
        waitFor("filter disabled") { !access.enabled }
        waitFor("admin removed") { !admin.active }
        check(!access.configured && !access.recoverable && !access.verify(recovery,true))
        waitFor("service disconnected") { !Guard.connected.value }
        ui.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME)
        SystemClock.sleep(1000)
        launch()
        waitFor("allowed after exit") { ui.rootInActiveWindow?.packageName==pkg }
        android.util.Log.i("SafePhoneTest","Recovery, phone app, emergency dialer, admin release and deactivation confirmed")
        // Test-only fixture for host reboot checks after the UI recovery test.
        access.create("450316","398411872126")
        check(access.verify("450316"))
        check(access.enable(true))
        ctx.filesDir.resolve("fixture").writeText(pkg)
    }
}
