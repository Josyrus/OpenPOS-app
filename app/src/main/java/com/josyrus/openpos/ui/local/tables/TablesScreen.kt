package com.josyrus.openpos.ui.local.tables

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewModelScope
import com.josyrus.openpos.R
import com.josyrus.openpos.device.hub.HubService
import com.josyrus.openpos.device.printer.QrCode
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.model.LocalProduct
import com.josyrus.openpos.domain.model.LocalTable
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.TableRequest
import com.josyrus.openpos.domain.model.cartTotal
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.Chips
import com.josyrus.openpos.ui.components.ConfirmDialog
import com.josyrus.openpos.ui.components.Field
import com.josyrus.openpos.ui.components.Kind
import com.josyrus.openpos.ui.components.ListRow
import com.josyrus.openpos.ui.components.PosButton
import com.josyrus.openpos.ui.components.PosDialog
import com.josyrus.openpos.ui.components.ToastHost
import com.josyrus.openpos.ui.local.components.rememberPhoto
import com.josyrus.openpos.ui.local.sell.OpenDrawerDialog
import com.josyrus.openpos.ui.local.sell.PayDialog
import com.josyrus.openpos.ui.local.sell.ProductSheet
import com.josyrus.openpos.ui.local.sell.ProductTile
import com.josyrus.openpos.ui.local.sell.SaleDoneDialog
import com.josyrus.openpos.ui.local.sell.TicketPrinting
import com.josyrus.openpos.ui.local.sell.VoucherCodeDialog
import com.josyrus.openpos.ui.pc.waiter.KitchenNoteDialog
import com.josyrus.openpos.ui.theme.PosBorder
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosMuted
import com.josyrus.openpos.ui.theme.PosPending

// Mismos colores que Mesas del POS; el estado también va escrito.
private fun color(t: LocalTable) = when {
    t.waiting -> Color(0xFF1565C0)
    t.sessionId != 0L && t.requests > 0 -> Color(0xFF8A6100) // amarillo oscuro: el texto blanco se lee
    t.status == "cuenta" -> Color(0xFF2E7D32)
    t.status == "ocupada" -> Color(0xFFC62828)
    else -> Color(0xFF6B7278)
}

@Composable
private fun statusText(t: LocalTable) = stringResource(when {
    t.requests > 0 -> R.string.waiter_asks_for_service
    t.status == "cuenta" -> R.string.waiter_wants_bill
    else -> R.string.waiter_occupied
})

