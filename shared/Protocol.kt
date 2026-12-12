package es.safephone

import java.security.*
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

object Wire {
    fun encode(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    fun decode(value: String): ByteArray = Base64.getUrlDecoder().decode(value)
    fun nonce() = encode(ByteArray(32).also { SecureRandom().nextBytes(it) })
    fun key(value: String): PublicKey {
        require(value.length == 122)
        return KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(decode(value)))
    }
    fun validId(value: String) = value.matches(Regex("[A-Za-z0-9_-]{43}")) &&
        encode(decode(value)) == value
    fun challenge(id: String, action: String): String {
        require(validId(id) && action in listOf("OPEN","LOCK"))
        return "SP1.$id.$action.${nonce()}"
    }
    fun checkRequest(value: String): String {
        val fields = value.split('.')
        require(fields.size == 4 && fields[0] == "SP1" && validId(fields[1]) &&
            fields[2] in listOf("OPEN","LOCK") && validId(fields[3]))
        return fields[2]
    }
}

// One outstanding request. Discarding the process also invalidates it.
class Pending(val request: String, private val keys: List<PublicKey>, private val start: Long) {
    private var used = false
    init { Wire.checkRequest(request) }
    @Synchronized fun accept(response: String, now: Long): Boolean {
        if (used || now - start !in 0L..119999L || response.length > 240 ||
            !response.startsWith("$request.")) return false
        val valid = runCatching {
            val sig = Wire.decode(response.substring(request.length + 1))
            keys.any { key ->
                Signature.getInstance("SHA256withECDSA").run {
                    initVerify(key)
                    update(request.toByteArray())
                    verify(sig)
                }
            }
        }.getOrDefault(false)
        if (valid) used = true
        return valid
    }
}
