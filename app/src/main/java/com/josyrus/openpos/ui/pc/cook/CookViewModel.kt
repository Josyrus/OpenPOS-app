package com.josyrus.openpos.ui.pc.cook

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.josyrus.openpos.R
import com.josyrus.openpos.data.remote.PosApi
import com.josyrus.openpos.data.remote.PosJson
import com.josyrus.openpos.data.remote.PosReply
import com.josyrus.openpos.domain.waiter.KitchenItem
import com.josyrus.openpos.domain.waiter.WaiterTable
import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.ui.components.Toast
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Cocina: las mesas (parpadean las que tienen platillos sin terminar) y el ticket de la elegida para marcar lo listo. */
class CookViewModel(private val api: PosApi, private val onLoggedOut: () -> Unit, private val strings: AppStrings) : ViewModel() {
    var tables by mutableStateOf(listOf<WaiterTable>())
        private set
    var selectedId by mutableStateOf<Int?>(null)
        private set
    var items by mutableStateOf(listOf<KitchenItem>())
        private set
    var toast by mutableStateOf<Toast?>(null)
    private var failures = 0
    var offline by mutableStateOf(false)
        private set
    val ip get() = api.config.ip

    val table get() = tables.firstOrNull { it.id == selectedId }
    /** Pestañas: las mesas con cuenta propia ocupadas (una juntada se cocina en la cuenta de la otra). */
    val tabs get() = tables.filter { it.status != "libre" && it.joinedTo < 0 }

    init {
        // Los meseros mandan pedidos todo el tiempo: se relee cada segundo, como la app del mesero.
        viewModelScope.launch {
            while (true) {
                val reply = track(api.tables())
                if (reply.ok) PosJson.tables(reply.text)?.let { tables = it }
                if (selectedId != null && table?.status == "libre") back() // la cobraron: ya no hay nada que cocinar
                selectedId?.let { loadItems(it) }
                delay(1000)
            }
        }
    }

    private fun track(reply: PosReply): PosReply {
        failures = if (reply.status == 0) failures + 1 else 0
        offline = failures >= 3
        if (reply.status == 401) onLoggedOut()
        return reply
    }

    private suspend fun loadItems(id: Int) {
        val reply = track(api.kitchen(id))
        if (reply.ok && selectedId == id) PosJson.kitchen(reply.text)?.let { fresh ->
            items = fresh.map { f -> if (f.id in marking) f.copy(done = true) else f } // lo que se está mandando no regresa
        }
    }

    private var marking = setOf<Int>()

    fun select(t: WaiterTable) {
        val id = if (t.joinedTo >= 0) t.joinedTo else t.id
        if (tables.firstOrNull { it.id == id }?.status == "libre") return // vacía: no hay ticket
        if (id != selectedId) items = emptyList()
        selectedId = id
        viewModelScope.launch { loadItems(id) }
    }

    fun back() { selectedId = null; items = emptyList() }

    /** Se ve listo al deslizar; si era el último, se sale a las mesas. Si el POS lo rechaza, avisa y regresa. */
    fun markDone(item: KitchenItem) {
        val t = table ?: return
        marking = marking + item.id
        items = items.map { if (it.id == item.id) it.copy(done = true) else it }
        if (items.all { it.done }) { toast = Toast(strings(R.string.cook_table_done, t.name), false); back() }
        viewModelScope.launch {
            val reply = track(api.markDone(t.id, item.id))
            marking = marking - item.id
            if (!reply.ok && reply.status != 409) toast = Toast(reply.text, true) // 409: ya estaba listo, da igual
            if (selectedId == t.id) loadItems(t.id)
        }
    }
}
