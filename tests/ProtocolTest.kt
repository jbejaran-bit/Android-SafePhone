package es.safephone

import org.junit.Test
import org.junit.Assert.*
import java.security.*
import java.util.concurrent.*

class ProtocolTest {
    private fun pair() = KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()
    private val parent = pair()
    private val backup = pair()
    private val id = Wire.nonce()
    private val q = Wire.challenge(id,"OPEN")
    private val pending = Pending(q, listOf(parent,backup).map { Wire.key(Wire.encode(it.public.encoded)) },100)
    private fun sign(key: KeyPair = parent, value: String = q) = value + "." +
        Wire.encode(Signature.getInstance("SHA256withECDSA").run {
            initSign(key.private)
            update(value.toByteArray())
            sign()
        })
    @Test fun primary() = assertTrue(pending.accept(sign(),101))
    @Test fun recovery() = assertTrue(pending.accept(sign(backup),101))
    @Test fun outsider() = assertFalse(pending.accept(sign(pair()),101))
    @Test fun expired() = assertFalse(pending.accept(sign(),120100))
    @Test fun backwards() = assertFalse(pending.accept(sign(),99))
    @Test fun changedAction() = assertFalse(pending.accept(sign().replace("OPEN","LOCK"),101))
    @Test fun differentDevice() = assertFalse(pending.accept(sign(parent,Wire.challenge(Wire.nonce(),"OPEN")),101))
    @Test fun oldNonce() = assertFalse(pending.accept(sign(parent,Wire.challenge(id,"OPEN")),101))
    @Test fun malformed() {
        for (s in listOf("",q,"$q.!","$q.AA", "A".repeat(9000))) assertFalse(pending.accept(s,101))
    }
    @Test fun replay() {
        val s = sign()
        assertTrue(pending.accept(s,101))
        assertFalse(pending.accept(s,102))
    }
    @Test fun race() {
        val s = sign()
        val pool = Executors.newFixedThreadPool(4)
        try { assertEquals(1, pool.invokeAll(List(20) { Callable { pending.accept(s,101) } }).count { it.get() }) }
        finally { pool.shutdown() }
    }
    @Test(expected=IllegalArgumentException::class) fun unknown() { Wire.challenge(id,"RESET") }
}
