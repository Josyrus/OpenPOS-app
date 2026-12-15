package com.example.escanerpos.local

import com.example.escanerpos.ui.theme.PosText
import com.example.escanerpos.ui.theme.PosGreenLight
import com.example.escanerpos.ui.theme.applyNamedTheme
import com.example.escanerpos.ui.theme.PosThemes
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.escanerpos.Panel
import com.example.escanerpos.ToastHost
import com.example.escanerpos.Toast
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.text.style.TextAlign
import com.example.escanerpos.ModeSwitchCard
import com.example.escanerpos.Thumb
import com.example.escanerpos.ScanActivity
import com.example.escanerpos.TopBar
import com.example.escanerpos.shrinkPhoto
import com.example.escanerpos.ui.theme.PosSurface
import com.example.escanerpos.ui.theme.PosBackground
import com.example.escanerpos.ui.theme.PosBorder
import com.example.escanerpos.ui.theme.PosError
import com.example.escanerpos.ui.theme.PosGreen
import com.example.escanerpos.ui.theme.PosGreenDark
import com.example.escanerpos.ui.theme.PosMuted
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Secciones, como la barra lateral del POS de escritorio; cada una con el permiso que pide allá. */
private enum class Section(val label: String) { Sell("Vender"), Cut("Corte"), Products("Productos"), Users("Usuarios"), Config("Tienda") }

private fun Section.allowed(role: Role) = when (this) {
    Section.Sell, Section.Cut -> true
    Section.Products -> role.canManageProducts
    Section.Users -> role.canManageUsers
    Section.Config -> role.canEditStore
}

private val scanOptions get() = ScanOptions().setPrompt("Apunta al código de barras").setBeepEnabled(true)
    .setOrientationLocked(false).setCaptureActivity(ScanActivity::class.java)

