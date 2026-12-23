package com.josyrus.openpos.ui.local.sell

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.josyrus.openpos.R
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.formatQty
import com.josyrus.openpos.domain.model.CartLine
import com.josyrus.openpos.domain.model.Customer
import com.josyrus.openpos.domain.model.Ticket
import com.josyrus.openpos.domain.parseQuantity
import com.josyrus.openpos.store.rememberProductScanner
import com.josyrus.openpos.ui.common.appContainer
import com.josyrus.openpos.ui.components.Chips
import com.josyrus.openpos.ui.components.Field
import com.josyrus.openpos.ui.components.HideNavigationBar
import com.josyrus.openpos.ui.components.Kind
import com.josyrus.openpos.ui.components.ListRow
import com.josyrus.openpos.ui.components.PosButton
import com.josyrus.openpos.ui.components.PosDialog
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosGreenDark
import com.josyrus.openpos.ui.theme.PosMuted
import com.josyrus.openpos.ui.theme.PosSurface
import kotlin.math.roundToLong

@Composable
fun QuantityDialog(title: String, initial: String, byWeight: Boolean, onDismiss: () -> Unit, onConfirm: (Double) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val q = parseQuantity(text, byWeight)
    PosDialog(title, onDismiss, stringResource(R.string.sell_ok), q != null, onConfirm = { onConfirm(q!!) }) {
        Field(text, { text = it }, if (byWeight) stringResource(R.string.sell_kilos_example) else stringResource(R.string.sell_pieces), KeyboardType.Decimal)
    }
}

/** Descuento a mano para un renglón, en pesos o en porcentaje. Vacío o 0 regresa al descuento automático. */
@Composable
fun DiscountDialog(line: CartLine, onDismiss: () -> Unit, onConfirm: (Long?) -> Unit) {
    var percent by remember { mutableStateOf(true) }
    var text by remember { mutableStateOf("") }
    val cents = if (text.isBlank()) 0L else if (percent) text.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..100.0 }?.let { (line.grossCents * it / 100).roundToLong() }
        else Money.parse(text)
    val ok = cents != null && cents <= line.grossCents
    PosDialog(stringResource(R.string.sell_discount), onDismiss, stringResource(R.string.sell_ok), ok, Kind.Warning, { onConfirm(cents?.takeIf { it > 0 }) }) {
        Text("${line.title} · ${Money.format(line.grossCents)}", fontWeight = FontWeight.Bold)
        Chips(listOf(true, false), percent, label = { if (it) "%" else "$" }) { percent = it; text = "" }
        Field(text, { text = it }, stringResource(R.string.sell_discount_line), KeyboardType.Decimal)
        if (ok && cents!! > 0) Text("−${Money.format(cents)}", color = PosGreenDark, fontWeight = FontWeight.Bold)
    }
}

/** Elegir cliente (o público en general) buscando por nombre, teléfono o número. */
@Composable
fun CustomerPicker(onDismiss: () -> Unit, allowNone: Boolean = true, onPick: (Customer?) -> Unit) {
    val customers = appContainer().customers
    var query by remember { mutableStateOf("") }
    val list = remember(query) { customers.search(query) }
    AlertDialog(onDismissRequest = onDismiss, containerColor = PosSurface, title = { Text(stringResource(R.string.sell_choose_customer)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                item { Field(query, { query = it }, stringResource(R.string.common_search)) }
                if (allowNone && query.isEmpty()) item { ListRow(stringResource(R.string.sell_no_customer)) { onPick(null) } }
                if (list.isEmpty()) item { Text(stringResource(R.string.customers_none), color = PosMuted) }
                items(list, key = { it.id }) { c -> ListRow(c.name, c.phone, if (c.discount > 0) "−${formatQty(c.discount)}%" else "") { onPick(c) } }
            }
        },
        confirmButton = { HideNavigationBar(); TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } })
}

/** Lo que el cliente pide y no está registrado: qué es, cómo lo quiere y cuánto (0 = precio por acordar, sale como cotización). */
@Composable
fun CustomItemDialog(onDismiss: () -> Unit, onAdd: (CartLine) -> Unit) {
    var title by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("1") }
    var price by remember { mutableStateOf("") }
    val q = parseQuantity(qty, false)
    val cents = if (price.isBlank()) 0 else Money.parse(price)
    PosDialog(stringResource(R.string.orders_custom_item), onDismiss, stringResource(R.string.common_add), title.isNotBlank() && q != null && cents != null, onConfirm = {
        onAdd(CartLine(0, title.trim(), cents!!, false, q!!, details = details.trim()))
    }) {
        Field(title, { title = it.take(200) }, stringResource(R.string.orders_custom_what))
        Field(details, { details = it.take(500) }, stringResource(R.string.orders_custom_details))
        Field(qty, { qty = it }, stringResource(R.string.common_quantity), KeyboardType.Number)
        Field(price, { price = it }, stringResource(R.string.orders_custom_price), KeyboardType.Decimal)
        Text(stringResource(R.string.orders_custom_price_hint), color = PosMuted, fontSize = 13.sp)
    }
}

/** Venta guardada: el cambio en grande, compartir el ticket (WhatsApp, correo…) y, si hay impresora, imprimirlo. */
@Composable
fun SaleDoneDialog(t: Ticket, canPrint: Boolean, printing: Boolean, printError: String?, onPrint: () -> Unit, onDismiss: () -> Unit) =
    PosDialog(stringResource(R.string.sell_sale_saved, t.saleId), onDismiss, stringResource(R.string.common_done), kind = Kind.Success, onConfirm = onDismiss, cancel = false) {
        Text(stringResource(R.string.sell_total, Money.format(t.totalCents)))
        Text(stringResource(R.string.sell_change, Money.format(t.changeCents)), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
        printError?.let { Text(it, color = PosError, fontSize = 13.sp) }
        if (canPrint) Row(Modifier.fillMaxWidth()) {
            PosButton(stringResource(if (printing) R.string.common_printing else R.string.sell_print_receipt), Kind.Plain, Modifier.weight(1f), R.drawable.ic_printer, !printing, onPrint)
        }
        ShareTicketButton(t, Modifier.fillMaxWidth())
    }

/** Escribir o escanear el código de un vale de despensa. */
@Composable
fun VoucherCodeDialog(onDismiss: () -> Unit, onCode: (String) -> Unit) {
    var code by remember { mutableStateOf("") }
    val scan = rememberProductScanner(stringResource(R.string.scanner_point_at_barcode), beep = true, onCode)
    PosDialog(stringResource(R.string.vouchers_one), onDismiss, stringResource(R.string.sell_ok), code.isNotBlank(), onConfirm = { onCode(code) }) {
        Field(code, { code = it.uppercase().take(12) }, stringResource(R.string.vouchers_code))
        PosButton(stringResource(R.string.common_scan), Kind.Plain, Modifier.fillMaxWidth(), R.drawable.ic_barcode, onClick = scan)
    }
}
