package es.safephone.easy

import java.security.MessageDigest
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object Rules {
    fun redirect(pkg:String?,enabled:Boolean,isHome:Boolean,visible:Set<String>,free:Set<String>) =
        enabled && isHome && pkg!=null && pkg in visible && pkg !in free

    fun pinOk(value:String) = value.matches(Regex("[0-9]{6}"))
    fun derive(pin:String,salt:ByteArray):ByteArray {
        require(pinOk(pin))
        val spec=PBEKeySpec(pin.toCharArray(),salt,210000,256)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
        finally { spec.clearPassword() }
    }
    fun matches(pin:String,salt:ByteArray,expected:ByteArray) =
        pinOk(pin) && MessageDigest.isEqual(derive(pin,salt),expected)
}
