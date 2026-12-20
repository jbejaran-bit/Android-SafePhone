package es.safephone.child

import java.security.Signature
import es.safephone.Wire

// Only public keys are retained. The proof uses a disposable ID, unrelated
// to the actual family ID. It is never passed to Home.receive or Policy.change.
internal class Pairing {
    private val verified = mutableListOf<String>()
    private var candidate: String? = null
    private var issued = 0L
    private var proof = ""
    val count get() = verified.size
    fun challenge(code: String, now: Long): String {
        check(count < 2)
        require(code.startsWith("KEY."))
        val encoded = code.removePrefix("KEY.")
        val key = Wire.key(encoded)
        require(Wire.encode(key.encoded) == encoded && verified.none { Wire.key(it) == key })
        proof = "PAIR."+Wire.nonce()
        issued = now
        candidate = encoded
        return proof
    }
    fun confirm(code: String, now: Long): Boolean {
        val encoded = candidate ?: return false
        if (now-issued !in 0L..119999L || code.length > 180 || !code.startsWith(proof+".")) return false
        val valid=runCatching {
            Signature.getInstance("SHA256withECDSA").run {
                initVerify(Wire.key(encoded))
                update(proof.toByteArray())
                verify(Wire.decode(code.removePrefix(proof+".")))
            }
        }.getOrDefault(false)
        if (!valid) return false
        verified.add(encoded)
        proof = ""
        candidate = null
        return true
    }
    fun keys(): List<String> {
        check(count == 2)
        return verified.toList()
    }
}
