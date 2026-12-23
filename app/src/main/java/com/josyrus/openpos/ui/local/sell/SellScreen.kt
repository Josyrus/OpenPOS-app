package com.josyrus.openpos.ui.local.sell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewModelScope
import com.josyrus.openpos.R
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.formatQty
import com.josyrus.openpos.domain.model.CartLine
import com.josyrus.openpos.domain.model.LocalProduct
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.store.rememberProductScanner
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.Chips
import com.josyrus.openpos.ui.components.ConfirmDialog
import com.josyrus.openpos.ui.components.Kind
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.components.PosButton
import com.josyrus.openpos.ui.components.ToastHost
import com.josyrus.openpos.ui.local.SaleDraft
import com.josyrus.openpos.ui.local.components.rememberAuthorizer
import com.josyrus.openpos.ui.local.components.rememberPhoto
import com.josyrus.openpos.ui.theme.PosAlt
import com.josyrus.openpos.ui.theme.PosBorder
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosGreen
import com.josyrus.openpos.ui.theme.PosMuted
import com.josyrus.openpos.ui.theme.PosSuccess
import com.josyrus.openpos.ui.theme.PosSurface

/** Vender: arriba ver el ticket y cobrar; abajo los productos (cuadros o lista), con categorías, búsqueda y escáner. */
@Composable
fun SellScreen(user: LocalUser, draft: SaleDraft) {
    val vm = appViewModel { SellViewModel(user, draft, it.products, it.sales, it.promotions, it.orders, it.cashCuts, it.settings, it.printing,
        TicketPrinting(it.settings, it.printerSettings, it.printing), it.telegram, it.beeper, it.strings) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var showTicket by rememberSaveable { mutableStateOf(false) }
    var detail by remember { mutableStateOf<LocalProduct?>(null) } // el que se mantuvo presionado
    val products = remember(vm.query, vm.category, vm.ticket.done) { vm.shown() }
    val inCart = vm.inCart
    val scan = rememberProductScanner(stringResource(R.string.scanner_point_at_barcode), beep = true, vm::onScanned)

    vm.weighing?.let { p ->
        QuantityDialog("${p.title} · ${Money.format(p.priceCents)}/kg", "1", true, onDismiss = { vm.weighing = null }) { q -> vm.add(p, q) }
    }
    detail?.let { p -> ProductSheet(p, rememberPhoto(p, vm::photo), onDismiss = { detail = null }) { q -> vm.add(p, q); detail = null } }
    if (vm.paying) PayDialog(vm.total, onDismiss = { vm.paying = false }, onPaid = { showTicket = false; vm.pay(it) })
    if (vm.openingDrawer) OpenDrawerDialog(user, { vm.openingDrawer = false }) { vm.openingDrawer = false; vm.paying = true }
    vm.ticket.done?.let { t -> SaleDoneDialog(t, vm.ticket.canPrint, vm.ticket.busy, vm.ticket.error, { vm.ticket.print(vm.viewModelScope) }, vm.ticket::close) }
    BackHandler(showTicket || searching) { if (searching) { vm.onQuery(""); searching = false } else showTicket = false }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().imePadding()) {
            // Arriba lo que más se toca: ver el ticket y cobrar, grandes.
            Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PosButton(if (showTicket) stringResource(R.string.common_show_products) else stringResource(R.string.common_ticket, vm.count), Kind.Plain,
                    Modifier.weight(1f).height(64.dp), if (showTicket) R.drawable.ic_package else R.drawable.ic_shopping_cart) { showTicket = !showTicket }
                Button(onClick = vm::charge, enabled = draft.lines.isNotEmpty(), modifier = Modifier.weight(1.2f).height(64.dp),
                    shape = RoundedCornerShape(6.dp), colors = ButtonDefaults.buttonColors(containerColor = PosSuccess, contentColor = Color.White,
                        disabledContainerColor = PosBorder, disabledContentColor = PosMuted)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.sell_charge_caps), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(Money.format(vm.total), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (showTicket) TicketView(user, vm, Modifier.weight(1f))
            else {
                // Alto fijo: al buscar, la barra no crece ni empuja los productos.
                Row(Modifier.fillMaxWidth().height(60.dp).background(PosSurface).padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (searching) OutlinedTextField(vm.query, vm::onQuery, Modifier.weight(1f), singleLine = true,
                        placeholder = { Text(stringResource(R.string.sell_name_or_code)) }, shape = RoundedCornerShape(6.dp))
                    else Chips(listOf("") + vm.categories, vm.category, Modifier.weight(1f), { it.ifEmpty { stringResource(R.string.sell_all) } }) { vm.category = it }
                    if (searching) IconButton(onClick = { vm.onQuery(""); searching = false }) { Text("✕", color = PosMuted, fontSize = 20.sp) }
                    else IconButton(onClick = { searching = true }) { Icon(painterResource(R.drawable.ic_search), stringResource(R.string.common_search), Modifier.size(24.dp)) }
                    IconButton(onClick = scan) { Icon(painterResource(R.drawable.ic_barcode), stringResource(R.string.common_scan), Modifier.size(28.dp), tint = PosGreen) }
                }
                HorizontalDivider(color = PosBorder)
                if (products.isEmpty()) Text(if (vm.query.isBlank() && vm.category.isEmpty()) stringResource(R.string.sell_no_products_yet) else stringResource(R.string.sell_no_products_match),
                    color = PosMuted, modifier = Modifier.padding(16.dp))
                // La búsqueda se queda al agregar: se pueden agregar varios. Mantener presionado: ver todo del producto.
                if (vm.asList) LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(products, key = { it.id }) { p -> ProductRow(p, rememberPhoto(p, vm::photo), inCart[p.id], { vm.add(p) }) { detail = p } }
                } else LazyVerticalGrid(GridCells.Adaptive(108.dp), Modifier.weight(1f), contentPadding = PaddingValues(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(products, key = { it.id }) { p -> ProductTile(p, rememberPhoto(p, vm::photo), inCart[p.id], { vm.add(p) }) { detail = p } }
                }
            }
        }
        ToastHost(vm.message, onGone = { vm.message = null }, modifier = Modifier.align(Alignment.TopCenter))
    }
}