/** Mesas: el plano; tocar una libre la abre, una ocupada muestra su cuenta. */
@Composable
fun TablesScreen(user: LocalUser) {
    val vm = appViewModel { TablesViewModel(user, it.tables, it.products, it.sales, it.promotions, it.customers, it.cashCuts, it.users,
        TicketPrinting(it.settings, it.printerSettings, it.printing), it.printing, it.strings) }
    var opening by remember { mutableStateOf<LocalTable?>(null) }
    var adding by remember { mutableStateOf(false) }

    opening?.let { t ->
        OpenDialog(vm, t, onDismiss = { opening = null }, onRemove = { opening = null; vm.removeTable(t) }) { w, g -> opening = null; vm.open(t, w, g) }
    }
    if (adding) AddTableDialog(vm.tables.size + 1, onDismiss = { adding = false }) { n, s -> adding = false; vm.addTable(n, s) }
    if (vm.openingDrawer) OpenDrawerDialog(user, { vm.openingDrawer = false; vm.paying = null }) { vm.openingDrawer = false }
    else vm.paying?.let { lines -> PayDialog(cartTotal(vm.priced(lines)), onDismiss = { vm.paying = null }, onPaid = vm::pay) }
    vm.ticket.done?.let { t -> SaleDoneDialog(t, vm.ticket.canPrint, vm.ticket.busy, vm.ticket.error, { vm.ticket.print(vm.viewModelScope) }, vm.ticket::close) }

    Box(Modifier.fillMaxSize()) {
        val table = vm.table
        if (table == null) Column(Modifier.fillMaxSize().padding(10.dp)) {
            Text(stringResource(R.string.tables_legend_full), color = PosMuted, fontSize = 13.sp)
            if (vm.canManage) PosButton(stringResource(R.string.tables_add), Kind.Primary, Modifier.padding(top = 8.dp), R.drawable.ic_plus) { adding = true }
            if (vm.tables.isEmpty()) Text(stringResource(R.string.tables_none), color = PosMuted, modifier = Modifier.padding(vertical = 16.dp))
            LazyVerticalGrid(GridCells.Adaptive(110.dp), Modifier.weight(1f), contentPadding = PaddingValues(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(vm.tables, key = { it.id }) { t ->
                    Column(Modifier.heightIn(min = 116.dp).background(color(t), RoundedCornerShape(10.dp))
                        .clickable { if (t.sessionId == 0L) opening = t else vm.select(t) }.padding(8.dp),
                        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(t.name, color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        val lines = when {
                            t.waiting -> stringResource(R.string.waiter_waiting_for_waiter) + "\n" + Money.format(t.pendingCents)
                            t.sessionId == 0L -> stringResource(R.string.tables_free_seats, t.seats)
                            t.joinedToId > 0 -> stringResource(R.string.waiter_with, t.joinedToName)
                            else -> statusText(t) + "\n${t.waiter} · ${t.guests}/${t.seats}\n" + Money.format(t.totalCents)
                        }
                        Text(lines, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 16.sp)
                    }
                }
            }
        } else TableBill(vm, table)
        ToastHost(vm.message, onGone = { vm.message = null }, modifier = Modifier.align(Alignment.TopCenter))
    }
}

/** Una mesa ocupada: la carta para pedir, o su cuenta para enviar a cocina y cobrar. */
@Composable
private fun TableBill(vm: TablesViewModel, table: LocalTable) {
    var showMenu by remember(table.id) { mutableStateOf(false) }
    var detail by remember { mutableStateOf<LocalProduct?>(null) }
    var editNote by remember { mutableStateOf<Int?>(null) }
    var joining by remember { mutableStateOf(false) }
    var qr by remember { mutableStateOf(false) }
    var voucher by remember { mutableStateOf(false) }
    val serves = vm.serves(table)
    BackHandler { if (showMenu) showMenu = false else vm.back() }
    detail?.let { p -> ProductSheet(p, rememberPhoto(p, vm::photo), onDismiss = { detail = null }) { q -> vm.add(p, q.toInt()); detail = null } }
    editNote?.let { i ->
        KitchenNoteDialog(stringResource(R.string.waiter_kitchen_note_value, vm.draft.getOrNull(i)?.title.orEmpty()), vm.draft.getOrNull(i)?.note.orEmpty(),
            onDismiss = { editNote = null }) { note -> editNote = null; vm.setNote(i, note) }
    }
    if (joining) JoinDialog(vm) { joining = false }
    if (qr) TableQrDialog(vm, table) { qr = false }
    if (voucher) VoucherCodeDialog({ voucher = false }) { voucher = false; vm.useVoucher(it) }

    Column(Modifier.fillMaxSize().padding(start = 10.dp, end = 10.dp, top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = vm::back) { Text("← " + stringResource(R.string.section_tables)) }
            Column(Modifier.weight(1f)) {
                Text(table.name + vm.joined().joinToString("") { " + ${it.name}" }, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("${statusText(table)} · ${table.waiter} · ${stringResource(R.string.waiter_guests, table.guests)}", color = PosMuted, fontSize = 13.sp)
                vm.customer?.let { Text(it.name, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            }
        }
        Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val ticket = stringResource(R.string.common_ticket, vm.items.size + vm.draft.size); val menu = stringResource(R.string.waiter_menu)
            if (serves) Chips(listOf(true, false), showMenu, label = { if (it) menu else ticket }) { showMenu = it }
        }
        Box(Modifier.weight(1f)) {
            if (showMenu) {
                val menu = remember { vm.menu() }
                val inDraft = vm.inDraft
                if (menu.isEmpty()) Text(stringResource(R.string.sell_no_products_yet), color = PosMuted)
                LazyVerticalGrid(GridCells.Adaptive(108.dp), contentPadding = PaddingValues(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(menu, key = { it.id }) { p -> ProductTile(p, rememberPhoto(p, vm::photo), inDraft[p.id], { vm.add(p) }) { detail = p } }
                }
            } else LazyColumn {
                items(vm.requests, key = { "r${it.id}" }) { r -> RequestCard(r, serves) { ok -> vm.attend(r, ok) } }
                if (vm.draft.isNotEmpty()) item { Text(stringResource(R.string.waiter_to_send), fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 6.dp)) }
                itemsIndexed(vm.draft) { i, l ->
                    Row(Modifier.fillMaxWidth().clickable { editNote = i }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${l.qty} × ${l.title}", fontWeight = FontWeight.Bold)
                            Text(l.note.ifEmpty { stringResource(R.string.waiter_tap_to_add_note) }, color = PosMuted, fontSize = 13.sp)
                        }
                        TextButton(onClick = { vm.decrement(i) }) { Text("−", fontSize = 22.sp, color = PosError) }
                    }
                    HorizontalDivider(color = PosBorder)
                }
                item {
                    Text(stringResource(R.string.waiter_in_kitchen), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
                    Text(if (vm.items.isEmpty()) stringResource(R.string.waiter_nothing_ordered_yet) else stringResource(R.string.tables_split_hint),
                        color = PosMuted, fontSize = 13.sp)
                    // Cuenta separada: marca de una vez lo que pidió cada teléfono.
                    val diners = vm.items.map { it.diner }.filter { it.isNotEmpty() }.distinct()
                    if (diners.isNotEmpty()) Chips(diners, "", Modifier.padding(vertical = 6.dp), { it }) { d -> vm.marked = vm.items.filter { it.diner == d }.map { it.id }.toSet() }
                }
                items(vm.items, key = { it.id }) { l ->
                    val on = l.id in vm.marked
                    Row(Modifier.fillMaxWidth().clickable { vm.marked = if (on) vm.marked - l.id else vm.marked + l.id },
                        verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(on, onCheckedChange = null, modifier = Modifier.padding(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${l.qty} × ${l.title}")
                            val detail = listOf(l.diner, l.note).filter { it.isNotEmpty() }.joinToString(" · ")
                            if (detail.isNotEmpty()) Text(detail, color = PosMuted, fontSize = 13.sp)
                        }
                        Text(Money.format(l.totalCents), fontWeight = FontWeight.Bold)
                    }
                }
                item {
                    Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (serves) PosButton(stringResource(R.string.tables_join), Kind.Plain, Modifier.weight(1f)) { joining = true }
                        if (HubService.running) PosButton(stringResource(R.string.tables_qr), Kind.Plain, Modifier.weight(1f), R.drawable.ic_qrcode) { qr = true }
                    }
                    if (vm.canCharge && vm.items.isNotEmpty()) {
                        if (vm.voucher == null) PosButton(stringResource(R.string.vouchers_one), Kind.Plain, icon = R.drawable.ic_ticket) { voucher = true }
                        else PosButton("${vm.voucher?.code} · ${stringResource(R.string.common_remove)}", Kind.Plain, icon = R.drawable.ic_ticket) { vm.voucher = null }
                    }
                }
            }
        }
        val total = cartTotal(vm.priced(vm.items))
        Text(stringResource(R.string.tables_to_charge, Money.format(total)) + if (total < table.totalCents) "  (−${Money.format(table.totalCents - total)})" else "",
            fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
        // Como en el POS: con pedido por enviar, primero a cocina; sin consumo, solo liberar.
        Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                !serves -> Text(stringResource(R.string.pos_table_other_waiter, table.name, table.waiter), color = PosMuted)
                vm.draft.isNotEmpty() -> PosButton(stringResource(R.string.waiter_send_to_kitchen), Kind.Primary, Modifier.weight(1f), R.drawable.ic_send) { vm.sendOrder(); showMenu = false }
                vm.items.isEmpty() -> PosButton(stringResource(R.string.tables_release), Kind.Plain, Modifier.weight(1f), onClick = vm::release)
                else -> {
                    if (table.status == "ocupada") PosButton(stringResource(R.string.waiter_request_bill), Kind.Plain, Modifier.weight(1f), onClick = vm::requestBill)
                    if (vm.canCharge) {
                        if (vm.marked.isNotEmpty()) PosButton(stringResource(R.string.tables_charge_marked), Kind.Primary, Modifier.weight(1f), onClick = vm::chargeMarked)
                        PosButton(stringResource(R.string.tables_charge_all), Kind.Success, Modifier.weight(1f), onClick = vm::chargeAll)
                    }
                }
            }
        }
    }
}

/** Lo que pide el cliente desde su teléfono: confirmar (o marcar atendido) y descartar. */
@Composable
private fun RequestCard(r: TableRequest, serves: Boolean, onAttend: (Boolean) -> Unit) =
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(PosPending, RoundedCornerShape(8.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(when (r.kind) {
            "preorden" -> stringResource(R.string.waiter_request_preorder)
            "platos" -> stringResource(R.string.waiter_request_plates)
            "cliente" -> stringResource(R.string.waiter_request_customer, r.note)
            else -> stringResource(R.string.waiter_request_extras) + if (r.note.isNotEmpty()) ": ${r.note}" else ""
        }, fontWeight = FontWeight.Bold)
        r.lines.forEach { l -> Text("${l.qty} × ${l.title}" + listOf(l.note, l.diner).filter { it.isNotEmpty() }.joinToString("") { " · $it" }) }
        if (serves) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val confirms = r.kind == "preorden" || r.kind == "cliente"
            PosButton(stringResource(if (r.kind == "preorden") R.string.waiter_confirm_and_send else if (r.kind == "cliente") R.string.waiter_confirm_customer else R.string.waiter_done),
                Kind.Success) { onAttend(confirms) }
            if (confirms) PosButton(stringResource(R.string.waiter_discard), Kind.Plain) { onAttend(false) }
        }
    }

@Composable
private fun JoinDialog(vm: TablesViewModel, onClose: () -> Unit) = PosDialog(stringResource(R.string.tables_join), onClose) {
    Text(stringResource(R.string.tables_join_hint), color = PosMuted, fontSize = 13.sp)
    val free = stringResource(R.string.waiter_free); val split = stringResource(R.string.tables_unjoin)
    vm.joined().forEach { t -> ListRow(t.name, right = split, rightColor = PosError) { vm.unjoin(t); onClose() } }
    vm.joinable().forEach { t -> ListRow(t.name, if (t.sessionId == 0L) free else t.waiter) { vm.join(t); onClose() } }
}

/** El QR que abre el menú en el teléfono del cliente, para enseñarlo o imprimirlo y dejarlo en la mesa. */
@Composable
private fun TableQrDialog(vm: TablesViewModel, t: LocalTable, onClose: () -> Unit) {
    val url = remember(t.id) { vm.menuUrl(t) }
    PosDialog(t.name, onClose) {
        if (url == null) Text(stringResource(R.string.hub_no_wifi), color = PosError)
        else {
            Image(remember(url) { QrCode.bitmap(url).asImageBitmap() }, stringResource(R.string.tables_qr), Modifier.size(240.dp))
            Text(stringResource(R.string.tables_qr_hint), color = PosMuted, fontSize = 13.sp)
            if (vm.canPrint) PosButton(stringResource(R.string.tables_qr_print), Kind.Plain, icon = R.drawable.ic_printer) { vm.printQr(t); onClose() }
        }
    }
}

/** Mesa libre: quién la atiende y cuántos comensales (hasta sus sillas); quien administra mesas también ve su QR y puede quitarla. */
@Composable
private fun OpenDialog(vm: TablesViewModel, t: LocalTable, onDismiss: () -> Unit, onRemove: () -> Unit, onOpen: (LocalUser, Int) -> Unit) {
    var guests by remember { mutableStateOf(minOf(2, t.seats).toString()) }
    var waiter by remember { mutableStateOf(vm.waiters.first()) }
    var qr by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }
    val n = guests.toIntOrNull()?.takeIf { it in 1..t.seats }
    if (qr) return TableQrDialog(vm, t) { qr = false }
    if (removing) return ConfirmDialog(stringResource(R.string.tables_remove_confirm, t.name), stringResource(R.string.tables_remove), { removing = false }, onRemove)
    PosDialog(stringResource(R.string.waiter_open, t.name), onDismiss, stringResource(R.string.tables_open_button), n != null, onConfirm = { onOpen(waiter, n!!) }) {
        if (t.waiting) {
            Text("${stringResource(R.string.waiter_waiting_for_waiter)} · ${Money.format(t.pendingCents)}", fontWeight = FontWeight.Bold)
            TextButton(onClick = { vm.discardWaiting(t); onDismiss() }) { Text(stringResource(R.string.tables_discard_waiting), color = PosError) }
        }
        if (vm.waiters.size > 1) {
            Text(stringResource(R.string.pc_title_waiter), color = PosMuted)
            Chips(vm.waiters, waiter, label = { it.fullName }) { waiter = it }
        }
        Field(guests, { guests = it.filter(Char::isDigit).take(2) }, stringResource(R.string.waiter_guests_max, t.seats), KeyboardType.Number)
        if (vm.canManage) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (HubService.running) PosButton(stringResource(R.string.tables_qr), Kind.Plain, icon = R.drawable.ic_qrcode) { qr = true }
            TextButton(onClick = { removing = true }) { Text(stringResource(R.string.tables_remove), color = PosError) }
        }
    }
}

@Composable
private fun AddTableDialog(next: Int, onDismiss: () -> Unit, onAdd: (String, Int) -> Unit) {
    val defaultName = stringResource(R.string.tables_default_name, next)
    var name by remember { mutableStateOf(defaultName) }
    var seats by remember { mutableStateOf("4") }
    val n = seats.toIntOrNull()?.takeIf { it in 1..50 }
    PosDialog(stringResource(R.string.tables_add), onDismiss, stringResource(R.string.common_add), name.isNotBlank() && n != null, onConfirm = { onAdd(name, n!!) }) {
        Field(name, { name = it.take(40) }, stringResource(R.string.tables_name))
        Field(seats, { seats = it.filter(Char::isDigit).take(2) }, stringResource(R.string.tables_seats), KeyboardType.Number)
    }
}