/** La tienda completa en el teléfono, sin PC. [onUsePc]: pasar a usarlo como extensión de la PC. */
@Composable
fun LocalApp(onUsePc: () -> Unit) {
    val context = LocalContext.current
    val store = remember { Store(context.applicationContext) }
    remember { applyNamedTheme(store.setting("theme", "Verde")) } // el de esta tienda, no el de la PC; antes del primer dibujo
    var userId by rememberSaveable { mutableStateOf(0L) }
    var refresh by remember { mutableIntStateOf(0) } // sube al crear el primer admin para releer
    val user = remember(userId, refresh) { store.users().firstOrNull { it.id == userId && it.active } }
    var section by rememberSaveable { mutableStateOf(Section.Sell) }

    Column(Modifier.fillMaxSize().background(PosBackground).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        when {
            remember(refresh) { !store.hasUsers() } -> {
                TopBar("Nueva tienda", null) {}
                FirstAdminScreen(store, onUsePc) { refresh++ }
            }
            user == null -> {
                TopBar(store.setting("store_name", "Mi tienda"), null) {}
                LocalLoginScreen(store, onUsePc) { userId = it.id; section = Section.Sell }
            }
            else -> {
                TopBar(section.label, "Salir") { userId = 0 }
                Box(Modifier.weight(1f)) {
                    when (section) {
                        Section.Sell -> SellScreen(store, user)
                        Section.Cut -> CutScreen(store, user)
                        Section.Products -> ProductsScreen(store)
                        Section.Users -> UsersScreen(store, user)
                        Section.Config -> StoreConfigScreen(store, onUsePc)
                    }
                }
                Row(Modifier.fillMaxWidth().background(PosSurface).navigationBarsPadding().padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Section.entries.filter { it.allowed(user.role) }.forEach { s ->
                        val pad = PaddingValues(horizontal = 2.dp, vertical = 8.dp)
                        if (s == section) Button(onClick = {}, Modifier.weight(1f), contentPadding = pad, shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text(s.label, fontSize = 12.sp, maxLines = 1) }
                        else OutlinedButton(onClick = { section = s }, Modifier.weight(1f), contentPadding = pad,
                            shape = RoundedCornerShape(6.dp)) { Text(s.label, fontSize = 12.sp, maxLines = 1) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, label: String, keyboard: KeyboardType = KeyboardType.Text,
                  password: Boolean = false, modifier: Modifier = Modifier.fillMaxWidth()) {
    OutlinedTextField(value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        shape = RoundedCornerShape(6.dp), keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        modifier = modifier)
}

@Composable
private fun BigButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, shape = RoundedCornerShape(6.dp),
        colors = ButtonDefaults.buttonColors(containerColor = PosGreen), modifier = Modifier.fillMaxWidth().height(52.dp)) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Switchline(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

/** Primera vez: quien instala crea la cuenta de administrador (sin contraseña de fábrica). */
@Composable
private fun FirstAdminScreen(store: Store, onUsePc: () -> Unit, onCreated: () -> Unit) {
    var storeName by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("admin") }
    var pass by remember { mutableStateOf("") }
    var pass2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Tienda en este teléfono", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                Text("Los datos se guardan solo aquí; no se comparten con la PC. Crea la cuenta del administrador.",
                    color = PosMuted, fontSize = 14.sp)
                Field(storeName, { storeName = it }, "Nombre de la tienda")
                Field(fullName, { fullName = it }, "Tu nombre")
                Field(username, { username = it }, "Usuario")
                Field(pass, { pass = it }, "Contraseña (mínimo 6)", KeyboardType.Password, true)
                Field(pass2, { pass2 = it }, "Repite la contraseña", KeyboardType.Password, true)
                error?.let { Text(it, color = PosError, fontSize = 13.sp) }
            }
        }
        BigButton("Crear tienda", storeName.isNotBlank() && fullName.isNotBlank() && username.isNotBlank() && pass.length >= 6) {
            if (pass != pass2) { error = "Las contraseñas no coinciden"; return@BigButton }
            error = store.saveUser(0, username, fullName, Role.Admin, true, pass)
            if (error == null) { store.setSetting("store_name", storeName.trim()); onCreated() }
        }
        ModeSwitchCard("Usar con PC", "Como extensión del POS de escritorio: escanear, inventario, fotos y etiquetas", onUsePc)
    }
}

@Composable
private fun LocalLoginScreen(store: Store, onUsePc: () -> Unit, onLoggedIn: (LocalUser) -> Unit) {
    var username by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var failures by remember { mutableIntStateOf(0) }
    var lockedUntil by remember { mutableStateOf(0L) }
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Iniciar sesión", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                Field(username, { username = it; error = null }, "Usuario")
                Field(pass, { pass = it; error = null }, "Contraseña", KeyboardType.Password, true)
                error?.let { Text(it, color = PosError, fontSize = 13.sp) }
            }
        }
        BigButton("Entrar", username.isNotBlank() && pass.isNotEmpty()) {
            // Como en el POS: tras 5 fallos seguidos, 30 s sin intentos.
            if (System.currentTimeMillis() < lockedUntil) { error = "Demasiados intentos: espera 30 segundos"; return@BigButton }
            val u = store.login(username, pass)
            if (u != null) { failures = 0; onLoggedIn(u); return@BigButton }
            pass = ""
            if (++failures >= 5) { failures = 0; lockedUntil = System.currentTimeMillis() + 30_000 }
            error = "Usuario o contraseña incorrectos"
        }
        ModeSwitchCard("Usar con PC", "Como extensión del POS de escritorio: escanear, inventario, fotos y etiquetas", onUsePc)
    }
}

// ---------------------------------------------------------------- Vender