/** El ticket: cliente, renglones con − / +, descuento y quitar; vale, pedido y vaciar. Lo que tiene candado pide autorización. */
@Composable
private fun TicketView(user: LocalUser, vm: SellViewModel, modifier: Modifier) {
    val authorize = rememberAuthorizer(user)
    val draft = vm.draft
    var pickCustomer by remember { mutableStateOf(false) }
    var pickForOrder by remember { mutableStateOf(false) }
    var custom by remember { mutableStateOf(false) }
    var voucher by remember { mutableStateOf(false) }
    var emptying by remember { mutableStateOf(false) }
    val lines = vm.cart
    val canCancel = user.role.has(Perm.CANCEL)
    val removeAction = stringResource(R.string.sell_remove_action); val lowerAction = stringResource(R.string.sell_lower_action)
    val emptyAction = stringResource(R.string.sell_empty_ticket); val discountAction = stringResource(R.string.sell_give_discount)

    fun changeQty(i: Int, q: Double) { // bajar cantidades es como quitar: con el mismo permiso
        val l = draft.lines[i]
        if (q >= l.qty) vm.setQty(i, q) else authorize(Perm.CANCEL, "$lowerAction: ${l.title}") { if (q <= 0) vm.remove(i) else vm.setQty(i, q) }
    }
    vm.editing?.let { i ->
        draft.lines.getOrNull(i)?.let { l -> QuantityDialog(l.title, formatQty(l.qty), l.byWeight, onDismiss = { vm.editing = null }) { q -> vm.editing = null; changeQty(i, q) } }
    }
    vm.discounting?.let { i -> lines.getOrNull(i)?.let { l -> DiscountDialog(l, { vm.discounting = null }) { vm.setDiscount(i, it) } } }
    if (pickCustomer) CustomerPicker({ pickCustomer = false }) { pickCustomer = false; vm.setCustomer(it) }
    if (pickForOrder) CustomerPicker({ pickForOrder = false }, allowNone = false) { c -> pickForOrder = false; c?.let(vm::saveOrder) }
    if (custom) CustomItemDialog({ custom = false }) { custom = false; vm.addCustom(it) }
    if (voucher) VoucherCodeDialog({ voucher = false }) { voucher = false; vm.useVoucher(it) }
    if (emptying) ConfirmDialog(stringResource(R.string.sell_empty_confirm), emptyAction, { emptying = false }) { emptying = false; authorize(Perm.CANCEL, emptyAction) { draft.clear() } }

    Panel(modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                PosButton(draft.customer?.let { it.name + if (it.discount > 0) " (−${formatQty(it.discount)}%)" else "" } ?: stringResource(R.string.sell_no_customer),
                    Kind.Customer, Modifier.fillMaxWidth().padding(10.dp), R.drawable.ic_user) { pickCustomer = true }
                if (draft.orderId > 0) Text(stringResource(R.string.orders_charging, draft.orderId), Modifier.padding(horizontal = 12.dp), fontWeight = FontWeight.Bold)
                if (lines.isEmpty()) Text(stringResource(R.string.sell_empty_ticket_hint), color = PosMuted, modifier = Modifier.padding(12.dp))
            }
            items(lines.size) { i ->
                TicketRow(lines[i], i, canCancel, user.role.has(Perm.DISCOUNT), onQty = { vm.editing = i }, onStep = { changeQty(i, lines[i].qty + it) },
                    onDiscount = { authorize(Perm.DISCOUNT, "$discountAction: ${lines[i].title}") { vm.discounting = i } },
                    onRemove = { authorize(Perm.CANCEL, "$removeAction: ${lines[i].title}") { vm.remove(i) } })
                HorizontalDivider(color = PosBorder)
            }
            item {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val off = lines.sumOf { it.discountCents }
                    if (off > 0) Text(stringResource(R.string.sell_subtotal, Money.format(lines.sumOf { it.grossCents }), Money.format(off)), color = PosMuted)
                    draft.voucher?.let { v ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${stringResource(R.string.vouchers_one)} ${v.code}", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                            PosButton(stringResource(R.string.common_remove), Kind.Plain) { draft.voucher = null }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PosButton(stringResource(R.string.vouchers_one), Kind.Plain, Modifier.weight(1f), R.drawable.ic_ticket, lines.isNotEmpty() && draft.voucher == null) { voucher = true }
                        PosButton(stringResource(R.string.orders_custom_item), Kind.Plain, Modifier.weight(1f), R.drawable.ic_plus) { custom = true }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (draft.orderId == 0L) PosButton(stringResource(R.string.orders_create), Kind.Order, Modifier.weight(1f), R.drawable.ic_clipboard_list, lines.isNotEmpty()) { pickForOrder = true }
                        if (canCancel) PosButton(emptyAction, Kind.Danger, Modifier.weight(1f), R.drawable.ic_trash, lines.isNotEmpty()) { emptying = true }
                    }
                }
            }
        }
    }
}

