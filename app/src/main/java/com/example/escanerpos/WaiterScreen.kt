package com.example.escanerpos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.layout.height
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.MutableState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.escanerpos.ui.theme.PosText
import com.example.escanerpos.ui.theme.PosPending
import com.example.escanerpos.ui.theme.PosBorder
import com.example.escanerpos.ui.theme.PosSurface
import com.example.escanerpos.ui.theme.PosError
import com.example.escanerpos.ui.theme.PosGreen
import com.example.escanerpos.ui.theme.PosMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** Mesa como la manda el POS en /mesas. [joinedTo] >= 0: está juntada y su cuenta es la de esa mesa. */
internal data class WaiterTable(val id: Int, val name: String, val seats: Int, val status: String, val waiter: String,
                                val guests: Int, val total: Double, val mine: Boolean, val joinedTo: Int = -1,
                                val joinedToName: String = "", val requests: Int = 0,
                                val waiting: Boolean = false, // libre, con un cliente que ya armó su pedido
                                val requestsVersion: Int = 0, // cambia si el cliente quita algo de una preorden
                                val pendingTotal: Double = 0.0) // preórdenes sin confirmar: se muestran, aún no se cobran

/** Lo que pidió el cliente desde el menú web: preorden (se confirma con él), complementos o retirar platos. */
internal data class CustomerRequest(val id: Int, val kind: String, val text: String, val lines: List<RequestLine> = emptyList())

/** Renglón de una preorden: [code] sirve para mostrar la foto de la carta. */
internal data class RequestLine(val code: String, val title: String, val qty: Int, val price: Double, val note: String)

/** Platillo de la carta (/menu). */
/** Alto de cada renglón de la carta en vertical: todos iguales, con nombre de hasta 2 líneas. */
private val ProductRowHeight = 76.dp

internal data class MenuItem(val code: String, val title: String, val price: Double, val category: String, val thumb: ByteArray?)

/** Línea del pedido que todavía no se manda a cocina. */
internal data class DraftLine(val code: String, val title: String, val qty: Int = 1, val note: String = "")

internal fun parseTables(json: String): List<WaiterTable> = JSONArray(json).let { a ->
    (0 until a.length()).map { i -> a.getJSONObject(i).let { o ->
        WaiterTable(o.getInt("id"), o.getString("name"), o.getInt("seats"), o.getString("status"), o.optString("waiter"),
            o.optInt("guests"), o.optDouble("total", 0.0), o.optBoolean("mine"), o.optInt("joinedTo", -1),
            o.optString("joinedToName"), o.optInt("requests"), o.optBoolean("waiting"), o.optInt("requestsVersion"),
            o.optDouble("pendingTotal", 0.0)) } }
}

/** Renglón de "ya en cocina", igual venga del POS o se muestre antes de que el POS conteste. */
internal fun sentLine(qty: Long, title: String, price: Double, note: String) =
    "$qty × $title  ${money(qty * price)}" + if (note.isNotEmpty()) "\n   $note" else ""

internal fun parseRequests(json: JSONObject): List<CustomerRequest> = json.optJSONArray("requests")?.let { a ->
    (0 until a.length()).map { i -> a.getJSONObject(i).let { o ->
        val lines = o.optJSONArray("lines")
        val text = when (o.getString("kind")) {
            "preorden" -> "Preorden del cliente"
            "platos" -> "Retirar platos vacíos"
            else -> "Complementos" + o.optString("note").let { if (it.isEmpty()) "" else ": $it" }
        }
        val parsed = (0 until (lines?.length() ?: 0)).map { j -> lines!!.getJSONObject(j).let {
            RequestLine(it.optString("code"), it.getString("title"), it.getDouble("qty").toInt(), it.optDouble("price", 0.0), it.optString("note")) } }
        CustomerRequest(o.getInt("id"), o.getString("kind"), text, parsed) } }
}.orEmpty()

/** Cuerpo de POST /mesa/pedido. */
internal fun orderJson(lines: List<DraftLine>): String = JSONArray(lines.map {
    JSONObject().put("code", it.code).put("qty", it.qty).put("note", it.note)
}).toString()

