package com.example.escanerpos

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.horizontalScroll
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Switch
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Image
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.escanerpos.local.LabelPrintRow
import com.example.escanerpos.local.LocalApp
import com.example.escanerpos.local.PrinterSettings
import com.example.escanerpos.local.Store
import com.example.escanerpos.ui.theme.PosAlt
import com.example.escanerpos.ui.theme.PosSurface
import com.example.escanerpos.ui.theme.PosAccentStrong
import com.example.escanerpos.ui.theme.applyPosTheme
import com.example.escanerpos.ui.theme.OpenPOSTheme
import com.example.escanerpos.ui.theme.PosBackground
import com.example.escanerpos.ui.theme.PosBorder
import com.example.escanerpos.ui.theme.PosError
import com.example.escanerpos.ui.theme.PosGreen
import com.example.escanerpos.ui.theme.PosGreenDark
import com.example.escanerpos.ui.theme.PosMuted
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLException
import java.net.URL

/** Tema del POS: cada respuesta trae "X-Pos-Theme: #43a047 0" (1 = oscuro). Si no cambió, no se repinta nada. */
internal var posThemeHeader by mutableStateOf("") // el último aplicado; App() lo guarda para abrir ya con esos colores
internal fun usePosTheme(header: String?) {
    if (header == null || header == posThemeHeader) return
    val parts = header.trim().split(' ')
    val accent = runCatching { Color(android.graphics.Color.parseColor(parts[0])) }.getOrNull() ?: return
    applyPosTheme(accent, parts.getOrNull(1) == "1")
    posThemeHeader = header
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Íconos claros sobre la barra verde, como la barra superior del POS.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent { OpenPOSTheme { App() } }
    }
}

/** Renglón del ticket abierto en la PC. */
private data class TicketLine(val title: String, val qty: Double, val byWeight: Boolean, val total: Double)

/** Aviso corto que entra deslizándose y se va solo; rojo si es error. */
internal data class Toast(val text: String, val error: Boolean, val id: Long = System.nanoTime())

@Composable
internal fun ToastHost(toast: Toast?, onGone: () -> Unit, modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf(toast) }
    if (toast != null) shown = toast
    LaunchedEffect(toast?.id) { if (toast != null) { delay(if (toast.error) 3500 else 2000); onGone() } }
    AnimatedVisibility(toast != null, modifier, enter = slideInVertically { -it } + fadeIn(), exit = slideOutVertically { -it } + fadeOut()) {
        shown?.let { t ->
            Text(t.text, color = Color.White, fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
                    .background(if (t.error) PosError else PosAccentStrong, RoundedCornerShape(10.dp)).padding(horizontal = 14.dp, vertical = 10.dp))
        }
    }
}

/** Qué hace un código escaneado. Todo se registra en el POS a nombre de quien tenga la sesión abierta allá. */
/** [managersOnly]: solo gerente y administrador, como la pantalla Productos del POS; al vendedor ni se le muestra. */
private enum class Mode(val label: String, val hint: String, val managersOnly: Boolean = false) {
    Sell("Vender", "Toca ESCANEAR y apunta al código de barras.\nEl producto aparece en el ticket del POS."),
    Refund("Devolución", "Escanea el producto devuelto.\nSe registra igual que en Devoluciones del POS."),
    Stock("Inventario", "Escanea un producto para sumar existencias.\nQueda registrado en el POS a nombre de la sesión abierta.", true),
    Edit("Editar", "Escanea o busca un producto para cambiar su nombre, precio, categoría o tomarle foto.", true),
    Label("Etiqueta", "Escanea o busca un producto para imprimir su etiqueta\n(impresora Bluetooth en Configuración)."),
}

private data class ProductInfo(val code: String, val title: String, val stock: Double, val soldByWeight: Boolean,
                               val user: String, val canEditPhoto: Boolean, val price: Double = 0.0,
                               val category: String = "", val active: Boolean = true, val thumb: ByteArray? = null) {
    val unit get() = if (soldByWeight) "g" else "pzs"
    val priceText get() = "$" + "%.2f".format(java.util.Locale.US, price) + if (soldByWeight) "/kg" else ""
}

internal data class PosReply(val status: Int, val text: String) {
    val ok get() = status == 200
}

/** Foto que manda el POS en base64 (vacía si no tiene). */
internal fun decodeThumb(base64: String): ByteArray? =
    if (base64.isEmpty()) null else runCatching { android.util.Base64.decode(base64, android.util.Base64.DEFAULT) }.getOrNull()

/** Miniatura del producto, o un cuadro gris si no tiene foto. */
@Composable
internal fun Thumb(bytes: ByteArray?, size: Int = 44) {
    val bitmap = remember(bytes) { bytes?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull() } }
    if (bitmap != null) Image(bitmap, contentDescription = null, contentScale = ContentScale.Crop,
        modifier = Modifier.size(size.dp).clip(RoundedCornerShape(6.dp)))
    else Box(Modifier.size(size.dp).background(PosBorder, RoundedCornerShape(6.dp)))
}

