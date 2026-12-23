package com.josyrus.openpos.ui.local.orders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.josyrus.openpos.R
import com.josyrus.openpos.data.local.CustomerRepository
import com.josyrus.openpos.data.local.OrderRepository
import com.josyrus.openpos.device.printer.PrintService
import com.josyrus.openpos.device.printer.PrinterSettings
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.formatQty
import com.josyrus.openpos.domain.model.Order
import com.josyrus.openpos.domain.model.OrderItem
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.Chips
import com.josyrus.openpos.ui.components.ConfirmDialog
import com.josyrus.openpos.ui.components.Field
import com.josyrus.openpos.ui.components.Kind
import com.josyrus.openpos.ui.components.ListRow
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.components.PosButton
import com.josyrus.openpos.ui.components.PosDialog
import com.josyrus.openpos.ui.local.SaleDraft
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosMuted
import kotlinx.coroutines.launch

class OrdersViewModel(private val draft: SaleDraft, private val orders: OrderRepository, private val customers: CustomerRepository,
                      private val printing: PrintService, private val printerSettings: PrinterSettings) : ViewModel() {
    var status by mutableStateOf("pendiente")
        private set
    var list by mutableStateOf(orders.list(status))
        private set
    var open by mutableStateOf<Order?>(null)
    var printError by mutableStateOf<String?>(null)
        private set
    val canPrint get() = printerSettings.receiptPrinter.isNotEmpty()
    /** Hay otra venta a medias: no se mezcla con el pedido. */
    val busy get() = draft.lines.isNotEmpty()

    fun show(s: String) { status = s; list = orders.list(s) }
    private fun reload() { list = orders.list(status); open = open?.let { orders.find(it.id) } }
    fun setPrice(i: OrderItem, cents: Long) { open?.let { orders.setPrice(it.id, i.id, cents) }; reload() }
    fun cancel(o: Order) { orders.cancel(o.id); open = null; reload() }

    /** Pasa el pedido al ticket de Ventas, con los precios ya acordados. */
    fun charge(o: Order) {
        draft.clear()
        draft.lines = o.items.map { it.toCart() }
        draft.customer = customers.find(o.customerId)
        draft.orderId = o.id
    }
    fun print(o: Order) { viewModelScope.launch { printError = printing.printOrder(o) } }
}

/** Pedidos y cotizaciones: ver qué pidió el cliente, acordar precios, cobrar en Ventas o cancelar. */
@Composable
fun OrdersScreen(draft: SaleDraft, onCharge: () -> Unit) {
    val vm = appViewModel { OrdersViewModel(draft, it.orders, it.customers, it.printing, it.printerSettings) }
    val labels = mapOf("pendiente" to R.string.orders_pending, "completado" to R.string.orders_completed, "cancelado" to R.string.orders_cancelled)
    vm.open?.let { OrderDialog(vm, it) { vm.charge(it); onCharge() } }
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Chips(labels.keys.toList(), vm.status, label = { stringResource(labels.getValue(it)) }, onPick = vm::show)
        Text(stringResource(R.string.orders_hint), color = PosMuted, fontSize = 13.sp)
        Panel(Modifier.weight(1f).fillMaxWidth()) {
            if (vm.list.isEmpty()) Text(stringResource(R.string.orders_none), Modifier.padding(14.dp), color = PosMuted)
            LazyColumn {
                itemsIndexed(vm.list, key = { _, o -> o.id }) { i, o ->
                    ListRow("#${o.id} · ${o.customer}", "${o.date.take(16)} · ${stringResource(if (o.isQuote) R.string.orders_quote else R.string.orders_one)}\n" +
                        o.items.joinToString { "${formatQty(it.qty)} × ${it.title}" }, Money.format(o.totalCents), index = i) { vm.open = o }
                }
            }
        }
    }
}

@Composable
private fun OrderDialog(vm: OrdersViewModel, o: Order, onCharge: () -> Unit) {
    var pricing by remember { mutableStateOf<OrderItem?>(null) }
    var cancelling by remember { mutableStateOf(false) }
    pricing?.let { i -> return PriceDialog(i, { pricing = null }) { pricing = null; vm.setPrice(i, it) } }
    if (cancelling) return ConfirmDialog(stringResource(R.string.orders_cancel_confirm, o.id, o.customer), stringResource(R.string.orders_cancel), { cancelling = false }) { vm.cancel(o) }
    PosDialog(stringResource(if (o.isQuote) R.string.orders_quote else R.string.orders_one) + " #${o.id}", { vm.open = null }) {
        Text("${o.customer} · ${o.phone}\n${o.date.take(16)} · ${o.seller}", color = PosMuted)
        val pending = o.status == "pendiente"
        o.items.forEachIndexed { n, i ->
            val editable = pending && i.productId == 0L
            ListRow("${formatQty(i.qty)} × ${i.title}", i.details, if (i.pricePending) stringResource(R.string.orders_to_agree) else Money.format(i.toCart().totalCents),
                index = n, onClick = if (editable) ({ pricing = i }) else null)
        }
        Text(stringResource(R.string.sell_total, Money.format(o.totalCents)), fontWeight = FontWeight.Bold, fontSize = 18.sp)
        if (o.saleId > 0) Text(stringResource(R.string.sell_sale_saved, o.saleId), color = PosMuted)
        if (pending) {
            if (o.isQuote) Text(stringResource(R.string.orders_price_hint), color = PosMuted, fontSize = 13.sp)
            else if (vm.busy) Text(stringResource(R.string.orders_other_sale), color = PosError, fontSize = 13.sp)
            else PosButton(stringResource(R.string.orders_charge), Kind.Success, Modifier.fillMaxWidth(), R.drawable.ic_shopping_cart) { vm.open = null; onCharge() }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (vm.canPrint) PosButton(stringResource(R.string.common_print), Kind.Plain, icon = R.drawable.ic_printer) { vm.print(o) }
            if (pending) PosButton(stringResource(R.string.orders_cancel), Kind.Danger) { cancelling = true }
        }
        vm.printError?.let { Text(it, color = PosError, fontSize = 13.sp) }
    }
}

@Composable
private fun PriceDialog(i: OrderItem, onDismiss: () -> Unit, onSave: (Long) -> Unit) {
    var text by remember { mutableStateOf("") }
    val cents = Money.parse(text)?.takeIf { it > 0 }
    PosDialog(i.title, onDismiss, stringResource(R.string.common_save), cents != null, onConfirm = { onSave(cents!!) }) {
        Field(text, { text = it }, stringResource(R.string.orders_agreed_price), KeyboardType.Decimal)
    }
}
