package es.safephone

import org.junit.*
import org.junit.Assert.*
import java.security.*

class RelayTest {
    @Test fun serverOrigin() {
        for (u in listOf("http://server","https://user@server","https://server/x","https://server?token"))
            assertFalse(Relay.valid(u))
        assertTrue(Relay.valid("https://safephone.example:8080"))
    }

    @Test fun signedRoundTrip() {
        val url=System.getenv("SAFE_TEST_RELAY").orEmpty()
        Assume.assumeTrue(url.isNotEmpty())
        val pair=KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()
        val id=Wire.nonce()
        val q=Wire.challenge(id,"LOCK")
        val pending=Pending(q,listOf(pair.public),0)
        assertEquals("OK",Relay.exchange(url,id,"request",q))
        val received=Relay.exchange(url,id,"request",null)
        assertEquals(q,received)
        val sig=Signature.getInstance("SHA256withECDSA").run {
            initSign(pair.private)
            update(received.toByteArray())
            sign()
        }
        assertEquals("OK",Relay.exchange(url,id,"answer",received+"."+Wire.encode(sig)))
        val answer=Relay.exchange(url,id,"answer",null)
        assertTrue(pending.accept(answer,100))
        assertFalse(pending.accept(answer,101))
    }
}