/** Llama al POS; el texto de la respuesta ya viene en español para mostrarlo. Corre fuera del hilo de la UI. */
internal suspend fun callPos(config: PosConfig, url: String?, method: String = "GET", body: ByteArray? = null,
                            contentType: String = "image/jpeg"): PosReply = withContext(Dispatchers.IO) {
    if (url == null) return@withContext PosReply(0, "Revisa la IP, el puerto y el código en Configuración")
    try {
        val conn = URL(url).openConnection() as HttpsURLConnection
        conn.sslSocketFactory = PosLink.pinnedSocketFactory(config.fingerprint)
        conn.hostnameVerifier = HostnameVerifier { _, _ -> true } // la identidad la da la huella, no el nombre del equipo
        conn.connectTimeout = 5000 // wifi con señal débil o el teléfono saliendo de ahorro de energía tardan en conectar
        conn.readTimeout = 10000
        conn.requestMethod = method
        try {
            if (method == "POST") {
                val bytes = body ?: ByteArray(0)
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", contentType)
                conn.setFixedLengthStreamingMode(bytes.size)
                conn.outputStream.use { it.write(bytes) }
            }
            val status = conn.responseCode
            usePosTheme(conn.getHeaderField("X-Pos-Theme")) // el admin pudo cambiarlo: se nota en la siguiente consulta
            val text = (if (status < 400) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }?.trim().orEmpty()
            PosReply(status, text.ifEmpty { "El POS respondió $status" })
        } finally {
            conn.disconnect()
        }
    } catch (e: SSLException) {
        PosReply(0, "Este no es tu POS (la huella no coincide). Vuelve a escanear el código QR en Configuración.")
    } catch (e: Exception) {
        PosReply(0, "Sin conexión: ¿el POS está abierto y en la misma red wifi?")
    }
}

/** Foto lista para mandar: derecha según EXIF y de menos de 2048 px (el POS la guarda a 400). */
internal fun shrinkPhoto(file: File): ByteArray {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1024) sample *= 2
    val bitmap = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
        ?: error("foto ilegible")
    // La cámara guarda la foto "acostada" y anota el giro en EXIF; BitmapFactory lo ignora.
    val degrees = when (ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    val upright = if (degrees == 0f) bitmap
    else Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(degrees) }, true)
    return ByteArrayOutputStream().also { upright.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
}

private fun formatQty(q: Double) = if (q % 1.0 == 0.0) q.toLong().toString() else q.toString()

/** Cómo se usa la app: tienda completa en el teléfono, o extensión de la PC. Se elige la primera vez. */
@Composable
private fun App() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("pos", Context.MODE_PRIVATE) }
    var appMode by remember { mutableStateOf(prefs.getString("appMode", "")!!) }
    LaunchedEffect(posThemeHeader) { if (posThemeHeader.isNotEmpty()) prefs.edit().putString("theme", posThemeHeader).apply() }
    fun setMode(m: String) { prefs.edit().putString("appMode", m).apply(); appMode = m }
    when (appMode) {
        "local" -> LocalApp(onUsePc = { setMode("pc") })
        "pc" -> PcApp(onUseLocal = { setMode("local") })
        else -> ModeChooser { setMode(it) }
    }
}

