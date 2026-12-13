package es.safephone.easy

import org.junit.Assert.*
import org.junit.Test

class RulesTest {
    private val catalog=setOf("browser","phone","sms","camera","settings","clock","whatsapp")
    private val permitted=setOf("phone","sms","camera","settings","whatsapp")
    private fun block(pkg:String?,enabled:Boolean=true,home:Boolean=true)=
        Rules.redirect(pkg,enabled,home,catalog,permitted)
    @Test fun noRole() = assertFalse(block("clock",home=false))
    @Test fun off() = assertFalse(block("browser",enabled=false))
    @Test fun systemWindows() = assertFalse(block("system"))
    @Test fun noPackage() = assertFalse(block(null))
    @Test fun freeApps() { permitted.forEach { assertFalse(block(it)) } }
    @Test fun otherLaunchers() { assertTrue(block("clock")); assertTrue(block("browser")) }
    @Test fun digits() {
        assertTrue(Rules.pinOk("012345"))
        listOf("","12345","1234567","abcdef","12345 ").forEach { assertFalse(Rules.pinOk(it)) }
    }
    @Test fun pin() {
        val salt=ByteArray(16){it.toByte()}
        val digest=Rules.derive("124590",salt)
        assertTrue(Rules.matches("124590",salt,digest))
        assertFalse(Rules.matches("123456",salt,digest))
        assertFalse(Rules.matches("124590",ByteArray(16),digest))
    }

    @Test fun codeFormat() {
        val codes=List(16) { Rules.newCode() }
        assertTrue(codes.all { Rules.recoveryOk(it) })
        assertEquals(16,codes.distinct().size)
    }
    @Test fun codeNotPin() {
        val salt=ByteArray(16)
        val code=Rules.newCode()
        val hash=Rules.derive(code,salt,true)
        assertTrue(Rules.matches(code,salt,hash,true))
        assertFalse(Rules.matches(code,salt,hash))
        assertFalse(Rules.matches("000000",salt,hash,true))
        assertFalse(Rules.matches(code.drop(1),salt,hash,true))
    }
}
