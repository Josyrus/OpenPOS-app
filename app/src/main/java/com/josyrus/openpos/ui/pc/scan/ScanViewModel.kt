package com.josyrus.openpos.ui.pc.scan

import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.josyrus.openpos.data.remote.PosApi
import com.josyrus.openpos.data.remote.PosJson
import com.josyrus.openpos.data.remote.PosReply
import com.josyrus.openpos.device.Beeper
import com.josyrus.openpos.device.photo.PhotoProcessor
import com.josyrus.openpos.domain.pc.PcTicket
import com.josyrus.openpos.domain.pc.ProductInfo
import com.josyrus.openpos.domain.pc.Suggestion
import com.josyrus.openpos.ui.components.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Escáner del comercio: manda cada código al POS según el modo (vender, devolver, inventario, editar, etiqueta). */
class ScanViewModel(private val api: PosApi, private val beeper: Beeper, private val onLoggedOut: () -> Unit, private val strings: AppStrings) : ViewModel() {
    var mode by mutableStateOf(ScanMode.Sell)
    /** En la computadora hay otra persona (o nadie): se muestra hasta que una respuesta salga bien. */
    var notAtWorkstation by mutableStateOf(false)
        private set
    /** OpenPOS cerrado en la PC (o sin red): nada funciona hasta que responda. Se revisa cada pocos segundos. */
    var pcOffline by mutableStateOf(false)
        private set
    var toast by mutableStateOf<Toast?>(null)
    var ticket by mutableStateOf(PcTicket(emptyList(), 0.0))
        private set
    /** Hasta saber el rol, solo lo que cualquiera puede hacer. El POS revisa el permiso de todos modos. */
    private var canManage by mutableStateOf(false)
    var manualCode by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set
    /** El del diálogo abierto. */
    var product by mutableStateOf<ProductInfo?>(null)
    var suggestions by mutableStateOf(listOf<Suggestion>())
        private set

    val modes get() = ScanMode.entries.filter { !it.managersOnly || canManage }
    val serverLabel get() = "${api.config.ip}:${api.config.port}"
    val ip get() = api.config.ip

    private var pollJob: Job? = null
    private var searchJob: Job? = null

    init {
        viewModelScope.launch { // el aviso aparece al abrir, no hasta el primer escaneo
            val reply = tracked(api.session())
            if (reply.ok) canManage = PosJson.canManageProducts(reply.text)
            if (mode !in modes) mode = ScanMode.Sell
        }
        refreshTicket()
    }

    /** 401 = el POS ya no reconoce la sesión (se reinició): a iniciar sesión. */
    private fun tracked(reply: PosReply): PosReply {
        pcOffline = reply.status == 0
        when (reply.status) {
            401 -> onLoggedOut()
            409 -> notAtWorkstation = true
            200 -> notAtWorkstation = false
        }
        return reply
    }

    /** El ticket abierto en Ventas de la PC; también sirve para saber si OpenPOS sigue abierto. Se relee al momento tras cada acción. */
    private fun refreshTicket() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (true) {
                val reply = tracked(api.ticket())
                if (reply.ok) PosJson.ticket(reply.text)?.let { ticket = it }
                delay(3000)
            }
        }
    }

    private fun log(reply: PosReply) {
        if (reply.status != 0) toast = Toast(reply.text.trim(), !reply.ok) // sin conexión lo dice el aviso fijo
        if (reply.ok) refreshTicket()
        if (reply.ok) beeper.ok() else beeper.error()
    }

    private fun work(block: suspend () -> Unit) = viewModelScope.launch {
        busy = true
        try { block() } finally { busy = false }
    }

    /** Sugerencias del POS mientras se escribe (nombre o código); espera a que deje de teclear. */
    fun onManualCode(text: String) {
        manualCode = text.trimStart()
        searchJob?.cancel()
        if (manualCode.length < 2) { suggestions = emptyList(); return }
        val query = manualCode
        searchJob = viewModelScope.launch {
            delay(300)
            val reply = api.search(query)
            if (!reply.ok && reply.status !in listOf(0, 401, 409)) toast = Toast(reply.text.trim(), true)
            suggestions = if (reply.ok) PosJson.suggestions(reply.text) else emptyList()
        }
    }

    fun onCode(code: String) = work {
        if (mode == ScanMode.Sell) {
            log(tracked(api.scan(code))) // el POS dice qué agregó, o que no existe
            return@work
        }
        val reply = tracked(api.product(code))
        val info = if (reply.ok) PosJson.product(code, reply.text) else null
        when {
            !reply.ok -> log(reply)
            info == null -> log(PosReply(0, strings(R.string.common_unexpected_reply)))
            mode == ScanMode.Edit && !info.canEditPhoto -> // mismo permiso: administrar productos
                log(PosReply(403, strings(R.string.scan_no_edit_permission, info.user)))
            else -> product = info
        }
    }

    fun pickSuggestion(code: String) { onCode(code); onManualCode("") }

    /** Enviar = código tal cual; si no es código, la primera sugerencia. */
    fun submit() {
        val typed = manualCode.trim()
        if (typed.isEmpty()) return
        onCode(if (typed.all(Char::isDigit) || suggestions.isEmpty()) typed else suggestions.first().code)
        onManualCode("")
    }

    fun uploadPhoto(code: String, file: File) = work {
        val bytes = withContext(Dispatchers.Default) { runCatching { PhotoProcessor.shrink(file) }.getOrNull() }
        log(if (bytes == null) PosReply(0, strings(R.string.common_could_not_read_photo)) else tracked(api.photo(code, bytes)))
    }

    fun cameraDenied() = log(PosReply(0, strings(R.string.common_no_camera_permission)))

    fun saveEdit(p: ProductInfo, title: String, price: Double, category: String, active: Boolean) = work {
        val reply = tracked(api.edit(p.code, title, price, category, active))
        log(reply)
        if (reply.ok) product = null
    }

    fun confirmAction(p: ProductInfo, qty: String, reason: String, sale: String) {
        product = null
        when (mode) {
            ScanMode.Stock -> work { log(tracked(api.addStock(p.code, qty))) }
            ScanMode.Refund -> work { log(tracked(api.refund(p.code, qty, reason, sale))) }
            ScanMode.Sell, ScanMode.Label, ScanMode.Edit -> Unit
        }
    }
}