@Composable
private fun ModeChooser(onChoose: (String) -> Unit) {
    Column(Modifier.fillMaxSize().background(PosBackground)) {
        TopBar("OpenPOS", null) {}
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("¿Cómo vas a usar la app?", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
            listOf(
                Triple("local", "Solo en este teléfono", "Tienda completa aquí: vender, cobrar, corte, productos, usuarios e impresora Bluetooth. Sin PC."),
                Triple("pc", "Como extensión de una PC", "Escáner, inventario, devoluciones y fotos para el OpenPOS de escritorio, en la misma red wifi."),
            ).forEach { (mode, title, desc) ->
                Panel(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(desc, color = PosMuted, fontSize = 14.sp)
                        Button(onClick = { onChoose(mode) }, shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PosGreen), modifier = Modifier.fillMaxWidth()) { Text("Elegir") }
                    }
                }
            }
            Text("Puedes cambiarlo después; los datos de cada modo se conservan.", color = PosMuted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun PcApp(onUseLocal: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("pos", Context.MODE_PRIVATE) }
    // Con PC manda el tema del admin (el último que llegó); el modo sin PC tiene el suyo. Antes del primer dibujo: sin parpadeo.
    remember { posThemeHeader = ""; usePosTheme(prefs.getString("theme", null) ?: "#43a047 0") }
    var config by remember {
        mutableStateOf(PosConfig(prefs.getString("ip", "")!!, prefs.getString("port", "8765")!!, prefs.getString("key", "")!!,
            prefs.getString("fp", "")!!))
    }
    var showSettings by remember { mutableStateOf(!config.isComplete) } // primera vez: a configurar
    // Sesión del teléfono: el token que dio el POS al iniciar sesión con usuario y contraseña.
    var token by remember { mutableStateOf(prefs.getString("token", "")!!) }
    var userName by remember { mutableStateOf(prefs.getString("user", "")!!) }
    fun setSession(newToken: String, name: String) {
        prefs.edit().putString("token", newToken).putString("user", name).apply()
        token = newToken
        userName = name
    }

    val appScope = rememberCoroutineScope()
    fun logout() {
        val t = token
        appScope.launch { callPos(config, PosLink.url(config, "/logout", mapOf("t" to t)), "POST") } // sin red: el token muere al reiniciar el POS
        setSession("", "")
        showSettings = false // a iniciar sesión
    }

    BackHandler(enabled = showSettings && config.isComplete) { showSettings = false }
    // Pedidos del mesero sin enviar a cocina (por mesa): sobreviven a abrir Configuración; al cambiar de sesión se borran.
    val drafts = remember(token) { mutableStateOf(mapOf<Int, List<DraftLine>>()) }
    val selectedTable = remember(token) { mutableStateOf<Int?>(null) } // la mesa elegida, igual: se conserva al volver
    // Restaurante: solo mesas, carta y ticket; en un restaurante no se escanea. null = todavía no se sabe.
    var restaurant by remember(token) { mutableStateOf<Boolean?>(null) }

    // En horizontal los botones del sistema van a un lado: que no tapen nada.
    Column(Modifier.fillMaxSize().background(PosBackground).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        TopBar(
            title = if (showSettings) "Configuración" else if (token.isEmpty()) "Iniciar sesión" else if (restaurant == true) "Mesero" else "Escáner POS",
            action = if (showSettings) (if (config.isComplete) "← Volver" else null) else "⚙  Configuración",
            onAction = { showSettings = !showSettings },
        )
        if (showSettings) {
            SettingsScreen(config, onUseLocal, sessionUser = userName.takeIf { token.isNotEmpty() }, onLogout = ::logout,
                unsentDrafts = drafts.value.values.sumOf { lines -> lines.sumOf { it.qty } }) { saved ->
                prefs.edit().putString("ip", saved.ip).putString("port", saved.port).putString("key", saved.key)
                    .putString("fp", saved.fingerprint).apply()
                if (saved != config) setSession("", "") // otro POS: otra sesión
                config = saved
                showSettings = false
            }
        } else if (token.isEmpty()) {
            LoginScreen(config) { newToken, name -> setSession(newToken, name) }
        } else {
            LaunchedEffect(token) {
                while (restaurant == null) {
                    val reply = callPos(config, PosLink.url(config, "/session", mapOf("t" to token)))
                    when {
                        reply.status == 401 -> setSession("", "")
                        reply.ok -> restaurant = runCatching { JSONObject(reply.text).optBoolean("restaurant") }.getOrDefault(false)
                        reply.status != 0 -> restaurant = false // 409: comercio, y en la PC está otra persona
                        else -> delay(3000) // sin conexión: reintenta
                    }
                }
            }
            when (restaurant) {
                true -> WaiterScreen(config, token, drafts, selectedTable, onLoggedOut = { setSession("", "") })
                false -> ScanScreen(config, token, userName, onLoggedOut = { setSession("", "") })
                null -> Text("Conectando con el POS…", color = PosMuted, modifier = Modifier.padding(16.dp))
            }
        }
    }
}

/** Barra verde con título y botón tipo píldora, igual que la del POS. */
@Composable
internal fun TopBar(title: String, action: String?, onAction: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(PosGreen).statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (action != null) {
            OutlinedButton(
                onClick = onAction,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White.copy(alpha = 0.15f), contentColor = Color.White),
            ) { Text(action, fontWeight = FontWeight.Bold) }
        }
    }
}

/** Tarjeta blanca con borde suave, como los paneles del POS. */
@Composable
internal fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.background(PosSurface, RoundedCornerShape(8.dp)).border(1.dp, PosBorder, RoundedCornerShape(8.dp))) { content() }
}

