package es.safephone.child

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.os.Build
import android.os.UserManager
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test

class OwnerTest {
    @Test fun isolatedOwnerPolicies() {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        check(Build.HARDWARE in setOf("ranchu","goldfish") && Build.MODEL.contains("sdk",true))
        val d=ctx.getSystemService(DevicePolicyManager::class.java)!!
        val a=ComponentName(ctx,Admin::class.java)
        assertTrue(d.isDeviceOwnerApp(ctx.packageName))
        val p=Policy(ctx)
        assertFalse(p.ready)
        assertFalse(p.locked)
        assertTrue(runCatching { p.enforce() }.isFailure)
        val before=d.getLockTaskPackages(a)
        val features=d.getLockTaskFeatures(a)
        val restrictions=d.getUserRestrictions(a)
        val blocked=d.isUninstallBlocked(a,ctx.packageName)
        val flags=listOf(UserManager.DISALLOW_FACTORY_RESET,UserManager.DISALLOW_SAFE_BOOT,
            UserManager.DISALLOW_INSTALL_APPS,UserManager.DISALLOW_UNINSTALL_APPS,
            UserManager.DISALLOW_APPS_CONTROL)
        try {
            d.setLockTaskPackages(a,arrayOf(ctx.packageName))
            d.setLockTaskFeatures(a,DevicePolicyManager.LOCK_TASK_FEATURE_HOME or
                DevicePolicyManager.LOCK_TASK_FEATURE_BLOCK_ACTIVITY_START_IN_TASK)
            assertTrue(d.isLockTaskPermitted(ctx.packageName))
            assertFalse(d.isLockTaskPermitted("com.android.settings"))
            d.setUninstallBlocked(a,ctx.packageName,true)
            assertTrue(d.isUninstallBlocked(a,ctx.packageName))
            for(flag in flags) {
                d.addUserRestriction(a,flag)
                assertTrue(flag,d.getUserRestrictions(a).getBoolean(flag))
            }
        } finally {
            flags.filterNot { restrictions.getBoolean(it) }.forEach { d.clearUserRestriction(a,it) }
            d.setUninstallBlocked(a,ctx.packageName,blocked)
            d.setLockTaskPackages(a,before)
            d.setLockTaskFeatures(a,features)
        }
    }
}
