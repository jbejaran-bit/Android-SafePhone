package es.safephone.easy

import android.app.role.RoleManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*

private val forest=Color(0xFF00594F)
private val ink=Color(0xFF162F33)
private val mist=Color(0xFFF2F7F5)

class Home:ComponentActivity() {
    private val access by lazy { Access(this) }
    private var chosen by mutableStateOf(false)
    private var configured by mutableStateOf(false)
    private var enabled by mutableStateOf(false)
    private var unlock by mutableStateOf(false)
    private var catalog by mutableStateOf<Catalog?>(null)
    private val request=registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { refresh() }

    private fun refresh() {
        chosen=ownsHome()
        configured=access.configured
        enabled=access.enabled
        catalog=Catalog(this)
        Guard.refresh()
    }
    private fun open(intent:Intent?) {
        runCatching { startActivity(checkNotNull(intent)) }.onFailure {
            Toast.makeText(this,"No se ha podido abrir. Comprueba las apps del sistema.",Toast.LENGTH_LONG).show()
        }
    }
    private fun choose() {
        val role=getSystemService(RoleManager::class.java)
        if(role!=null && role.isRoleAvailable(RoleManager.ROLE_HOME) && !chosen)
            request.launch(role.createRequestRoleIntent(RoleManager.ROLE_HOME))
        else open(Intent(Settings.ACTION_HOME_SETTINGS))
    }
    override fun onResume() { super.onResume(); refresh() }
    override fun onStop() { unlock=false; super.onStop() }

    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            MaterialTheme(colorScheme=lightColorScheme(primary=forest,background=mist,onBackground=ink)) {
                Surface(Modifier.fillMaxSize(),color=mist,contentColor=ink) {
                    Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal=20.dp,vertical=12.dp)) {
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,
                            verticalAlignment=Alignment.CenterVertically) {
                            Text("SafePhone",fontSize=22.sp,fontWeight=FontWeight.Bold,color=forest)
                            TextButton(onClick={open(catalog?.emergency())}) {
                                Text("Emergencias",color=Color(0xFFA22230),fontWeight=FontWeight.Bold)
                            }
                        }
                        val active=chosen && enabled && Guard.connected.value
                        key(configured,enabled,unlock,active) {
                            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical=10.dp),
                                verticalArrangement=Arrangement.spacedBy(14.dp)) {
                                when {
                                    unlock -> Pin(false)
                                    active -> Dashboard()
                                    else -> Setup()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable private fun Title(tag:String,title:String) {
        Text(tag,color=forest,letterSpacing=1.5.sp,fontWeight=FontWeight.Bold,fontSize=12.sp)
        Text(title,style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.SemiBold)
    }

    @Composable private fun Action(label:String,ready:Boolean=true,click:()->Unit) {
        Button(onClick=click,enabled=ready,modifier=Modifier.fillMaxWidth().heightIn(min=58.dp)) {
            Text(label,fontSize=17.sp)
        }
    }

    @Composable private fun Setup() {
        when {
            !configured -> Pin(true)
            !chosen -> {
                Title("PASO 2 DE 3","Elige la pantalla de inicio")
                Text("Selecciona SafePhone como aplicación de inicio. Android seguirá permitiendo cambiarla desde Ajustes.")
                Action("Elegir SafePhone") { choose() }
            }
            else -> {
                Title("PASO 3 DE 3","Activa el filtro")
                Text("Con Accesibilidad, SafePhone detecta qué aplicación se abre y vuelve a Inicio si no está permitida. No lee mensajes ni fotos, no guarda el historial y no envía datos.")
                Text("Los ajustes del sistema siguen disponibles. El filtro puede desactivarse desde Android y no controla el contenido dentro de WhatsApp.")
                if(!Guard.connected.value) {
                    Text("En Accesibilidad busca SafePhone en las aplicaciones instaladas, activa el servicio y vuelve aquí. Si Android lo restringe, no estará activo.")
                    Action("Acepto y abro Accesibilidad") { open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                } else {
                    val missing=catalog?.apps?.filterValues { it==null }?.keys.orEmpty()
                    if(missing.isNotEmpty()) Text("Sin detectar en este móvil · "+missing.joinToString())
                    Action("Activar modo infantil") {
                        access.enable(true)
                        refresh()
                    }
                }
            }
        }
        if(configured) {
            if(enabled) Text("Filtro inactivo · revisa la configuración")
            TextButton(onClick={unlock=true}) { Text("Desactivar con PIN") }
        }
        TextButton(onClick={open(Intent(Settings.ACTION_HOME_SETTINGS))}) { Text("Volver a mi inicio anterior") }
    }

    @Composable private fun Pin(create:Boolean) {
        var pin by remember { mutableStateOf("") }
        var confirmation by remember { mutableStateOf("") }
        var error by remember { mutableStateOf("") }
        var busy by remember { mutableStateOf(false) }
        val scope=rememberCoroutineScope()
        BackHandler(!create) { if(!busy) unlock=false }
        Title(if(create) "PASO 1 DE 3" else "ACCESO FAMILIAR",if(create) "Crea tu PIN familiar" else "Desactivar el filtro")
        Text(if(create) "Elige seis cifras que solo conozca el adulto. Este PIN protege la salida desde SafePhone." else "Introduce el PIN del adulto para detener SafePhone. Después puedes elegir tu pantalla de inicio habitual.")
        @Composable fun field(label:String,value:String,change:(String)->Unit) {
            OutlinedTextField(value,{ if(it.length<=6 && it.all { c -> c in '0'..'9' }) change(it) },
                label={Text(label)},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth(),
                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.NumberPassword),
                visualTransformation=PasswordVisualTransformation())
        }
        field("PIN de 6 cifras",pin) { pin=it }
        if(create) field("Repite el PIN",confirmation) { confirmation=it }
        if(error.isNotEmpty()) Text(error,color=Color(0xFFA22230))
        Action(if(create) "Guardar PIN" else "Desactivar",!busy && pin.length==6 && (!create || confirmation.length==6)) {
            if(create && pin!=confirmation) { error="Los dos PIN deben coincidir."; return@Action }
            if(access.remaining>0) { error="Espera un minuto antes de intentarlo otra vez."; return@Action }
            val input=pin
            busy=true
            scope.launch {
                val ok=withContext(Dispatchers.Default) {
                    runCatching { if(create) { access.create(input); true } else access.verify(input) }.getOrDefault(false)
                }
                pin=""; confirmation=""; busy=false
                if(ok) {
                    if(!create) {
                        access.enable(false)
                        Guard.stop()
                        unlock=false
                        open(Intent(Settings.ACTION_HOME_SETTINGS))
                    }
                    refresh()
                } else error=when {
                    create -> "No se pudo guardar el PIN."
                    access.remaining>0 -> "Demasiados intentos. Espera un minuto."
                    else -> "PIN incorrecto. Inténtalo de nuevo."
                }
            }
        }
        if(!create) TextButton(onClick={unlock=false},enabled=!busy) { Text("Cancelar") }
    }

    @Composable private fun Dashboard() {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.SpaceBetween) {
            Text("Filtro activo",color=forest,fontWeight=FontWeight.Bold)
            OutlinedButton(onClick={unlock=true}) { Text("Acceso familiar") }
        }
        val packages=catalog?.apps ?: return
        packages.entries.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                row.forEach { (label,pkg) ->
                    val icon=remember(pkg) { pkg?.let { runCatching {
                        val bitmap=Bitmap.createBitmap(128,128,Bitmap.Config.ARGB_8888)
                        packageManager.getApplicationIcon(it).apply { setBounds(0,0,128,128); draw(Canvas(bitmap)) }
                        bitmap.asImageBitmap()
                    }.getOrNull() } }
                    Card(onClick={open(pkg?.let { packageManager.getLaunchIntentForPackage(it) })},
                        enabled=pkg!=null,modifier=Modifier.weight(1f).heightIn(min=122.dp),
                        colors=CardDefaults.cardColors(containerColor=Color.White,disabledContainerColor=Color(0xFFE2ECE8))) {
                        Column(Modifier.fillMaxWidth().padding(14.dp),horizontalAlignment=Alignment.CenterHorizontally,
                            verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            if(icon!=null) Image(icon,null,Modifier.size(52.dp))
                            else Spacer(Modifier.height(20.dp))
                            Text(label,fontSize=17.sp,fontWeight=FontWeight.SemiBold)
                            if(pkg==null) Text("No disponible",fontSize=12.sp)
                        }
                    }
                }
            }
        }
    }
}