@Composable
private fun ScanScreen(config: PosConfig, token: String, userName: String, onLoggedOut: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val beeper = remember { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80) }
    var mode by rememberSaveable { mutableStateOf(Mode.Sell) }
    // En la computadora hay otra persona (o nadie): se muestra hasta que una respuesta salga bien.
    var notAtWorkstation by remember { mutableStateOf(false) }
    // OpenPOS cerrado en la PC (o sin red): nada funciona hasta que responda. Se revisa cada pocos segundos.
    var pcOffline by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<Toast?>(null) }
    var ticket by remember { mutableStateOf(listOf<TicketLine>()) }
    var ticketTotal by remember { mutableStateOf(0.0) }
    var ticketRefresh by remember { mutableIntStateOf(0) }
    fun url(path: String, params: Map<String, String> = emptyMap()) = PosLink.url(config, path, mapOf("t" to token) + params)

    /** Llama al POS con la sesión del teléfono; 401 = el POS ya no la reconoce (se reinició): a iniciar sesión. */
    suspend fun call(path: String, params: Map<String, String> = emptyMap(), method: String = "GET", body: ByteArray? = null,
                     contentType: String = "image/jpeg"): PosReply {
        val reply = callPos(config, url(path, params), method, body, contentType)
        pcOffline = reply.status == 0
        when (reply.status) {
            401 -> onLoggedOut()
            409 -> notAtWorkstation = true
            200 -> notAtWorkstation = false
        }
        return reply
    }
    // Hasta saber el rol, solo lo que cualquiera puede hacer. El POS revisa el permiso de todos modos.
    var canManage by rememberSaveable { mutableStateOf(false) }
    val modes = Mode.entries.filter { !it.managersOnly || canManage }
    LaunchedEffect(token) { // el aviso aparece al abrir, no hasta el primer escaneo
        val reply = call("/session")
        if (reply.ok) canManage = runCatching { JSONObject(reply.text).getBoolean("canManageProducts") }.getOrDefault(false)
        if (mode !in Mode.entries.filter { !it.managersOnly || canManage }) mode = Mode.Sell
    }
    var manualCode by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var product by remember { mutableStateOf<ProductInfo?>(null) } // el del diálogo abierto
    var photoCode by rememberSaveable { mutableStateOf<String?>(null) } // sobrevive si Android recrea la app al volver de la cámara

    // El ticket abierto en Ventas de la PC; también sirve para saber si OpenPOS sigue abierto.
    LaunchedEffect(token, ticketRefresh) {
        while (true) {
            val reply = call("/ticket")
            if (reply.ok) runCatching {
                val o = JSONObject(reply.text)
                val a = o.getJSONArray("lines")
                ticket = (0 until a.length()).map { i -> a.getJSONObject(i).let {
                    TicketLine(it.getString("title"), it.getDouble("qty"), it.getBoolean("byWeight"), it.getDouble("total")) } }
                ticketTotal = o.getDouble("total")
            }
            delay(3000)
        }
    }

    fun log(@Suppress("UNUSED_PARAMETER") code: String, reply: PosReply) {
        if (reply.status != 0) toast = Toast(reply.text.trim(), !reply.ok) // sin conexión lo dice el aviso fijo
        if (reply.ok) ticketRefresh++
        beeper.startTone(if (reply.ok) ToneGenerator.TONE_PROP_BEEP else ToneGenerator.TONE_PROP_NACK, 150)
    }

    fun work(block: suspend () -> Unit) = scope.launch {
        busy = true
        try { block() } finally { busy = false }
    }

    // Sugerencias del POS mientras se escribe (nombre o código); espera a que deje de teclear.
    var suggestions by remember { mutableStateOf(listOf<Triple<String, String, ByteArray?>>()) }
    LaunchedEffect(manualCode) {
        if (manualCode.length < 2) { suggestions = emptyList(); return@LaunchedEffect }
        delay(300)
        val reply = callPos(config, url("/search", mapOf("q" to manualCode)))
        if (!reply.ok && reply.status !in listOf(0, 401, 409)) toast = Toast(reply.text.trim(), true)
        suggestions = if (!reply.ok) emptyList() else runCatching {
            val a = JSONArray(reply.text)
            (0 until a.length()).map { i -> a.getJSONObject(i).let { o ->
                Triple(o.getString("code"), "${o.getString("title")} · $" + "%.2f".format(Locale.US, o.getDouble("price")) +
                    (if (o.getBoolean("soldByWeight")) "/kg" else ""), decodeThumb(o.optString("thumb"))) } }
        }.getOrDefault(emptyList())
    }

    fun onCode(code: String) = work {
        if (mode == Mode.Sell) {
            log(code, call("/scan", mapOf("code" to code))) // el POS dice qué agregó, o que no existe
            return@work
        }
        val reply = call("/product", mapOf("code" to code))
        val info = if (!reply.ok) null else runCatching {
            val o = JSONObject(reply.text)
            ProductInfo(code, o.getString("title"), o.getDouble("stock"), o.getBoolean("soldByWeight"),
                o.getString("user"), o.getBoolean("canEditPhoto"), o.optDouble("price", 0.0),
                o.optString("category"), o.optBoolean("active", true), decodeThumb(o.optString("thumb")))
        }.getOrNull()
        when {
            !reply.ok -> log(code, reply)
            info == null -> log(code, PosReply(0, "Respuesta inesperada: ¿el POS está actualizado?"))
            mode == Mode.Edit && !info.canEditPhoto -> // mismo permiso: administrar productos
                log(code, PosReply(403, "${info.user} no puede editar productos: abre sesión en el POS como gerente o administrador"))
            else -> product = info
        }
    }

    fun submit() {
        val typed = manualCode.trim()
        if (typed.isEmpty()) return
        val code = if (typed.all(Char::isDigit) || suggestions.isEmpty()) typed else suggestions.first().first
        onCode(code)
        manualCode = ""
    }

    // ZXing: cámara propia, sin Google Play services. Pide el permiso de cámara la primera vez.
    val scanner = rememberLauncherForActivityResult(ScanContract()) { result -> result.contents?.let { onCode(it) } }

    val photoFile = remember { File(context.cacheDir, "fotos/producto.jpg").apply { parentFile?.mkdirs() } }
    val photoUri = remember { FileProvider.getUriForFile(context, "${context.packageName}.fotos", photoFile) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val code = photoCode ?: return@rememberLauncherForActivityResult
        photoCode = null
        if (!saved) return@rememberLauncherForActivityResult
        work {
            val bytes = withContext(Dispatchers.Default) { runCatching { shrinkPhoto(photoFile) }.getOrNull() }
            log(code, if (bytes == null) PosReply(0, "No se pudo leer la foto")
                      else call("/photo", mapOf("code" to code), "POST", bytes))
        }
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) camera.launch(photoUri)
        else photoCode?.let { log(it, PosReply(0, "Sin permiso de cámara")); photoCode = null }
    }
    fun takePhoto(code: String) {
        photoCode = code
        // ZXing declara CAMERA: sin el permiso concedido, Android no deja abrir la app de cámara.
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) camera.launch(photoUri)
        else cameraPermission.launch(Manifest.permission.CAMERA)
    }

    product?.takeIf { mode == Mode.Edit }?.let { p ->
        EditProductDialog(p, busy, onDismiss = { product = null }, onPhoto = { product = null; takePhoto(p.code) }) { form ->
            work {
                val reply = call("/edit", mapOf("code" to p.code), "POST", form.toByteArray(), "application/x-www-form-urlencoded")
                log(p.code, reply)
                if (reply.ok) product = null
            }
        }
    }
    product?.takeIf { mode != Mode.Edit }?.let { p ->
        ActionDialog(mode, p, onDismiss = { product = null }) { qty, reason, sale ->
            product = null
            when (mode) {
                Mode.Stock -> work { log(p.code, call("/stock", mapOf("code" to p.code, "qty" to qty), "POST")) }
                Mode.Refund -> work {
                    val params = mapOf("code" to p.code, "qty" to qty, "reason" to reason, "sale" to sale)
                    log(p.code, call("/return", params, "POST"))
                }
                Mode.Sell, Mode.Label, Mode.Edit -> Unit
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.weight(1f).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(userName, fontWeight = FontWeight.Bold)
                    Text("${config.ip}:${config.port}", color = PosMuted, fontSize = 13.sp)
                }
            }

            if (pcOffline) {
                Box(Modifier.fillMaxWidth().background(PosError, RoundedCornerShape(8.dp)).padding(16.dp)) {
                    Column {
                        Text("OpenPOS no responde en la PC", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("Abre OpenPOS en la computadora (${config.ip}) y revisa que estén en la misma red. Se reintenta solo.",
                            color = Color.White, fontSize = 14.sp)
                    }
                }
            } else if (notAtWorkstation) {
                Box(Modifier.fillMaxWidth().background(PosError, RoundedCornerShape(8.dp)).padding(16.dp)) {
                    Column {
                        Text("No has iniciado sesión en tu lugar de trabajo", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("Inicia sesión en la computadora del POS como $userName para escanear.", color = Color.White, fontSize = 14.sp)
                    }
                }
            }

            // Qué hace el siguiente código: como las secciones de la barra lateral del POS. Desliza si no caben.
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                modes.forEach { m ->
                    val padding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    if (m == mode) Button(onClick = {}, shape = RoundedCornerShape(18.dp), contentPadding = padding,
                        colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text(m.label, fontSize = 14.sp, maxLines = 1) }
                    else OutlinedButton(onClick = { mode = m }, shape = RoundedCornerShape(18.dp), contentPadding = padding) {
                        Text(m.label, fontSize = 14.sp, maxLines = 1)
                    }
                }
            }

            // El mismo ticket que está abierto en Ventas de la PC.
            Panel(Modifier.weight(1f).fillMaxWidth()) {
                Column {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Ticket", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("$" + "%.2f".format(Locale.US, ticketTotal), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                    }
                    HorizontalDivider(color = PosBorder)
                    if (ticket.isEmpty()) Text(if (mode == Mode.Sell) "El ticket de la PC está vacío.\n" + mode.hint else mode.hint,
                        color = PosMuted, modifier = Modifier.padding(16.dp))
                    LazyColumn {
                        itemsIndexed(ticket) { i, l ->
                            Row(
                                Modifier.fillMaxWidth().background(if (i % 2 == 1) PosAlt else PosSurface)
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(l.title, fontWeight = FontWeight.Bold)
                                    Text(if (l.byWeight) "${formatQty(l.qty)} g" else "${formatQty(l.qty)} pzs", fontSize = 13.sp, color = PosMuted)
                                }
                                Text("$" + "%.2f".format(Locale.US, l.total), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (suggestions.isNotEmpty()) Panel(Modifier.fillMaxWidth()) {
                Column {
                    suggestions.forEach { (code, label, thumb) ->
                        Row(Modifier.fillMaxWidth().clickable { onCode(code); manualCode = "" }.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Thumb(thumb)
                            Text(label, Modifier.weight(1f))
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = manualCode,
                    onValueChange = { manualCode = it.trimStart() },
                    placeholder = { Text("Buscar producto o código") },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    // Enviar = código tal cual; si no es código, la primera sugerencia.
                    keyboardActions = KeyboardActions(onSend = { submit() }),
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = { submit() },
                    enabled = manualCode.isNotBlank() && !busy && !pcOffline,
                    shape = RoundedCornerShape(6.dp),
                ) { Text(if (mode == Mode.Sell) "Agregar" else "Buscar") }
            }
        }

        // Botón tipo píldora sobre la barra de navegación del sistema (gestos o 3 botones), sin tocarla.
        Button(
            onClick = { // un toque = un código
                scanner.launch(ScanOptions().setPrompt("Apunta al código de barras")
                    .setBeepEnabled(false) // el pitido lo da la respuesta del POS
                    .setOrientationLocked(false)
                    .setCaptureActivity(ScanActivity::class.java)) // con botón de flash
            },
            enabled = !busy && !notAtWorkstation && !pcOffline,
            shape = RoundedCornerShape(32.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PosGreen),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
            modifier = Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 12.dp).fillMaxWidth().height(64.dp),
        ) { Text(if (busy) "Enviando…" else "▣  Escanear código", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
    }
    ToastHost(toast, onGone = { toast = null }, modifier = Modifier.align(Alignment.TopCenter))
    }
}

/** Confirma la acción sobre el producto escaneado; la cantidad va en piezas o gramos, como en el POS. */
@Composable
private fun ActionDialog(mode: Mode, p: ProductInfo, onDismiss: () -> Unit, onConfirm: (qty: String, reason: String, sale: String) -> Unit) {
    val context = LocalContext.current
    var qty by remember { mutableStateOf("1") }
    var reason by remember { mutableStateOf("") }
    var sale by remember { mutableStateOf("") }
    val qtyValue = qty.replace(',', '.').toDoubleOrNull()
    val valid = mode == Mode.Label || (qtyValue != null && qtyValue > 0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(when (mode) { Mode.Stock -> "Agregar a inventario"; Mode.Refund -> "Devolución"
            Mode.Label -> "Etiqueta"; else -> "Foto del producto" }) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(p.title, fontWeight = FontWeight.Bold)
                Text("Existencias: ${formatQty(p.stock)} ${p.unit}", color = PosMuted)
                if (mode == Mode.Label) {
                    Text(p.priceText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    LabelPrintRow(remember { Store(context.applicationContext) }, p.title, p.priceText, p.code)
                }
                if (mode != Mode.Label) {
                    OutlinedTextField(
                        value = qty, onValueChange = { qty = it },
                        label = { Text(if (p.soldByWeight) "Cantidad (gramos)" else "Cantidad (piezas)") },
                        singleLine = true, shape = RoundedCornerShape(6.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }
                if (mode == Mode.Refund) {
                    OutlinedTextField(
                        value = reason, onValueChange = { reason = it },
                        label = { Text("Motivo (opcional)") }, shape = RoundedCornerShape(6.dp),
                    )
                    OutlinedTextField(
                        value = sale, onValueChange = { sale = it.filter(Char::isDigit) },
                        label = { Text("No. de venta (opcional)") }, singleLine = true, shape = RoundedCornerShape(6.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                if (mode != Mode.Label)
                    Text("Queda registrado a nombre de ${p.user} (sesión abierta en el POS).", fontSize = 13.sp, color = PosMuted)
            }
        },
        confirmButton = {
            if (mode == Mode.Label) TextButton(onClick = onDismiss) { Text("Listo") }
            else Button(
                onClick = { onConfirm(qtyValue?.toString().orEmpty(), reason.trim(), sale) },
                enabled = valid,
                colors = ButtonDefaults.buttonColors(containerColor = PosGreen),
            ) { Text(when (mode) { Mode.Stock -> "Agregar"; Mode.Refund -> "Registrar"; else -> "Tomar foto" }) }
        },
        dismissButton = { if (mode != Mode.Label) TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Usuario y contraseña del POS: el teléfono solo actúa si es la misma persona que está en la computadora. */
@Composable
private fun LoginScreen(config: PosConfig, onLoggedIn: (token: String, user: String) -> Unit) {
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun submit() = scope.launch {
        busy = true
        fun enc(s: String) = java.net.URLEncoder.encode(s, "UTF-8")
        // En el cuerpo y no en la URL, para que la contraseña no quede en registros.
        val body = "user=${enc(user.trim())}&pass=${enc(pass)}".toByteArray()
        val reply = callPos(config, PosLink.url(config, "/login", emptyMap()), "POST", body, "application/x-www-form-urlencoded")
        busy = false
        val session = if (reply.ok) runCatching { JSONObject(reply.text) }.getOrNull() else null
        if (session != null) onLoggedIn(session.getString("token"), session.getString("user"))
        else error = if (reply.ok) "Respuesta inesperada: ¿el POS está actualizado?" else reply.text
    }

    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Tu usuario del POS", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                Text("El mismo con el que entras en la computadora. Solo podrás escanear cuando esa computadora tenga tu sesión abierta.",
                    color = PosMuted, fontSize = 14.sp)
                OutlinedTextField(
                    value = user, onValueChange = { user = it; error = null },
                    label = { Text("Usuario") }, singleLine = true, shape = RoundedCornerShape(6.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = pass, onValueChange = { pass = it; error = null },
                    label = { Text("Contraseña") }, singleLine = true, shape = RoundedCornerShape(6.dp),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (user.isNotBlank() && pass.isNotEmpty() && !busy) submit() }),
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { Text(it, color = PosError, fontSize = 13.sp) }
            }
        }
        Button(
            onClick = { submit() },
            enabled = user.isNotBlank() && pass.isNotEmpty() && !busy,
            shape = RoundedCornerShape(6.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PosGreen),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(if (busy) "Entrando…" else "Entrar", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
    }
}

// Barra visible a la derecha: Compose no la dibuja sola. Va antes de verticalScroll para medir la ventana, no el contenido.
internal fun Modifier.scrollbar(state: ScrollState): Modifier = drawWithContent {
    drawContent()
    if (state.maxValue > 0) {
        val bar = size.height * size.height / (size.height + state.maxValue)
        val y = state.value.toFloat() / state.maxValue * (size.height - bar)
        drawRoundRect(PosMuted.copy(alpha = 0.6f), Offset(size.width - 6.dp.toPx(), y), Size(4.dp.toPx(), bar), CornerRadius(2.dp.toPx()))
    }
}

@Composable
private fun SettingsScreen(initial: PosConfig, onUseLocal: () -> Unit, sessionUser: String?, onLogout: () -> Unit,
                           unsentDrafts: Int, onSave: (PosConfig) -> Unit) {
    var askLogout by remember { mutableStateOf(false) }
    var ip by remember { mutableStateOf(initial.ip) }
    var port by remember { mutableStateOf(initial.port) }
    var key by remember { mutableStateOf(initial.key) }
    var fingerprint by remember { mutableStateOf(initial.fingerprint) }
    var showKey by remember { mutableStateOf(false) }
    var qrError by remember { mutableStateOf<String?>(null) }
    val config = PosConfig(ip.trim(), port.trim(), key.trim(), PosLink.normalizeFingerprint(fingerprint))
    val valid = PosLink.scanUrl(config, "0") != null && config.isComplete

    // El QR de Configuración de tienda trae todo: IP, puerto, código y huella. Se guarda al leerlo.
    val qrScanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val text = result.contents ?: return@rememberLauncherForActivityResult
        val scanned = PosLink.fromQr(text)
        if (scanned == null) qrError = "Ese no es el código QR del POS. Está en Configuración de tienda → Escáner de teléfono."
        else onSave(scanned)
    }

    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().scrollbar(scroll).verticalScroll(scroll).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Sesión: quién está conectado y el único lugar para cerrarla (con confirmación: no se cierra por un toque sin querer).
        if (sessionUser != null) Panel(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Sesión", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                    Text(sessionUser.ifEmpty { "Conectado" }, color = PosMuted, fontSize = 14.sp)
                }
                OutlinedButton(onClick = { askLogout = true }, shape = RoundedCornerShape(6.dp)) {
                    Text("Cerrar sesión", color = PosError, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (askLogout) AlertDialog(
            onDismissRequest = { askLogout = false },
            title = { Text("¿Cerrar sesión?") },
            text = {
                Text((if (unsentDrafts > 0) "Tienes $unsentDrafts platillo(s) sin enviar a cocina: se perderán. " else "") +
                    "Las mesas y lo ya enviado al POS se quedan. Para volver, inicia sesión con tu usuario.")
            },
            confirmButton = { Button(onClick = { askLogout = false; onLogout() }) { Text("Cerrar sesión") } },
            dismissButton = { TextButton(onClick = { askLogout = false }) { Text("Cancelar") } },
        )
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Conexión con el POS", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                Text("Escanea el código QR del POS: Configuración de tienda → Escáner de teléfono → Mostrar código QR "
                    + "(solo el administrador lo ve). O copia los datos a mano.", color = PosMuted, fontSize = 14.sp)
                Button(
                    onClick = {
                        qrError = null
                        qrScanner.launch(ScanOptions().setPrompt("Apunta al código QR del POS").setBeepEnabled(false)
                            .setDesiredBarcodeFormats(ScanOptions.QR_CODE).setOrientationLocked(false)
                            .setCaptureActivity(ScanActivity::class.java))
                    },
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PosGreen),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text("Escanear código QR del POS", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                qrError?.let { Text(it, color = PosError, fontSize = 13.sp) }
                OutlinedTextField(
                    value = ip, onValueChange = { ip = it },
                    label = { Text("IP local del POS") }, placeholder = { Text("192.168.1.50") },
                    singleLine = true, shape = RoundedCornerShape(6.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = port, onValueChange = { port = it.filter(Char::isDigit) },
                    label = { Text("Puerto") },
                    singleLine = true, shape = RoundedCornerShape(6.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                // El código va oculto, como en el POS: solo se ve al tocar "Mostrar".
                OutlinedTextField(
                    value = key, onValueChange = { key = it },
                    label = { Text("Código de conexión") },
                    singleLine = true, shape = RoundedCornerShape(6.dp),
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    trailingIcon = { TextButton(onClick = { showKey = !showKey }) { Text(if (showKey) "Ocultar" else "Mostrar") } },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = fingerprint, onValueChange = { fingerprint = it },
                    label = { Text("Huella del certificado") },
                    supportingText = { Text("64 letras y números; aparece como \"Huella\" en el POS") },
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!valid && (ip.isNotBlank() || key.isNotBlank())) {
                    Text("Escribe solo la IP (sin http://), el puerto, el código y la huella completa.", color = PosError, fontSize = 13.sp)
                }
            }
        }
        Button(
            onClick = { onSave(config) },
            enabled = valid,
            shape = RoundedCornerShape(6.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PosGreen),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Guardar", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        // Para etiquetas en el modo Etiqueta: la impresora es del teléfono, no del POS.
        val context = LocalContext.current
        PrinterSettings(remember { Store(context.applicationContext) })
        ModeSwitchCard("Usar solo en este teléfono", "Tienda completa sin PC: ventas, productos, usuarios y corte", onUseLocal)
    }
}

/** Editar desde el teléfono (modo extensión): datos básicos y foto. Lo guarda el POS, que vuelve a revisar el permiso. */
@Composable
private fun EditProductDialog(p: ProductInfo, busy: Boolean, onDismiss: () -> Unit, onPhoto: () -> Unit, onSave: (form: String) -> Unit) {
    var title by remember { mutableStateOf(p.title) }
    var price by remember { mutableStateOf("%.2f".format(Locale.US, p.price)) }
    var category by remember { mutableStateOf(p.category) }
    var active by remember { mutableStateOf(p.active) }
    val priceValue = price.replace(',', '.').replace("$", "").trim().toDoubleOrNull()
    val valid = title.isNotBlank() && priceValue != null && priceValue > 0
    fun enc(v: String) = java.net.URLEncoder.encode(v, "UTF-8")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar producto") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Thumb(p.thumb, 96)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(p.code, color = PosMuted, fontSize = 13.sp)
                        OutlinedButton(onClick = onPhoto, enabled = !busy, shape = RoundedCornerShape(6.dp)) {
                            Text(if (p.thumb == null) "Tomar foto" else "Cambiar foto")
                        }
                    }
                }
                OutlinedTextField(title, { title = it }, label = { Text("Nombre") }, singleLine = true, shape = RoundedCornerShape(6.dp))
                OutlinedTextField(price, { price = it }, label = { Text(if (p.soldByWeight) "Precio por kilo" else "Precio") },
                    singleLine = true, shape = RoundedCornerShape(6.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(category, { category = it }, label = { Text("Categoría (opcional)") }, singleLine = true,
                    shape = RoundedCornerShape(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Activo (se puede vender)", Modifier.weight(1f))
                    Switch(checked = active, onCheckedChange = { active = it })
                }
                Text("La foto se guarda en cuanto la tomas; lo demás al tocar Guardar.", fontSize = 13.sp, color = PosMuted)
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave("title=${enc(title.trim())}&price=$priceValue&category=${enc(category.trim())}&active=${if (active) 1 else 0}")
            }, enabled = valid && !busy, colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Tarjeta para cambiar entre "solo en este teléfono" y "extensión de una PC". */
@Composable
internal fun ModeSwitchCard(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(PosSurface)
            .border(1.dp, PosGreen.copy(alpha = 0.5f), RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(40.dp).background(PosGreen.copy(alpha = 0.12f), RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
            Text("⇄", color = PosGreenDark, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, color = PosGreenDark)
            Text(subtitle, color = PosMuted, fontSize = 13.sp)
        }
        Text("›", color = PosGreenDark, fontSize = 28.sp)
    }
}
