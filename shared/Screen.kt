package es.safephone

import android.graphics.Bitmap
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.dp
import com.google.zxing.*
import com.google.zxing.qrcode.QRCodeWriter
import com.journeyapps.barcodescanner.*
import java.net.URL
import javax.net.ssl.HttpsURLConnection

abstract class Screen : ComponentActivity() {
    var notice by mutableStateOf("")
    var qr by mutableStateOf("")
    private var onCode: ((String)->Unit)? = null
    private val reader = registerForActivityResult(ScanContract()) {
        val handler = onCode
        onCode = null
        it.contents?.let { code -> attempt { handler?.invoke(code) } }
    }
    fun scan(action: (String)->Unit) {
        onCode = action
        reader.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            .setBeepEnabled(false).setPrompt("Escanea el QR de SafePhone"))
    }
    fun attempt(block: ()->Unit) {
        runCatching(block).onFailure { notice = "Operación rechazada. Comprueba los datos y la configuración." }
    }
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
    @Composable fun Page(title: String, top: @Composable ()->Unit = {}, body: @Composable ColumnScope.()->Unit) {
        MaterialTheme(colorScheme = lightColorScheme(primary=Color(0xFF006B60),
            secondaryContainer=Color(0xFFD8EDE7),background=Color(0xFFF4F8F7))) {
            Surface(Modifier.fillMaxSize()) {
                Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Text("SAFE PHONE   /   LAB", color=MaterialTheme.colorScheme.primary,
                        style=MaterialTheme.typography.labelLarge)
                    Text(title, style=MaterialTheme.typography.headlineLarge)
                    top()
                    if (notice.isNotBlank()) Text(notice, color=Color(0xFF71441C))
                    if (qr.isNotEmpty()) {
                        val picture = remember(qr) {
                            val matrix = QRCodeWriter().encode(qr,BarcodeFormat.QR_CODE,800,800)
                            Bitmap.createBitmap(IntArray(640000) {
                                if (matrix[it%800,it/800]) -16777216 else -1
                            },800,800,Bitmap.Config.ARGB_8888).asImageBitmap()
                        }
                        Image(picture,"QR privado",Modifier.fillMaxWidth().aspectRatio(1f))
                        TextButton(onClick={qr=""}) { Text("Ocultar código") }
                    }
                    body()
                }
            }
        }
    }
    fun exchange(server:String, id:String, kind:String, payload:String?=null, done:(String)->Unit) {
        Thread {
            val result = runCatching { Relay.exchange(server,id,kind,payload) }
            runOnUiThread {
                if (!isDestroyed) result.fold({ attempt { done(it) } }, { notice="Sin respuesta del servidor. Usa el QR." })
            }
        }.start()
    }
}