/** Suma uno del platillo al pedido: misma línea si ya está sin nota, hasta 99. */
internal fun addOne(draft: List<DraftLine>, item: MenuItem): List<DraftLine> {
    val i = draft.indexOfFirst { it.code == item.code && it.note.isEmpty() }
    return if (i < 0) draft + DraftLine(item.code, item.title)
    else draft.toMutableList().also { it[i] = it[i].copy(qty = minOf(99, it[i].qty + 1)) }
}

/** − / + del pedido: redondos, grandes para el pulgar y con color (rojo quita, verde agrega). */
@Composable
private fun Stepper(symbol: String, description: String, color: Color, onClick: () -> Unit) {
    Button(onClick = onClick, shape = CircleShape, contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
        modifier = Modifier.size(44.dp).semantics { contentDescription = description }) {
        Text(symbol, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    }
}

private fun money(v: Double) = "$" + "%.2f".format(Locale.US, v)

// Mismos colores que el plano de mesas del POS; el estado también va escrito.
private val Yellow = Color(0xFFF9A825)
private val Blue = Color(0xFF1E88E5)
private fun statusColor(t: WaiterTable) = when {
    t.waiting -> Blue
    t.requests > 0 && t.joinedTo < 0 -> Yellow
    else -> statusColor(t.status)
}
private fun statusColor(status: String) = when (status) {
    "cuenta" -> Color(0xFF43A047) // verde fijo, como en Mesas del POS: es un estado, no el tema
    "ocupada" -> PosError
    else -> Color(0xFF9E9E9E)
}
private fun statusText(status: String) = when (status) {
    "cuenta" -> "Pide la cuenta"
    "ocupada" -> "Ocupada"
    else -> "Libre"
}

/**
 * Modo restaurante: una sola pantalla. Arriba las mesas (tocar una cambia de mesa), en medio la carta o el ticket
 * de la mesa elegida, abajo enviar a cocina. Lo que no se ha enviado se guarda por mesa al cambiar de una a otra.
 */
@Composable
internal fun WaiterScreen(config: PosConfig, token: String, draftsState: MutableState<Map<Int, List<DraftLine>>>,
                          selectedState: MutableState<Int?>, onLoggedOut: () -> Unit) {
    val scope = rememberCoroutineScope()
    var toast by remember { mutableStateOf<Toast?>(null) }
    var tables by remember { mutableStateOf(listOf<WaiterTable>()) }
    var menu by remember { mutableStateOf(listOf<MenuItem>()) }
    var failures by remember { mutableStateOf(0) } // seguidas: una sola falla del wifi no cuenta como desconexión
    val offline = failures >= 3 // 3 consultas seguidas sin respuesta: un tropiezo del wifi no cuenta
    var refresh by remember { mutableIntStateOf(0) }
    var selectedId by selectedState // mesa elegida: vive en PcApp, como los pedidos sin enviar
    var showTicket by rememberSaveable { mutableStateOf(false) }
    var category by rememberSaveable { mutableStateOf("") }
    // Pedidos sin enviar, por mesa: viven en PcApp para no perderse al ir a Configuración y volver.
    var drafts by draftsState
    var sent by remember { mutableStateOf(listOf<String>()) } // lo que ya está en cocina, de la mesa elegida
    var requests by remember { mutableStateOf(listOf<CustomerRequest>()) }
    var askGuests by remember { mutableStateOf<WaiterTable?>(null) }
    var editNote by remember { mutableStateOf<Int?>(null) }
    var confirmRemove by remember { mutableStateOf<Pair<CustomerRequest, Int>?>(null) } // preorden y renglón por quitar
    var preorderNote by remember { mutableStateOf<Pair<CustomerRequest, Int>?>(null) }  // preorden y renglón cuya nota se edita
    var inFlight by remember { mutableStateOf(setOf<Int>()) } // preórdenes/avisos ya atendidos en pantalla, esperando al POS

    suspend fun call(path: String, params: Map<String, String> = emptyMap(), method: String = "GET", body: String? = null): PosReply {
        val reply = callPos(config, PosLink.url(config, path, mapOf("t" to token) + params), method, body?.toByteArray(),
            "application/json")
        failures = if (reply.status == 0) failures + 1 else 0
        if (reply.status == 401) onLoggedOut()
        return reply
    }
    fun report(reply: PosReply) { if (reply.status != 0) toast = Toast(reply.text, !reply.ok); refresh++ }

    LaunchedEffect(token) {
        val reply = call("/menu")
        if (reply.ok) runCatching {
            val a = JSONArray(reply.text)
            menu = (0 until a.length()).map { i -> a.getJSONObject(i).let { o ->
                MenuItem(o.getString("code"), o.getString("title"), o.getDouble("price"), o.optString("category"),
                    decodeThumb(o.optString("thumb"))) } }
        }
    }
    // Otros meseros y la recepción cambian mesas: se vuelve a leer cada pocos segundos.
    LaunchedEffect(token, refresh) {
        while (true) {
            val reply = call("/mesas")
            if (reply.ok) runCatching { tables = parseTables(reply.text) }
            delay(1000) // en la red local es una consulta chica; tras una acción propia se lee al momento (refresh)
        }
    }

    val table = tables.firstOrNull { it.id == selectedId }?.takeIf { it.status != "libre" }
    val draft = selectedId?.let { drafts[it] }.orEmpty()
    fun setDraft(lines: List<DraftLine>) { selectedId?.let { drafts = drafts + (it to lines) } }

    val thumbs = remember(menu) { menu.associate { it.code to it.thumb } } // foto de cada platillo por código
    var shownFor by remember { mutableStateOf<Int?>(null) } // mesa de la que son sent/requests
    LaunchedEffect(table?.id, table?.total, table?.requests, table?.requestsVersion, refresh) { // refresh: tras cada acción del mesero
        // Solo se vacía al cambiar de mesa; si es la misma, lo anterior se queda hasta que llegue lo nuevo (sin parpadeo).
        if (table?.id != shownFor) { sent = emptyList(); requests = emptyList(); shownFor = table?.id }
        val t = table ?: return@LaunchedEffect
        val reply = call("/mesa", mapOf("id" to t.id.toString()))
        if (reply.ok) runCatching {
            requests = parseRequests(JSONObject(reply.text)).filter { it.id !in inFlight } // la que se está mandando no reaparece
            val a = JSONObject(reply.text).getJSONArray("items")
            sent = (0 until a.length()).map { i -> a.getJSONObject(i).let { o ->
                sentLine(o.getDouble("qty").toLong(), o.getString("title"), o.getDouble("price"), o.optString("note")) } }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp).navigationBarsPadding().imePadding()) {
            // Mesas: tocar una la elige; una libre se abre con sus comensales; una juntada lleva a la que tiene la cuenta.
            LazyRow(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tables, key = { it.id }) { t ->
                    val selected = t.id == selectedId || (t.joinedTo >= 0 && t.joinedTo == selectedId)
                    val ink = if (t.requests > 0 && t.joinedTo < 0) Color(0xFF1F2A24) else Color.White // oscuro sobre amarillo
                    Column(Modifier.width(96.dp).background(statusColor(t), RoundedCornerShape(10.dp))
                        .then(if (selected) Modifier.border(3.dp, PosText, RoundedCornerShape(10.dp)) else Modifier)
                        .clickable {
                            when {
                                t.joinedTo >= 0 -> selectedId = t.joinedTo
                                t.status == "libre" -> askGuests = t
                                else -> { selectedId = t.id; if (t.requests > 0) showTicket = true }
                            }
                        }.padding(8.dp)) {
                        Text(t.name, color = ink, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(when {
                            t.joinedTo >= 0 -> "Con ${t.joinedToName}"
                            t.waiting -> "Espera mesero"
                            t.requests > 0 -> "Pide servicio"
                            t.status == "libre" -> "Libre · ${t.seats}"
                            else -> (if (t.mine) "Tuya · " else "") + money(t.total + t.pendingTotal)
                        }, color = ink, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (offline) Text("OpenPOS no responde en ${config.ip}. Se reintenta solo.", color = PosError, fontWeight = FontWeight.Bold)

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(table?.name ?: "Elige una mesa", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    if (table != null) Text("${statusText(table.status)} · ${table.waiter} · ${table.guests} comensales · ${money(table.total + table.pendingTotal)}" +
                        (if (table.pendingTotal > 0) " (${money(table.pendingTotal)} por confirmar)" else ""),
                        color = PosMuted, fontSize = 13.sp)
                }
            }

            Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(false to "Carta", true to "Ticket (${draft.sumOf { it.qty }})" + if (requests.isEmpty()) "" else " · ${requests.size} del cliente").forEach { (ticket, label) ->
                    if (showTicket == ticket) Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text(label) }
                    else OutlinedButton(onClick = { showTicket = ticket }) { Text(label) }
                }
            }

            Box(Modifier.weight(1f)) {
                if (!showTicket) Column {
                    val categories = menu.map { it.category }.filter { it.isNotEmpty() }.distinct()
                    if (categories.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("") + categories) { c ->
                            val padding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            if (c == category) Button(onClick = {}, contentPadding = padding) { Text(c.ifEmpty { "Todo" }) }
                            else OutlinedButton(onClick = { category = c }, contentPadding = padding) { Text(c.ifEmpty { "Todo" }) }
                        }
                    }
                    if (menu.isEmpty()) Text("La carta está vacía: agrega productos en el POS.", color = PosMuted, modifier = Modifier.padding(8.dp))
                    // Vertical: una sola columna de renglones iguales (alto fijo), fácil de recorrer con el pulgar.
                    // shortcut: en horizontal sigue la cuadrícula adaptable de antes; ajustarla cuando se revise esa vista.
                    val portrait = LocalConfiguration.current.orientation != Configuration.ORIENTATION_LANDSCAPE
                    LazyVerticalGrid(if (portrait) GridCells.Fixed(1) else GridCells.Adaptive(150.dp), Modifier.padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(menu.filter { category.isEmpty() || it.category == category }, key = { it.code }) { item ->
                            val count = draft.filter { it.code == item.code }.sumOf { it.qty }
                            Row(Modifier.fillMaxWidth().then(if (portrait) Modifier.height(ProductRowHeight) else Modifier)
                                .background(PosSurface, RoundedCornerShape(8.dp))
                                .border(BorderStroke(if (count > 0) 2.dp else 1.dp, if (count > 0) PosGreen else PosBorder), RoundedCornerShape(8.dp))
                                .clickable {
                                    if (table == null) toast = Toast("Primero elige una mesa arriba", true)
                                    else setDraft(addOne(draft, item))
                                }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Thumb(item.thumb, if (portrait) 56 else 48)
                                if (portrait) {
                                    Text(item.title, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(money(item.price), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                        if (count > 0) Text("× $count", color = PosGreen, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    }
                                } else Column(Modifier.weight(1f).padding(start = 8.dp)) {
                                    Text(item.title, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(money(item.price) + if (count > 0) "  · $count" else "", color = PosMuted, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                } else LazyColumn {
                    if (requests.isNotEmpty()) item { Text("Pide el cliente", fontWeight = FontWeight.Bold) }
                    items(requests, key = { it.id }) { r ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(PosPending, RoundedCornerShape(8.dp)).padding(10.dp)) {
                            Text(r.text, fontSize = 15.sp, fontWeight = if (r.lines.isEmpty()) FontWeight.Normal else FontWeight.Bold)
                            // Cada platillo en su renglón: foto, nombre (y nota), precio y, hasta la derecha, cuántos pidió.
                            r.lines.forEachIndexed { i, l ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Thumb(thumbs[l.code], 48)
                                    // Tocar el nombre edita la nota, como en "Por enviar".
                                    Column(Modifier.weight(1f).padding(horizontal = 10.dp).clickable { preorderNote = r to i }) {
                                        Text(l.title, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(l.note.ifEmpty { "Toca para agregar nota" }, color = PosMuted, fontSize = 13.sp)
                                    }
                                    Text(money(l.price), fontSize = 14.sp, color = PosMuted)
                                    Text("× ${l.qty}", Modifier.width(52.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                                    // El cliente cambió de opinión: se quita solo ese platillo, después de confirmar.
                                    TextButton(onClick = { confirmRemove = r to i }, modifier = Modifier.semantics { contentDescription = "Quitar ${l.title} de la preorden" }) {
                                        Text("Quitar", color = PosError, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                                // Se ve hecho al tocar (sin esperar al POS ni la impresora); si el POS lo rechaza, avisa y la tarjeta regresa.
                                fun attend(ok: Boolean) {
                                    val t = table ?: return
                                    inFlight = inFlight + r.id
                                    requests = requests - r
                                    if (ok && r.kind == "preorden") sent = sent + r.lines.map { sentLine(it.qty.toLong(), it.title, it.price, it.note) }
                                    scope.launch {
                                        val reply = call("/mesa/atender", mapOf("id" to t.id.toString(), "req" to r.id.toString(), "ok" to if (ok) "1" else "0"), "POST")
                                        inFlight = inFlight - r.id
                                        report(reply)
                                    }
                                }
                                if (r.kind == "preorden") {
                                    // Amarillo como la mesa que pide servicio: se relaciona con el aviso a simple vista.
                                    Button(onClick = { attend(true) }, colors = ButtonDefaults.buttonColors(containerColor = Yellow, contentColor = Color(0xFF1F2A24))) {
                                        Text("Confirmar y enviar", fontWeight = FontWeight.Bold) }
                                    OutlinedButton(onClick = { attend(false) }) { Text("Descartar") }
                                } else Button(onClick = { attend(false) }) { Text("Atendido") }
                            }
                        }
                    }
                    if (draft.isEmpty() && sent.isEmpty() && requests.isEmpty()) item { Text("Nada pedido todavía.", color = PosMuted, modifier = Modifier.padding(8.dp)) }
                    if (draft.isNotEmpty()) item { Text("Por enviar", fontWeight = FontWeight.Bold) }
                    itemsIndexed(draft) { i, line ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Thumb(thumbs[line.code], 48)
                            Column(Modifier.weight(1f).padding(horizontal = 10.dp).clickable { editNote = i }) {
                                Text(line.title, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(line.note.ifEmpty { "Toca para agregar nota" }, color = PosMuted, fontSize = 13.sp)
                            }
                            Stepper("−", "Quitar uno de ${line.title}", PosError) {
                                setDraft(if (line.qty > 1) draft.toMutableList().also { it[i] = line.copy(qty = line.qty - 1) }
                                         else draft.filterIndexed { j, _ -> j != i })
                            }
                            Text("${line.qty}", Modifier.width(40.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            Stepper("+", "Agregar otro ${line.title}", PosGreen) {
                                setDraft(draft.toMutableList().also { it[i] = line.copy(qty = minOf(99, line.qty + 1)) })
                            }
                        }
                    }
                    if (sent.isNotEmpty()) item {
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        Text("En cocina (falta cobrar)", fontWeight = FontWeight.Bold)
                    }
                    items(sent) { Text(it, Modifier.padding(vertical = 4.dp), fontSize = 15.sp) }
                }
            }

            Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = table != null && draft.isNotEmpty(), modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = PosGreen), onClick = {
                        val t = table ?: return@Button
                        val lines = draft
                        // Pasa a "en cocina" al tocar; si el POS lo rechaza, vuelve al pedido (junto con lo que se agregó mientras).
                        drafts = drafts - t.id
                        val prices = menu.associate { it.code to it.price }
                        sent = sent + lines.map { sentLine(it.qty.toLong(), it.title, prices[it.code] ?: 0.0, it.note) }
                        scope.launch {
                            val reply = call("/mesa/pedido", mapOf("id" to t.id.toString()), "POST", orderJson(lines))
                            if (!reply.ok) drafts = drafts + (t.id to lines + drafts[t.id].orEmpty())
                            report(reply)
                        }
                    }) { Text("Enviar a cocina") }
                if (table?.status == "ocupada") OutlinedButton(enabled = draft.isEmpty(), onClick = {
                    scope.launch { report(call("/mesa/cuenta", mapOf("id" to table.id.toString()), "POST")) }
                }) { Text("Pedir cuenta") }
            }
        }
        ToastHost(toast, onGone = { toast = null }, modifier = Modifier.align(Alignment.TopCenter))
    }

    askGuests?.let { t ->
        var guests by remember(t.id) { mutableStateOf("") }
        val n = guests.toIntOrNull()
        AlertDialog(
            onDismissRequest = { askGuests = null },
            title = { Text("Abrir ${t.name}") },
            text = {
                OutlinedTextField(guests, { guests = it.filter(Char::isDigit).take(2) }, label = { Text("Comensales (máx. ${t.seats})") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            },
            confirmButton = {
                Button(enabled = n != null && n in 1..t.seats, onClick = {
                    askGuests = null
                    scope.launch {
                        val reply = call("/mesa/abrir", mapOf("id" to t.id.toString(), "guests" to guests), "POST")
                        report(reply)
                        if (reply.ok) { selectedId = t.id; showTicket = false }
                    }
                }) { Text("Abrir y avisar a cocina") }
            },
            dismissButton = { TextButton(onClick = { askGuests = null }) { Text("Cancelar") } },
        )
    }

    confirmRemove?.let { (r, i) ->
        val l = r.lines.getOrNull(i)
        AlertDialog(
            onDismissRequest = { confirmRemove = null },
            title = { Text("¿Quitar de la preorden?") },
            text = { Text(l?.let { "${it.qty} × ${it.title}" + (if (it.note.isEmpty()) "" else " (${it.note})") +
                (if (r.lines.size == 1) "\nEs el único platillo: se descarta la preorden." else "") }.orEmpty()) },
            confirmButton = {
                Button(colors = ButtonDefaults.buttonColors(containerColor = PosError), onClick = {
                    confirmRemove = null
                    requests = requests.mapNotNull { if (it.id != r.id) it else it.copy(lines = it.lines.filterIndexed { j, _ -> j != i }).takeIf { c -> c.lines.isNotEmpty() } }
                    scope.launch {
                        val t = table ?: return@launch
                        // "de": cuántos renglones se veían; si la preorden cambió, el POS no quita el equivocado.
                        report(call("/mesa/quitar", mapOf("id" to t.id.toString(), "req" to r.id.toString(),
                            "linea" to i.toString(), "de" to r.lines.size.toString()), "POST"))
                    }
                }) { Text("Quitar") }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = null }) { Text("Cancelar") } },
        )
    }

    preorderNote?.let { (r, i) ->
        var note by remember(r.id, i) { mutableStateOf(r.lines.getOrNull(i)?.note.orEmpty()) }
        AlertDialog(
            onDismissRequest = { preorderNote = null },
            title = { Text("Nota para cocina: ${r.lines.getOrNull(i)?.title.orEmpty()}") },
            text = { OutlinedTextField(note, { note = it.take(100) }, placeholder = { Text("sin cebolla, término medio…") }) },
            confirmButton = {
                Button(onClick = {
                    preorderNote = null
                    requests = requests.map { if (it.id != r.id) it else it.copy(lines = it.lines.mapIndexed { j, l -> if (j == i) l.copy(note = note.trim()) else l }) }
                    scope.launch {
                        val t = table ?: return@launch
                        report(call("/mesa/nota", mapOf("id" to t.id.toString(), "req" to r.id.toString(), "linea" to i.toString(),
                            "de" to r.lines.size.toString(), "nota" to note.trim()), "POST"))
                    }
                }) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { preorderNote = null }) { Text("Cancelar") } },
        )
    }

    editNote?.let { i ->
        var note by remember(i) { mutableStateOf(draft.getOrNull(i)?.note.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editNote = null },
            title = { Text("Nota para cocina") },
            text = { OutlinedTextField(note, { note = it.take(100) }, placeholder = { Text("sin cebolla, término medio…") }) },
            confirmButton = {
                Button(onClick = {
                    setDraft(draft.toMutableList().also { if (i < it.size) it[i] = it[i].copy(note = note.trim()) })
                    editNote = null
                }) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { editNote = null }) { Text("Cancelar") } },
        )
    }
}
