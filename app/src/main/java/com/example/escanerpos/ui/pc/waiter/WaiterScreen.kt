package com.example.escanerpos.ui.pc.waiter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.escanerpos.data.remote.PosApi
import com.example.escanerpos.domain.Money
import com.example.escanerpos.domain.waiter.CustomerRequest
import com.example.escanerpos.domain.waiter.MenuItem
import com.example.escanerpos.domain.waiter.WaiterTable
import com.example.escanerpos.ui.common.appViewModel
import com.example.escanerpos.ui.components.DetailSheet
import com.example.escanerpos.ui.components.ToastHost
import com.example.escanerpos.ui.components.rememberImage
import com.example.escanerpos.ui.theme.PosBorder
import com.example.escanerpos.ui.theme.PosError
import com.example.escanerpos.ui.theme.PosGreen
import com.example.escanerpos.ui.theme.PosMuted

/**
 * Modo restaurante: una sola pantalla. Arriba las mesas (tocar una cambia de mesa), en medio la carta o el ticket
 * de la mesa elegida, abajo enviar a cocina. Lo que no se ha enviado se guarda por mesa al cambiar de una a otra.
 */
@Composable
fun WaiterScreen(api: PosApi, orders: WaiterOrders, onLoggedOut: () -> Unit) {
    val vm = appViewModel { WaiterViewModel(api, orders, it.prefs, onLoggedOut) }
    var showTicket by rememberSaveable { mutableStateOf(false) }
    var category by rememberSaveable { mutableStateOf("") }
    var detail by remember { mutableStateOf<MenuItem?>(null) } // el que se mantuvo presionado
    var askGuests by remember { mutableStateOf<WaiterTable?>(null) }
    var editNote by remember { mutableStateOf<Int?>(null) }
    var confirmRemove by remember { mutableStateOf<Pair<CustomerRequest, Int>?>(null) } // preorden y renglón por quitar
    var preorderNote by remember { mutableStateOf<Pair<CustomerRequest, Int>?>(null) }  // preorden y renglón cuya nota se edita
    val table = vm.table
    val draft = vm.draft

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp).navigationBarsPadding().imePadding()) {
            TableStrip(vm.tables, vm.selectedId) { t ->
                when {
                    t.joinedTo >= 0 -> vm.select(t.joinedTo)
                    t.status == "libre" -> askGuests = t
                    else -> { vm.select(t.id); if (t.requests > 0) showTicket = true }
                }
            }
            if (vm.offline) Text("OpenPOS no responde en ${vm.ip}. Se reintenta solo.", color = PosError, fontWeight = FontWeight.Bold)

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(table?.name ?: "Elige una mesa", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    if (table != null) Text("${statusText(table.status)} · ${table.waiter} · ${table.guests} comensales · " +
                        Money.formatPesos(table.total + table.pendingTotal) +
                        (if (table.pendingTotal > 0) " (${Money.formatPesos(table.pendingTotal)} por confirmar)" else ""),
                        color = PosMuted, fontSize = 13.sp)
                }
            }

            Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(false to "Carta", true to "Ticket (${draft.sumOf { it.qty }})" + if (vm.requests.isEmpty()) "" else " · ${vm.requests.size} del cliente").forEach { (ticket, label) ->
                    if (showTicket == ticket) Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text(label) }
                    else OutlinedButton(onClick = { showTicket = ticket }) { Text(label) }
                }
            }

            Box(Modifier.weight(1f)) {
                if (!showTicket) MenuList(vm.menu, vm.categories, category, { category = it }, vm.asGrid, vm::countInDraft,
                    onPick = { vm.pick(it) }, onDetail = { detail = it })
                else WaiterTicketList(vm.requests, draft, vm.sent, vm.thumbs,
                    onRequestNote = { r, i -> preorderNote = r to i }, onRemoveRequestLine = { r, i -> confirmRemove = r to i },
                    onAttend = vm::attend, onDraftNote = { editNote = it }, onDecrement = vm::decrement, onIncrement = vm::increment)
            }

            Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = table != null && draft.isNotEmpty(), modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = PosGreen), onClick = vm::sendOrder) { Text("Enviar a cocina") }
                if (table?.status == "ocupada") OutlinedButton(enabled = draft.isEmpty(), onClick = vm::requestBill) { Text("Pedir cuenta") }
            }
        }
        ToastHost(vm.toast, onGone = { vm.toast = null }, modifier = Modifier.align(Alignment.TopCenter))
    }

    detail?.let { item ->
        DetailSheet(rememberImage(item.thumb), PosBorder, item.title, item.category, item.description, Money.formatPesos(item.price),
            byWeight = false, maxQty = 99.0, total = { Money.formatPesos(item.price * it) }, onDismiss = { detail = null }) { q ->
            vm.pick(item, q.toInt())
            detail = null
        }
    }
    askGuests?.let { t ->
        GuestsDialog(t, onDismiss = { askGuests = null }) { guests ->
            askGuests = null
            vm.openTable(t, guests) { showTicket = false }
        }
    }
    confirmRemove?.let { (r, i) ->
        RemoveRequestLineDialog(r, i, onDismiss = { confirmRemove = null }) { confirmRemove = null; vm.removeRequestLine(r, i) }
    }
    preorderNote?.let { (r, i) ->
        KitchenNoteDialog("Nota para cocina: ${r.lines.getOrNull(i)?.title.orEmpty()}", r.lines.getOrNull(i)?.note.orEmpty(),
            onDismiss = { preorderNote = null }) { note -> preorderNote = null; vm.setRequestNote(r, i, note) }
    }
    editNote?.let { i ->
        KitchenNoteDialog("Nota para cocina", draft.getOrNull(i)?.note.orEmpty(), onDismiss = { editNote = null }) { note ->
            vm.setNote(i, note)
            editNote = null
        }
    }
}
