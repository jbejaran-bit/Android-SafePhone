package es.safephone.parent

import android.security.keystore.*
import androidx.test.platform.app.InstrumentationRegistry
import es.safephone.*
import java.security.*
import java.security.spec.ECGenParameterSpec
import org.junit.Test

class Adult {
    @Test fun respond() {
        val args=InstrumentationRegistry.getArguments()
        val role=checkNotNull(args.getString("role"))
        require(role in listOf("primary","backup"))
        val alias="test-only-$role"
        val store=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val q=args.getString("request")
        val response=if(q==null) {
            KeyPairGenerator.getInstance("EC","AndroidKeyStore").apply {
                initialize(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_SIGN)
                    .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                    .setDigests(KeyProperties.DIGEST_SHA256).build())
            }.generateKeyPair().let { "KEY."+Wire.encode(it.public.encoded) }
        } else {
            check(Wire.checkRequest(q)==args.getString("expected"))
            signedResponse(q,Signature.getInstance("SHA256withECDSA").apply {
                initSign(store.getKey(alias,null) as PrivateKey)
            })
        }
        InstrumentationRegistry.getInstrumentation().targetContext.filesDir.resolve("reply").writeText(response)
    }
}
