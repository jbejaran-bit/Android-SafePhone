package es.safephone

import org.junit.*
import org.junit.Assert.*
import java.security.*

class RelayTest {
    private fun relayUrl(): String {
        val url=System.getenv("SAFE_TEST_RELAY").orEmpty()
        Assume.assumeTrue(url.isNotEmpty())
        return url
    }
    private fun keyPair()=KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()
    private fun sign(request:String,key:KeyPair)=signedResponse(request,Signature.getInstance("SHA256withECDSA").apply {
        initSign(key.private)
    })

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

    @Test fun forgedRelayAnswerCannotConsumeChallengeAndBackupAdultCanRecover() {
        val url=relayUrl()
        val primary=keyPair()
        val backup=keyPair()
        val outsider=keyPair()
        val id=Wire.nonce()
        val request=Wire.challenge(id,"OPEN")
        val pending=Pending(request,listOf(primary.public,backup.public),100)
        assertEquals("OK",Relay.exchange(url,id,"request",request))

        // The relay is deliberately an untrusted mailbox. A syntactically
        // valid answer can be posted by a channel holder, but the child must
        // reject the wrong signing key without consuming the request.
        val forged=sign(request,outsider)
        assertEquals("OK",Relay.exchange(url,id,"answer",forged))
        assertFalse(pending.accept(Relay.exchange(url,id,"answer",null),101))

        val recovery=sign(request,backup)
        assertEquals("OK",Relay.exchange(url,id,"answer",recovery))
        assertTrue(pending.accept(Relay.exchange(url,id,"answer",null),102))
        assertFalse(pending.accept(recovery,103))
    }

    @Test fun replacedChallengeRejectsOldSignatureAcrossHttps() {
        val url=relayUrl()
        val primary=keyPair()
        val id=Wire.nonce()
        val other=Wire.nonce()
        val old=Wire.challenge(id,"OPEN")
        val replacement=Wire.challenge(id,"LOCK")
        val oldAnswer=sign(old,primary)
        assertEquals("OK",Relay.exchange(url,id,"request",old))
        assertEquals("OK",Relay.exchange(url,id,"answer",oldAnswer))

        assertThrows(IllegalStateException::class.java) { Relay.exchange(url,other,"request",null) }
        assertThrows(IllegalStateException::class.java) { Relay.exchange(url,other,"request",old) }
        assertEquals("OK",Relay.exchange(url,id,"request",replacement))
        assertThrows(IllegalStateException::class.java) { Relay.exchange(url,id,"answer",null) }
        assertThrows(IllegalStateException::class.java) { Relay.exchange(url,id,"answer",oldAnswer) }

        val pending=Pending(replacement,listOf(primary.public),100)
        assertFalse(pending.accept(oldAnswer,101))
        val valid=sign(replacement,primary)
        assertEquals("OK",Relay.exchange(url,id,"answer",valid))
        val received=Relay.exchange(url,id,"answer",null)
        assertFalse(Pending(replacement,listOf(primary.public),100).accept(received,120100))
        assertTrue(pending.accept(received,102))
    }
}
