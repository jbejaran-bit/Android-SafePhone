package es.safephone.child

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test

class EmergencyTest {
    // Resolution only: never starts the dialer, never places a call.
    @Test fun emergencyResolvesToSystemPackage() {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val p=Policy(ctx)
        val candidates=p.emergencyPackages()
        assertTrue("no system emergency dialer candidate",candidates.isNotEmpty())
        for(pkg in candidates) {
            val flags=ctx.packageManager.getApplicationInfo(pkg,0).flags
            assertTrue(pkg,flags and ApplicationInfo.FLAG_SYSTEM!=0)
        }
        val intent=p.emergency()
        assertEquals(Intent.ACTION_DIAL,intent.action)
        assertEquals(candidates.first(),intent.`package`)
        val resolved=intent.resolveActivity(ctx.packageManager)
        assertNotNull(resolved)
        assertTrue(resolved!!.packageName in candidates)
        assertFalse(p.issues().contains("Sin marcador de emergencia confirmado"))
        if(p.locked) {
            val d=ctx.getSystemService(DevicePolicyManager::class.java)!!
            val allowed=d.getLockTaskPackages(ComponentName(ctx,Admin::class.java)).toSet()
            assertTrue("fallback dialer blocked by Lock Task: $candidates vs $allowed",
                allowed.containsAll(candidates))
        }
    }
}