@Composable
private fun SellScreen(store: Store, user: LocalUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val beeper = remember { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80) }
    var cart by remember { mutableStateOf(listOf<CartLine>()) }
    var query by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<Toast?>(null) }
    var weighing by remember { mutableStateOf<LocalProduct?>(null) } // producto por kilo esperando su peso
    var editing by remember { mutableStateOf<Int?>(null) }           // renglón del ticket abierto
    var paying by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf<Ticket?>(null) }            // venta guardada, para imprimir
    var category by remember { mutableStateOf("") } // "" = todos
    var searching by remember { mutableStateOf(false) }
    var showTicket by remember { mutableStateOf(false) }
    val categories = remember { store.categories() }
    val products = remember(query, category) { store.products(query, onlyActive = true).filter { category.isEmpty() || it.category.equals(category, true) } }
    val inCart = cart.groupBy { it.productId }.mapValues { (_, l) -> l.sumOf { if (it.byWeight) 1.0 else it.qty } }

    fun add(p: LocalProduct) {
        if (p.byWeight) { weighing = p; return }
        cart = addToCart(cart, CartLine(p.id, p.title, p.priceCents, false, 1.0))
        message = null
    }
    val scanner = rememberLauncherForActivityResult(ScanContract()) { r ->
        val code = r.contents ?: return@rememberLauncherForActivityResult
        val p = store.productByBarcode(code)?.takeIf { it.active }
        if (p == null) { message = Toast("No existe un producto con el código $code", true); beeper.startTone(ToneGenerator.TONE_PROP_NACK, 150) }
        else add(p)
    }

    weighing?.let { p ->
        QuantityDialog("${p.title} · ${Money.format(p.priceCents)}/kg", "1", true, onDismiss = { weighing = null }) { q ->
            cart = cart + CartLine(p.id, p.title, p.priceCents, true, q)
            weighing = null
        }
    }
    editing?.let { i ->
        val line = cart[i]
        QuantityDialog(line.title, formatQty(line.qty), line.byWeight, onDismiss = { editing = null },
            onRemove = { cart = cart.filterIndexed { j, _ -> j != i }; editing = null }) { q ->
            cart = cart.toMutableList().also { it[i] = line.copy(qty = q) }
            editing = null
        }
    }
    if (paying) PayDialog(cartTotal(cart), onDismiss = { paying = false }) { received ->
        val saleId = store.sell(user, cart, received)
        done = Ticket(store.setting("store_name", "Mi tienda"), saleId,
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date()), user.fullName, cart, received)
        cart = emptyList()
        paying = false
    }
    done?.let { t ->
        var printing by remember { mutableStateOf(false) }
        var printError by remember { mutableStateOf<String?>(null) }
        val printer = store.setting("printer")
        AlertDialog(
            onDismissRequest = { done = null },
            title = { Text("Venta ${t.saleId} guardada") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Total: ${Money.format(t.totalCents)}")
                    Text("Cambio: ${Money.format(t.changeCents)}", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                    printError?.let { Text(it, color = PosError, fontSize = 13.sp) }
                }
            },
            confirmButton = { TextButton(onClick = { done = null }) { Text("Listo") } },
            dismissButton = {
                if (printer.isNotEmpty()) TextButton(enabled = !printing, onClick = {
                    printing = true
                    scope.launch {
                        val width = store.setting("paper", "32").toInt()
                        printError = Printer.print(context, printer, Receipt.escPos(t, width))
                        printing = false
                        if (printError == null) done = null
                    }
                }) { Text(if (printing) "Imprimiendo…" else "Imprimir ticket") }
            },
        )
    }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().imePadding()) {
        // Arriba lo que más se toca: ver el ticket y cobrar, grandes.
        Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val count = cart.sumOf { if (it.byWeight) 1 else it.qty.toInt() }
            OutlinedButton(onClick = { showTicket = !showTicket }, Modifier.weight(1f).height(64.dp), shape = RoundedCornerShape(8.dp)) {
                Text(if (showTicket) "Ver productos" else "Ticket ($count)", fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
            Button(onClick = { paying = true }, enabled = cart.isNotEmpty(), modifier = Modifier.weight(1.4f).height(64.dp),
                shape = RoundedCornerShape(8.dp), colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("COBRAR", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(Money.format(cartTotal(cart)), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (showTicket) {
            Panel(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp)) {
                Column {
                    if (cart.isEmpty()) Text("Toca un producto o escanéalo para agregarlo.", color = PosMuted, modifier = Modifier.padding(12.dp))
                    else Text("Toca un renglón para cambiar la cantidad o quitarlo.", color = PosMuted, fontSize = 13.sp, modifier = Modifier.padding(12.dp))
                    LazyColumn {
                        items(cart.size) { i ->
                            val l = cart[i]
                            Row(Modifier.fillMaxWidth().clickable { editing = i }.padding(horizontal = 12.dp, vertical = 12.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(l.title, fontWeight = FontWeight.Bold)
                                    Text("${formatQty(l.qty)} ${l.unit} × ${Money.format(l.priceCents)}", color = PosMuted, fontSize = 13.sp)
                                }
                                Text(Money.format(l.totalCents), fontWeight = FontWeight.Bold)
                            }
                            HorizontalDivider(color = PosBorder)
                        }
                    }
                }
            }
        } else {
            // Filtro de categoría, escanear y buscar en una sola fila.
            Row(Modifier.fillMaxWidth().background(PosSurface).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (searching) {
                    Field(query, { query = it; message = null }, "Nombre o código", modifier = Modifier.weight(1f).padding(vertical = 6.dp))
                    TextButton(onClick = { query = ""; searching = false }) { Text("Cerrar") }
                } else {
                    var open by remember { mutableStateOf(false) }
                    Box(Modifier.weight(1f)) {
                        TextButton(onClick = { open = true }, Modifier.fillMaxWidth()) {
                            Text((category.ifEmpty { "Todos los productos" }) + "  ▾", Modifier.weight(1f), color = PosText, fontSize = 16.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        DropdownMenu(open, onDismissRequest = { open = false }) {
                            (listOf("") + categories).forEach { c ->
                                DropdownMenuItem(text = { Text(c.ifEmpty { "Todos los productos" }) }, onClick = { category = c; open = false })
                            }
                        }
                    }
                    TextButton(onClick = { scanner.launch(scanOptions) }) { Text("Escanear", fontWeight = FontWeight.Bold) }
                    TextButton(onClick = { searching = true }) { Text("Buscar", fontWeight = FontWeight.Bold) }
                }
            }
            HorizontalDivider(color = PosBorder)
            if (products.isEmpty()) Text(if (query.isBlank() && category.isEmpty()) "Todavía no hay productos: agrégalos en Productos." else "No hay productos con ese filtro.",
                color = PosMuted, modifier = Modifier.padding(16.dp))
            LazyVerticalGrid(GridCells.Adaptive(108.dp), Modifier.weight(1f), contentPadding = PaddingValues(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(products, key = { it.id }) { p ->
                    ProductTile(store, p, inCart[p.id]) { add(p) } // la búsqueda se queda: se pueden agregar varios
                }
            }
        }
    }
    ToastHost(message, onGone = { message = null }, modifier = Modifier.align(Alignment.TopCenter))
    }
}

/** Mosaico de la cuadrícula de Vender: foto completa con el nombre y precio encima; sin foto, color fijo por nombre. */
@Composable
private fun ProductTile(store: Store, p: LocalProduct, inCart: Double?, onClick: () -> Unit) {
    val photo = remember(p.id, p.hasImage) {
        if (!p.hasImage) null else store.image(p.id)?.let { b -> runCatching { BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap() }.getOrNull() }
    }
    val tints = listOf(0xFF5C6BC0, 0xFF26A69A, 0xFFEF6C00, 0xFF8D6E63, 0xFFAB47BC, 0xFF42A5F5, 0xFF7CB342, 0xFFEC407A)
    Box(Modifier.aspectRatio(1f).clip(RoundedCornerShape(8.dp)).background(Color(tints[Math.floorMod(p.title.hashCode(), tints.size)]))
        .clickable(onClick = onClick).semantics { contentDescription = "${p.title}, ${Money.format(p.priceCents)}" }) {
        if (photo != null) Image(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(p.title, color = Color.White, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, lineHeight = 16.sp)
            Text(Money.format(p.priceCents) + if (p.byWeight) "/kg" else "", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
        }
        // Cuántos van en el ticket: cada toque se nota al momento.
        if (inCart != null) Text(formatQty(inCart), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).background(PosGreen, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp))
    }
}

@Composable
private fun QuantityDialog(title: String, initial: String, byWeight: Boolean, onDismiss: () -> Unit,
                           onRemove: (() -> Unit)? = null, onConfirm: (Double) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val q = parseQuantity(text, byWeight)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Field(text, { text = it }, if (byWeight) "Kilos (ej. 0.250)" else "Piezas", KeyboardType.Decimal) },
        confirmButton = { Button(onClick = { onConfirm(q!!) }, enabled = q != null,
            colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text("Aceptar") } },
        dismissButton = {
            Row {
                onRemove?.let { TextButton(onClick = it) { Text("Quitar", color = PosError) } }
                TextButton(onClick = onDismiss) { Text("Cancelar") }
            }
        },
    )
}

@Composable
private fun PayDialog(totalCents: Long, onDismiss: () -> Unit, onPaid: (receivedCents: Long) -> Unit) {
    var text by remember { mutableStateOf("") }
    val received = Money.parse(text)
    val enough = received != null && received >= totalCents
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cobrar ${Money.format(totalCents)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(text, { text = it }, "Efectivo recibido", KeyboardType.Decimal)
                TextButton(onClick = { text = Money.format(totalCents).removePrefix("$") }) { Text("Pago exacto") }
                if (enough) Text("Cambio: ${Money.format(received!! - totalCents)}", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                else if (received != null) Text("Falta ${Money.format(totalCents - received)}", color = PosError)
            }
        },
        confirmButton = { Button(onClick = { onPaid(received!!) }, enabled = enough,
            colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text("Cobrar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

// ---------------------------------------------------------------- Corte de caja

@Composable
private fun CutScreen(store: Store, user: LocalUser) {
    var refresh by remember { mutableIntStateOf(0) }
    val summary = remember(refresh) { store.pendingCut() }
    val history = remember(refresh) { store.cuts() }
    var counted by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    val countedCents = Money.parse(counted)
    Column(Modifier.fillMaxSize().imePadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Desde el último corte", fontWeight = FontWeight.Bold, color = PosGreenDark)
                Text("${summary.salesCount} ventas · esperado en caja: ${Money.format(summary.expectedCents)}", fontSize = 18.sp)
                Field(counted, { counted = it; result = null }, "Efectivo contado", KeyboardType.Decimal)
                result?.let { Text(it, fontWeight = FontWeight.Bold) }
            }
        }
        BigButton("Hacer corte", countedCents != null && summary.salesCount > 0) {
            store.doCut(user, summary, countedCents!!)
            val diff = countedCents - summary.expectedCents
            result = when {
                diff == 0L -> "Cuadra exacto."
                diff > 0 -> "Sobran ${Money.format(diff)}."
                else -> "Faltan ${Money.format(-diff)}."
            }
            counted = ""
            refresh++
        }
        Text("Cortes anteriores", fontWeight = FontWeight.Bold)
        Panel(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn {
                items(history) { c ->
                    val diff = c.countedCents - c.expectedCents
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text("${c.date} · ${c.userName}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("${c.salesCount} ventas · esperado ${Money.format(c.expectedCents)} · contado ${Money.format(c.countedCents)}" +
                            if (diff != 0L) " · diferencia ${Money.format(diff)}" else "",
                            fontSize = 13.sp, color = if (diff == 0L) PosMuted else PosError)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Productos

@Composable
private fun ProductsScreen(store: Store) {
    var query by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<LocalProduct?>(null) }
    val list = remember(query, refresh) { store.products(query) }
    editing?.let { p ->
        BackHandler { editing = null }
        ProductEditor(store, p, onClose = { editing = null; refresh++ })
        return
    }
    Column(Modifier.fillMaxSize().imePadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Field(query, { query = it }, "Buscar", modifier = Modifier.weight(1f))
            Button(onClick = { editing = LocalProduct() }, shape = RoundedCornerShape(6.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text("+ Nuevo") }
        }
        Panel(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn {
                items(list) { p ->
                    Row(Modifier.fillMaxWidth().clickable { editing = p }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Thumb(remember(p.id, refresh) { if (p.hasImage) store.image(p.id) else null })
                        Column(Modifier.weight(1f)) {
                            Text(p.title + if (!p.active) " (inactivo)" else "", fontWeight = FontWeight.Bold,
                                color = if (p.active) Color.Unspecified else PosMuted)
                            Text(listOf(p.barcode, p.category).filter { it.isNotEmpty() }.joinToString(" · "), color = PosMuted, fontSize = 13.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(Money.format(p.priceCents) + if (p.byWeight) "/kg" else "")
                            if (p.trackStock) Text("${formatQty(p.stock)} ${if (p.byWeight) "kg" else "pzs"}", color = PosMuted, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

/** Foto del producto a 400 px, como la guarda el POS de escritorio. */
private fun productPhoto(file: File): ByteArray? = runCatching {
    val big = shrinkPhoto(file)
    val bmp = BitmapFactory.decodeByteArray(big, 0, big.size)
    val scale = 400f / maxOf(bmp.width, bmp.height)
    val small = if (scale >= 1f) bmp else Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true)
    ByteArrayOutputStream().also { small.compress(Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray()
}.getOrNull()

@Composable
private fun ProductEditor(store: Store, initial: LocalProduct, onClose: () -> Unit) {
    val context = LocalContext.current
    var barcode by remember { mutableStateOf(initial.barcode) }
    var title by remember { mutableStateOf(initial.title) }
    var category by remember { mutableStateOf(initial.category) }
    var price by remember { mutableStateOf(if (initial.id == 0L) "" else Money.format(initial.priceCents).removePrefix("$")) }
    var byWeight by remember { mutableStateOf(initial.byWeight) }
    var stock by remember { mutableStateOf(if (initial.id == 0L) "0" else formatQty(initial.stock)) }
    var trackStock by remember { mutableStateOf(initial.trackStock) }
    var active by remember { mutableStateOf(initial.active) }
    var newImage by remember { mutableStateOf<ByteArray?>(null) }
    val shownImage = newImage ?: remember { if (initial.hasImage) store.image(initial.id) else null }
    var error by remember { mutableStateOf<String?>(null) }
    val categories = remember { store.categories() }

    val scanner = rememberLauncherForActivityResult(ScanContract()) { r -> r.contents?.let { barcode = it } }
    val photoFile = remember { File(context.cacheDir, "fotos/local.jpg").apply { parentFile?.mkdirs() } }
    val photoUri = remember { FileProvider.getUriForFile(context, "${context.packageName}.fotos", photoFile) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        if (saved) newImage = productPhoto(photoFile) ?: run { error = "No se pudo leer la foto"; null }
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) camera.launch(photoUri) else error = "Sin permiso de cámara"
    }

    val priceCents = Money.parse(price)
    val stockValue = stock.replace(',', '.').toDoubleOrNull()
    val valid = barcode.isNotBlank() && title.isNotBlank() && priceCents != null && stockValue != null

    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if (initial.id == 0L) "Nuevo producto" else "Editar producto", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Field(barcode, { barcode = it.trim() }, "Código de barras", modifier = Modifier.weight(1f))
            OutlinedButton(onClick = { scanner.launch(scanOptions) }, shape = RoundedCornerShape(6.dp)) { Text("Escanear") }
        }
        Field(title, { title = it }, "Nombre")
        // Categoría como en el POS: una existente o una nueva.
        Field(category, { category = it }, "Categoría (opcional)")
        if (categories.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            categories.forEach { c -> OutlinedButton(onClick = { category = c }, shape = RoundedCornerShape(16.dp)) { Text(c, fontSize = 13.sp) } }
        }
        Switchline("Se vende por peso (kg)", byWeight) { byWeight = it }
        Field(price, { price = it }, if (byWeight) "Precio por kilo" else "Precio", KeyboardType.Decimal)
        Switchline("Llevar existencias", trackStock) { trackStock = it }
        if (trackStock) Field(stock, { stock = it }, if (byWeight) "Existencias (kg)" else "Existencias (piezas)", KeyboardType.Decimal)
        Switchline("Activo (se puede vender)", active) { active = it }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            shownImage?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }?.let {
                Image(it.asImageBitmap(), contentDescription = "Foto de $title", modifier = Modifier.size(96.dp))
            }
            OutlinedButton(onClick = {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) camera.launch(photoUri)
                else cameraPermission.launch(Manifest.permission.CAMERA)
            }, shape = RoundedCornerShape(6.dp)) { Text(if (shownImage == null) "Tomar foto" else "Cambiar foto") }
        }
        error?.let { Text(it, color = PosError, fontSize = 13.sp) }
        // Etiqueta con lo que hay en pantalla, aunque aún no se guarde.
        LabelPrintRow(store, title, priceCents?.let { Money.format(it) + if (byWeight) "/kg" else "" } ?: "", barcode, enabled = valid)
        BigButton("Guardar", valid) {
            error = store.saveProduct(initial.copy(barcode = barcode, title = title, category = category, priceCents = priceCents!!,
                byWeight = byWeight, stock = stockValue!!, trackStock = trackStock, active = active), newImage)
            if (error == null) onClose()
        }
        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Cancelar") }
    }
}

// ---------------------------------------------------------------- Usuarios

@Composable
private fun UsersScreen(store: Store, me: LocalUser) {
    var refresh by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<LocalUser?>(null) }
    var creating by remember { mutableStateOf(false) }
    val list = remember(refresh) { store.users() }
    if (editing != null || creating) {
        BackHandler { editing = null; creating = false }
        UserEditor(store, me, editing, onClose = { editing = null; creating = false; refresh++ })
        return
    }
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BigButton("+ Nuevo usuario") { creating = true }
        Panel(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn {
                items(list) { u ->
                    // Solo se abre a quien este rol puede manejar (el admin a todos, el gerente a vendedores).
                    val editable = u.id == me.id || me.role.canManage(u.role)
                    Row(Modifier.fillMaxWidth().clickable(enabled = editable) { editing = u }.padding(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(u.fullName + if (u.id == me.id) " (tú)" else "", fontWeight = FontWeight.Bold,
                                color = if (u.active) Color.Unspecified else PosMuted)
                            Text("${u.username} · ${u.role.label}" + if (!u.active) " · inactivo" else "", color = PosMuted, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserEditor(store: Store, me: LocalUser, initial: LocalUser?, onClose: () -> Unit) {
    val self = initial?.id == me.id
    var username by remember { mutableStateOf(initial?.username ?: "") }
    var fullName by remember { mutableStateOf(initial?.fullName ?: "") }
    var role by remember { mutableStateOf(initial?.role ?: Role.Vendedor) }
    var active by remember { mutableStateOf(initial?.active ?: true) }
    var pass by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val passOk = if (initial == null) pass.length >= 6 else pass.isEmpty() || pass.length >= 6

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("¿Borrar a ${initial!!.fullName}?") },
        text = { Text("Solo se puede si no tiene ventas ni cortes.") },
        confirmButton = { TextButton(onClick = {
            confirmDelete = false
            error = store.deleteUser(initial!!.id)
            if (error == null) onClose()
        }) { Text("Borrar", color = PosError) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
    )

    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if (initial == null) "Nuevo usuario" else "Editar usuario", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
        Field(username, { username = it }, "Usuario")
        Field(fullName, { fullName = it }, "Nombre completo")
        // Nadie cambia su propio rol ni se desactiva: evita quedarse sin administrador.
        if (!self) {
            Text("Rol", color = PosMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                me.role.assignable.forEach { r ->
                    if (r == role) Button(onClick = {}, shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text(r.label, fontSize = 13.sp) }
                    else OutlinedButton(onClick = { role = r }, shape = RoundedCornerShape(6.dp)) { Text(r.label, fontSize = 13.sp) }
                }
            }
            Switchline("Activo (puede iniciar sesión)", active) { active = it }
        }
        Field(pass, { pass = it }, if (initial == null) "Contraseña (mínimo 6)" else "Nueva contraseña (vacía = no cambiar)",
            KeyboardType.Password, true)
        error?.let { Text(it, color = PosError, fontSize = 13.sp) }
        BigButton("Guardar", username.isNotBlank() && fullName.isNotBlank() && passOk) {
            error = store.saveUser(initial?.id ?: 0, username, fullName, role, active, pass)
            if (error == null) onClose()
        }
        if (initial != null && !self) TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Borrar usuario", color = PosError)
        }
        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Cancelar") }
    }
}

// ---------------------------------------------------------------- Tienda: nombre e impresora (solo admin)

@Composable
private fun StoreConfigScreen(store: Store, onUsePc: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(store.setting("store_name", "Mi tienda")) }
    var status by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Tienda", fontWeight = FontWeight.Bold, color = PosGreenDark)
                Field(name, { name = it }, "Nombre (sale en el ticket)")
                Button(onClick = { store.setSetting("store_name", name.trim()); status = "Guardado" }, enabled = name.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = PosGreen), shape = RoundedCornerShape(6.dp)) { Text("Guardar nombre") }
            }
        }
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Tema", fontWeight = FontWeight.Bold, color = PosGreenDark)
                var theme by remember { mutableStateOf(store.setting("theme", "Verde")) }
                PosThemes.forEach { (label, accent, dark) ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                        .clickable { theme = label; store.setSetting("theme", label); applyNamedTheme(label) }
                        .background(if (theme == label) PosGreenLight else Color.Transparent).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(28.dp).background(if (dark) Color(0xFF1D2320) else Color.White, CircleShape)
                            .border(6.dp, accent, CircleShape))
                        Text(label, Modifier.weight(1f), fontWeight = if (theme == label) FontWeight.Bold else FontWeight.Normal)
                        if (theme == label) Text("✓", color = PosGreenDark, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        PrinterSettings(store)
        status?.let { Text(it, color = PosMuted) }
        ModeSwitchCard("Usar con PC", "Como extensión del POS de escritorio. Los datos de aquí se conservan.", onUsePc)
        // Escondido: 7 toques en la versión crean productos de prueba (para enseñar la app o probar la impresora).
        var taps by remember { mutableIntStateOf(0) }
        var askDemo by remember { mutableStateOf(false) }
        Text("OpenPOS móvil", color = PosMuted, fontSize = 12.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clickable(interactionSource = null, indication = null) { if (++taps >= 7) { taps = 0; askDemo = true } }
                .padding(8.dp))
        if (askDemo) AlertDialog(
            onDismissRequest = { askDemo = false },
            title = { Text("Productos de prueba") },
            text = { Text("Se agregan ${DemoProducts.size} productos de ejemplo (códigos que empiezan con 99). Los que ya existan no se tocan.") },
            confirmButton = { TextButton(onClick = { status = "Se agregaron ${store.addDemoProducts()} productos de prueba"; askDemo = false }) { Text("Agregar") } },
            dismissButton = { TextButton(onClick = { askDemo = false }) { Text("Cancelar") } },
        )
    }
}

/** Impresora Bluetooth y ancho de papel; se guarda en este teléfono y la usan ticket y etiquetas en los dos modos. */
@Composable
internal fun PrinterSettings(store: Store) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var printer by remember { mutableStateOf(store.setting("printer")) }
    var paper by remember { mutableStateOf(store.setting("paper", "32")) }
    var hasPermission by remember { mutableStateOf(Printer.hasPermission(context)) }
    val paired = remember(hasPermission) { Printer.paired(context) }
    var status by remember { mutableStateOf<String?>(null) }
    val askBluetooth = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasPermission = it }
    Panel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Impresora Bluetooth", fontWeight = FontWeight.Bold, color = PosGreenDark)
            Text("Empareja la impresora en Ajustes → Bluetooth del teléfono y elígela aquí.", color = PosMuted, fontSize = 13.sp)
            if (!hasPermission) OutlinedButton(onClick = { Printer.permission?.let { askBluetooth.launch(it) } }) { Text("Permitir Bluetooth") }
            else if (paired.isEmpty()) Text("No hay dispositivos emparejados (o el Bluetooth está apagado).", color = PosError, fontSize = 13.sp)
            paired.forEach { (label, address) ->
                Row(Modifier.fillMaxWidth().clickable { printer = address; store.setSetting("printer", address) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(if (address == printer) "●" else "○", color = PosGreen, fontSize = 18.sp)
                    Text("  $label", Modifier.weight(1f))
                }
            }
            Text("Ancho del papel", color = PosMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("32" to "58 mm", "48" to "80 mm").forEach { (w, label) ->
                    if (w == paper) Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = PosGreen),
                        shape = RoundedCornerShape(6.dp)) { Text(label) }
                    else OutlinedButton(onClick = { paper = w; store.setSetting("paper", w) }, shape = RoundedCornerShape(6.dp)) { Text(label) }
                }
            }
            OutlinedButton(enabled = printer.isNotEmpty(), onClick = {
                status = "Imprimiendo…"
                scope.launch {
                    val test = Ticket(store.setting("store_name", "Mi tienda"), 0, "Prueba", "-", listOf(CartLine(0, "Prueba de impresión", 100, false, 1.0)), 100)
                    status = Printer.print(context, printer, Receipt.escPos(test, paper.toInt())) ?: "Impresión enviada"
                }
            }) { Text("Imprimir prueba") }
        }
    }
    status?.let { Text(it, color = PosMuted) }
}

/** Botón "Imprimir etiqueta" con número de copias; avisa si falta elegir impresora. */
@Composable
internal fun LabelPrintRow(store: Store, title: String, price: String, barcode: String, enabled: Boolean = true) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val printer = remember { store.setting("printer") }
    var copies by remember { mutableStateOf("1") }
    var status by remember { mutableStateOf<String?>(null) }
    if (printer.isEmpty()) {
        Text("Para imprimir etiquetas, elige una impresora Bluetooth en Configuración.", color = PosMuted, fontSize = 13.sp)
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Field(copies, { copies = it.filter(Char::isDigit).take(2) }, "Copias", KeyboardType.Number, modifier = Modifier.width(96.dp))
        OutlinedButton(enabled = enabled && barcode.isNotBlank() && (copies.toIntOrNull() ?: 0) > 0, shape = RoundedCornerShape(6.dp),
            modifier = Modifier.weight(1f), onClick = {
                status = "Imprimiendo…"
                scope.launch {
                    val width = store.setting("paper", "32").toInt()
                    status = Printer.print(context, printer, Label.escPos(title, price, barcode, width, copies.toInt()))
                        ?: "Etiqueta enviada a la impresora"
                }
            }) { Text("Imprimir etiqueta") }
    }
    status?.let { Text(it, color = PosMuted, fontSize = 13.sp) }
}