@Composable
private fun TicketRow(l: CartLine, index: Int, canCancel: Boolean, canDiscount: Boolean, onQty: () -> Unit, onStep: (Double) -> Unit, onDiscount: () -> Unit, onRemove: () -> Unit) =
    Column(Modifier.background(if (index % 2 == 1) PosAlt else PosSurface).padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 4.dp)) {
        Row(Modifier.padding(end = 8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(l.title, fontWeight = FontWeight.Bold)
                if (l.details.isNotEmpty()) Text(l.details, color = PosMuted, fontSize = 13.sp)
                Text("${Money.format(l.priceCents)}/${stringResource(if (l.byWeight) R.string.unit_kg else R.string.unit_piece)}" +
                    if (l.discountCents > 0) " · −${Money.format(l.discountCents)}" else "", color = if (l.discountCents > 0) PosError else PosMuted, fontSize = 13.sp)
            }
            Text(if (l.productId == 0L && l.priceCents == 0L) stringResource(R.string.orders_to_agree) else Money.format(l.totalCents), fontWeight = FontWeight.Bold, fontSize = 17.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!l.byWeight && canCancel) IconButton(onClick = { onStep(-1.0) }) { Text("−", color = PosError, fontSize = 26.sp, fontWeight = FontWeight.Bold) }
            Text("${formatQty(l.qty)} ${stringResource(l.unit)}", Modifier.clickable(onClickLabel = stringResource(R.string.common_quantity), onClick = onQty)
                .padding(horizontal = 8.dp, vertical = 12.dp), fontWeight = FontWeight.Bold)
            if (!l.byWeight) IconButton(onClick = { onStep(1.0) }) { Text("+", color = PosGreen, fontSize = 26.sp, fontWeight = FontWeight.Bold) }
            Box(Modifier.weight(1f))
            if (canDiscount && l.priceCents > 0) IconButton(onClick = onDiscount) { Icon(painterResource(R.drawable.ic_discount), stringResource(R.string.sell_discount), Modifier.size(22.dp), tint = PosMuted) }
            if (canCancel) IconButton(onClick = onRemove) { Icon(painterResource(R.drawable.ic_trash), stringResource(R.string.common_remove), Modifier.size(22.dp), tint = PosError) }
        }
    }
