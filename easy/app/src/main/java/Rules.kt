package es.safephone.easy

import java.security.MessageDigest
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object Rules {
    fun redirect(pkg:String?,enabled:Boolean,isHome:Boolean,visible:Set<String>,free:Set<String>) =
        enabled && isHome && pkg!=null && pkg in visible && pkg !in free

    fun pinOk(value:String) = value.matches(Regex("[0-9]{6}"))
    fun recoveryOk(value:String) = value.matches(Regex("[0-9]{12}"))
    fun newCode():String {
        val rng=java.security.SecureRandom()
        return (1..12).joinToString("") { rng.nextInt(10).toString() }
    }
    fun derive(pin:String,salt:ByteArray,recovery:Boolean=false):ByteArray {
        require(if(recovery) recoveryOk(pin) else pinOk(pin))
        val spec=PBEKeySpec(pin.toCharArray(),salt,210000,256)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
        finally { spec.clearPassword() }
    }
    fun matches(pin:String,salt:ByteArray,expected:ByteArray,recovery:Boolean=false) =
        (if(recovery) recoveryOk(pin) else pinOk(pin)) &&
            MessageDigest.isEqual(derive(pin,salt,recovery),expected)
}
