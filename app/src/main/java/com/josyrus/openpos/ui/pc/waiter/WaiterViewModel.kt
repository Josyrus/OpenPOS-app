package com.josyrus.openpos.ui.pc.waiter

import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.josyrus.openpos.data.prefs.PosPreferences
import com.josyrus.openpos.data.remote.PosApi
import com.josyrus.openpos.data.remote.PosJson
import com.josyrus.openpos.data.remote.PosReply
import com.josyrus.openpos.domain.waiter.CustomerRequest
import com.josyrus.openpos.domain.waiter.DraftLine
import com.josyrus.openpos.domain.waiter.MenuItem
import com.josyrus.openpos.domain.waiter.OrderDraft
import com.josyrus.openpos.domain.waiter.WaiterTable
import com.josyrus.openpos.ui.components.Toast
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Modo restaurante: mesas, carta, pedido sin enviar (en [orders], por mesa), lo que pide el cliente y lo ya enviado.
 * Lo que el mesero hace se ve al momento; si el POS lo rechaza, avisa y se regresa.
 */
class WaiterViewModel(private val api: PosApi, private val orders: WaiterOrders, prefs: PosPreferences,
                      private val onLoggedOut: () -> Unit, private val strings: AppStrings) : ViewModel() {
    var toast by mutableStateOf<Toast?>(null)
    var tables by mutableStateOf(listOf<WaiterTable>())
        private set
    var menu by mutableStateOf(listOf<MenuItem>())
        private set
    private var failures by mutableIntStateOf(0) // seguidas: una sola falla del wifi no cuenta como desconexión
    /** 3 consultas seguidas sin respuesta: un tropiezo del wifi no cuenta. */
    val offline get() = failures >= 3
    val ip get() = api.config.ip
    /** Cuadros o lista: se elige en Configuración. */
    val asGrid = prefs.waiterGrid
    /** Lo que ya está en cocina, de la mesa elegida. */
    var sent by mutableStateOf(listOf<String>())
        private set
    var requests by mutableStateOf(listOf<CustomerRequest>())
        private set
    private var inFlight = setOf<Int>() // preórdenes/avisos ya atendidos en pantalla, esperando al POS
    private var refresh = 0

    val selectedId get() = orders.selectedTable
    val table get() = tables.firstOrNull { it.id == selectedId }?.takeIf { it.status != "libre" }
    val draft get() = selectedId?.let { orders.drafts[it] }.orEmpty()
    val categories get() = menu.map { it.category }.filter { it.isNotEmpty() }.distinct()
    val thumbs get() = menu.associate { it.code to it.thumb } // foto de cada platillo por código

    private var tablesJob: Job? = null
    private var detailJob: Job? = null
    private var detailKey: List<Any?>? = null
    private var shownFor: Int? = null // mesa de la que son sent/requests

    init {
        viewModelScope.launch { track(api.menu()).takeIf { it.ok }?.let { r -> PosJson.menu(r.text)?.let { menu = it } } }
        reloadTables()
    }

    private fun track(reply: PosReply): PosReply {
        failures = if (reply.status == 0) failures + 1 else 0
        if (reply.status == 401) onLoggedOut()
        return reply
    }

    private fun report(reply: PosReply) {
        if (reply.status != 0) toast = Toast(reply.text, !reply.ok)
        refresh++
        reloadTables() // tras una acción propia se lee al momento
        loadDetail()
    }

    /** Otros meseros y la recepción cambian mesas: se vuelve a leer cada segundo (en la red local es una consulta chica). */
    private fun reloadTables() {
        tablesJob?.cancel()
        tablesJob = viewModelScope.launch {
            while (true) {
                val reply = track(api.tables())
                if (reply.ok) PosJson.tables(reply.text)?.let { tables = it; loadDetail() }
                delay(1000)
            }
        }
    }

    /** Lo pedido y lo que pide el cliente en la mesa elegida; se relee si la mesa cambió en el POS o tras cada acción. */
    private fun loadDetail() {
        val t = table
        val key = listOf(t?.id, t?.total, t?.requests, t?.requestsVersion, refresh)
        if (key == detailKey) return
        detailKey = key
        detailJob?.cancel()
        // Solo se vacía al cambiar de mesa; si es la misma, lo anterior se queda hasta que llegue lo nuevo (sin parpadeo).
        if (t?.id != shownFor) { sent = emptyList(); requests = emptyList(); shownFor = t?.id }
        t ?: return
        detailJob = viewModelScope.launch {
            val reply = track(api.table(t.id))
            if (reply.ok) PosJson.tableDetail(reply.text)?.let { (r, s) ->
                requests = r.filter { it.id !in inFlight } // la que se está mandando no reaparece
                sent = s
            }
        }
    }

    fun select(id: Int) { orders.selectedTable = id; loadDetail() }

    private fun setDraft(lines: List<DraftLine>) { selectedId?.let { orders.drafts = orders.drafts + (it to lines) } }

    /** Agrega [n] del platillo al pedido de la mesa elegida. */
    fun pick(item: MenuItem, n: Int = 1) {
        if (table == null) toast = Toast(strings(R.string.waiter_choose_table_first), true)
        else setDraft(OrderDraft.add(draft, item, n))
    }
    fun countInDraft(item: MenuItem) = draft.filter { it.code == item.code }.sumOf { it.qty }
    fun increment(i: Int) = setDraft(OrderDraft.increment(draft, i))
    fun decrement(i: Int) = setDraft(OrderDraft.decrement(draft, i))
    fun setNote(i: Int, note: String) = setDraft(OrderDraft.setNote(draft, i, note))

    /** Pasa a "en cocina" al tocar; si el POS lo rechaza, vuelve al pedido (junto con lo que se agregó mientras). */
    fun sendOrder() {
        val t = table ?: return
        val lines = draft
        orders.drafts = orders.drafts - t.id
        val prices = menu.associate { it.code to it.price }
        sent = sent + lines.map { OrderDraft.sentLine(it.qty.toLong(), it.title, prices[it.code] ?: 0.0, it.note) }
        viewModelScope.launch {
            val reply = track(api.sendOrder(t.id, lines))
            if (!reply.ok) orders.drafts = orders.drafts + (t.id to lines + orders.drafts[t.id].orEmpty())
            report(reply)
        }
    }

    fun requestBill() {
        val t = table ?: return
        viewModelScope.launch { report(track(api.requestBill(t.id))) }
    }

    fun openTable(t: WaiterTable, guests: String, onOpened: () -> Unit) = viewModelScope.launch {
        val reply = track(api.openTable(t.id, guests))
        report(reply)
        if (reply.ok) { select(t.id); onOpened() }
    }

    /** Se ve hecho al tocar (sin esperar al POS ni la impresora); si el POS lo rechaza, avisa y la tarjeta regresa. */
    fun attend(r: CustomerRequest, ok: Boolean) {
        val t = table ?: return
        inFlight = inFlight + r.id
        requests = requests - r
        if (ok && r.kind == "preorden") sent = sent + r.lines.map { OrderDraft.sentLine(it.qty.toLong(), it.title, it.price, it.note) }
        viewModelScope.launch {
            val reply = track(api.attend(t.id, r.id, ok))
            inFlight = inFlight - r.id
            report(reply)
        }
    }

    /** El cliente cambió de opinión: se quita solo ese platillo de la preorden. */
    fun removeRequestLine(r: CustomerRequest, i: Int) {
        requests = requests.mapNotNull { if (it.id != r.id) it else it.copy(lines = it.lines.filterIndexed { j, _ -> j != i }).takeIf { c -> c.lines.isNotEmpty() } }
        val t = table ?: return
        viewModelScope.launch { report(track(api.removeRequestLine(t.id, r.id, i, r.lines.size))) }
    }

    fun setRequestNote(r: CustomerRequest, i: Int, note: String) {
        requests = requests.map { if (it.id != r.id) it else it.copy(lines = it.lines.mapIndexed { j, l -> if (j == i) l.copy(note = note.trim()) else l }) }
        val t = table ?: return
        viewModelScope.launch { report(track(api.setRequestNote(t.id, r.id, i, r.lines.size, note.trim()))) }
    }
}
