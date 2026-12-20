package es.safephone.child

import es.safephone.Wire
import java.security.*
import org.junit.Test
import org.junit.Assert.*

class PairingTest {
    private fun key()=KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()
    private fun code(key:KeyPair)="KEY."+Wire.encode(key.public.encoded)
    private fun answer(q:String,key:KeyPair)=Signature.getInstance("SHA256withECDSA").run {
        initSign(key.private)
        update(q.toByteArray())
        q+"."+Wire.encode(sign())
    }
    @Test fun bothAdultsMustProvePossession() {
        val p=Pairing()
        val a=key()
        val b=key()
        val q=p.challenge(code(a),10)
        assertTrue(runCatching { Wire.checkRequest(q) }.isFailure)
        assertFalse(p.confirm(answer(q,b),11))
        val signed=answer(q,a)
        assertTrue(p.confirm(signed,12))
        assertFalse(p.confirm(signed,13))
        assertTrue(runCatching { p.keys() }.isFailure)
        assertTrue(runCatching { p.challenge(code(a),14) }.isFailure)
        val q2=p.challenge(code(b),15)
        assertFalse(p.confirm(signed,16))
        assertTrue(p.confirm(answer(q2,b),17))
        assertEquals(listOf(a,b).map { Wire.encode(it.public.encoded) },p.keys())
        assertTrue(runCatching { p.challenge(code(key()),18) }.isFailure)
    }
    @Test fun replacementExpiryAndInvalidInput() {
        val p=Pairing()
        val a=key()
        assertTrue(runCatching { p.challenge("KEY.bad",0) }.isFailure)
        val old=p.challenge(code(a),0)
        val q=p.challenge(code(a),100)
        assertFalse(p.confirm(answer(old,a),101))
        assertFalse(p.confirm(q+".bad",101))
        assertFalse(p.confirm(answer(q,a),99))
        assertFalse(p.confirm(answer(q,a),120100))
        assertEquals(0,p.count)
    }
}
