package es.safephone.parent

import android.hardware.biometrics.BiometricManager.Authenticators.*
import android.hardware.biometrics.BiometricPrompt
import android.os.*
import android.security.keystore.*
import androidx.activity.compose.setContent
import androidx.compose.material3.*
import androidx.compose.runtime.*
import es.safephone.*
import java.security.*
import java.security.spec.ECGenParameterSpec
import org.json.JSONObject

class Family : Screen() {
    private val store by lazy { KeyStore.getInstance("AndroidKeyStore").apply { load(null) } }
    private val prefs by lazy { getSharedPreferences("family",MODE_PRIVATE) }
    private val pilot get()=packageName=="es.safephone.parent.pilot"
    private var proof by mutableStateOf(false)
    private val alias="safephone-v1"
    private var request by mutableStateOf("")
    private var backup by mutableStateOf("")
    private var confirmed by mutableStateOf(false)
    private var server by mutableStateOf("")
    private var url by mutableStateOf("")
    private var digest by mutableStateOf("")
    private var current by mutableStateOf("")
    private fun publicKey():String {
        if (!store.containsAlias(alias)) {
            KeyPairGenerator.getInstance("EC","AndroidKeyStore").apply {
                initialize(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_SIGN)
                    .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                    .setDigests(KeyProperties.DIGEST_SHA256)
                    .setUserAuthenticationRequired(true)
                    .setUserAuthenticationParameters(0,KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL)
                    .build())
                generateKeyPair()
            }
        }
        return Wire.encode(store.getCertificate(alias).publicKey.encoded)
    }
    private fun provision() {
        val primary=publicKey()
        Wire.key(backup)
        require(backup!=primary && confirmed && Wire.validId(digest))
        require(url.matches(Regex("https://[A-Za-z0-9.-]+/[A-Za-z0-9_./-]+[.]apk")) && url.length<=300)
        require(server.isBlank() || Relay.valid(server))
        val id=Wire.nonce()
        val extras=JSONObject().put("primary",primary).put("backup",backup)
            .put("id",id).put("server",server.trim())
        val prefix="android.app.extra.PROVISIONING_"
        qr=JSONObject().put(prefix+"DEVICE_ADMIN_COMPONENT_NAME","es.safephone.child/.Admin")
            .put(prefix+"DEVICE_ADMIN_PACKAGE_DOWNLOAD_LOCATION",url)
            .put(prefix+"DEVICE_ADMIN_PACKAGE_CHECKSUM",digest)
            .put(prefix+"LEAVE_ALL_SYSTEM_APPS_ENABLED",true)
            .put(prefix+"ADMIN_EXTRAS_BUNDLE",extras).toString()
        check(prefs.edit().putString("id",id).putString("server",server.trim()).commit())
        current=id
        notice="Código de instalación privado. Compara el identificador ${id.take(10)} en ambos teléfonos."
    }
    private fun review(code:String,remote:Boolean) {
        qr=""
        val pairing=pilot && !remote && code.startsWith("PAIR.")
        val q=code
        val action=if(pairing) {
            require(Wire.validId(q.removePrefix("PAIR.")))
            "PAIR"
        } else Wire.checkRequest(q)
        val id=q.split('.')[1]
        require(!remote || id==current)
        proof=pairing
        request=q
        if(pairing) {
            notice="Prueba de vinculación · Solo firma el código que ves en el móvil de prueba."
            return
        }
        notice="Teléfono ${id.take(10)} · " + if(action=="OPEN") "Retirar todas las restricciones" else "Activar restricciones"
    }
    private fun authorize(q:String) {
        if(proof) require(pilot && q.startsWith("PAIR.") && Wire.validId(q.removePrefix("PAIR."))) else Wire.checkRequest(q)
        val signature=Signature.getInstance("SHA256withECDSA")
        signature.initSign(store.getKey(alias,null) as PrivateKey)
        val pairing=proof
        val opening=!pairing && q.split('.')[2]=="OPEN"
        BiometricPrompt.Builder(this)
            .setTitle(if(pairing) "Verificar mi clave" else if(opening) "Retirar restricciones" else "Activar restricciones")
            .setSubtitle("SafePhone · "+q.split('.')[1].take(10))
            .setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL).build()
            .authenticate(BiometricPrompt.CryptoObject(signature),CancellationSignal(),mainExecutor,
                object:BiometricPrompt.AuthenticationCallback(){
                    override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult) {
                        attempt {
                            check(q==request && pairing==proof)
                            val signer=result.cryptoObject!!.signature!!
                            val answer=if(pairing) {
                                signer.update(q.toByteArray())
                                q+"."+Wire.encode(signer.sign())
                            } else signedResponse(q,signer)
                            request=""
                            qr=answer
                            if(pairing) {
                                notice="Lee esta firma en el teléfono de prueba. Aún no se ha activado el bloqueo."
                                return@attempt
                            }
                            notice="Escanea la firma desde el móvil del menor antes de que caduque la solicitud."
                            val host=prefs.getString("server","").orEmpty()
                            if(host.isNotEmpty() && q.split('.')[1]==current)
                                exchange(host,current,"answer",answer) { notice="Firma enviada. Comprueba el resultado en el otro móvil." }
                        }
                    }
                    override fun onAuthenticationError(code:Int,message:CharSequence) { notice=message.toString() }
                })
    }
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        current=prefs.getString("id","").orEmpty()
        server=prefs.getString("server","").orEmpty()
        setContent {
            Page("Mi familia") {
                if(current.isNotBlank()) Text("Último teléfono · "+current.take(10))
                if(request.isNotEmpty()) {
                    Button(onClick={attempt { authorize(request) }}) {
                        Text(if(proof) "Firmar prueba de vinculación" else if(request.split('.')[2]=="OPEN") "Autorizar desbloqueo" else "Autorizar bloqueo")
                    }
                    TextButton(onClick={request="";notice=""}) { Text("Cancelar") }
                } else {
                    if(pilot) Text("Piloto por USB · Sin restablecimiento. Cada adulto debe mostrar su clave y firmar una prueba en su propio móvil.")
                    Button(onClick={scan { review(it,false) }}) { Text(if(pilot) "Leer prueba o solicitud" else "Leer solicitud del teléfono") }
                    val host=prefs.getString("server","").orEmpty()
                    if(host.isNotEmpty() && current.isNotEmpty())
                        OutlinedButton(onClick={exchange(host,current,"request"){review(it,true)}}) { Text("Consultar solicitud remota") }
                    HorizontalDivider()
                    Text("Recuperación",style=MaterialTheme.typography.titleLarge)
                    Text("En otro móvil adulto con bloqueo de pantalla, muestra su clave y guárdalo en un lugar seguro.")
                    OutlinedButton(onClick={attempt { qr="KEY."+publicKey() }}) { Text("Mostrar mi clave pública") }
                    if (!pilot) {
                    Text("Preparar teléfono",style=MaterialTheme.typography.titleLarge)
                    Text("Solo laboratorio. El restablecimiento borra los datos. Verifica una copia restaurable, contraseñas y acceso a las cuentas. No uses el móvil habitual.")
                    OutlinedButton(onClick={scan { require(it.startsWith("KEY.")); Wire.key(it.drop(4)); backup=it.drop(4) }}) {
                        Text(if(backup.isEmpty()) "Escanear clave de recuperación" else "Clave leída · cambiar")
                    }
                    OutlinedTextField(url,{url=it.trim()},label={Text("URL HTTPS del APK infantil")})
                    OutlinedTextField(digest,{digest=it.trim()},label={Text("SHA-256 en Base64 URL")})
                    OutlinedTextField(server,{server=it.trim()},label={Text("Servidor HTTPS opcional")})
                    FilterChip(confirmed,{confirmed=!confirmed},{Text("He verificado mi copia y la recuperación")})
                    Button(enabled=confirmed && backup.isNotEmpty(),onClick={attempt { provision() }}) { Text("Crear QR de instalación") }
                    Text("En la bienvenida del dispositivo de prueba, toca seis veces el fondo y escanea el QR. Configura WhatsApp y prueba las llamadas antes de activar.")
                    }
                }
            }
        }
    }
}
