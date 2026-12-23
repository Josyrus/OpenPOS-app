package com.josyrus.openpos.ui.local.sell

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.R
import com.josyrus.openpos.device.printer.QrCode
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Payment
import com.josyrus.openpos.ui.common.appContainer
import com.josyrus.openpos.ui.components.Chips
import com.josyrus.openpos.ui.components.Field
import com.josyrus.openpos.ui.components.Kind
import com.josyrus.openpos.ui.components.PosDialog
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosGreenDark
import com.josyrus.openpos.ui.theme.PosMuted

/** Nombre de cada medio de pago, en el orden del POS. */
fun payLabel(method: String) = when (method) {
    Payment.CARD -> R.string.pay_card
    Payment.TRANSFER -> R.string.pay_transfer
    Payment.VALES -> R.string.pay_vales
    Payment.MIXED -> R.string.pay_mixed
    "vale" -> R.string.vouchers_one
    else -> R.string.pay_cash
}

/** Cobrar: efectivo con su cambio, tarjeta, transferencia (con la CLABE y el QR de CoDi), vales o mixto. */
@Composable
fun PayDialog(totalCents: Long, onDismiss: () -> Unit, onPaid: (Payment) -> Unit) {
    val settings = appContainer().settings
    var method by remember { mutableStateOf(Payment.CASH) }
    var received by remember { mutableStateOf("") }
    var card by remember { mutableStateOf("") }
    var transfer by remember { mutableStateOf("") }
    var vales by remember { mutableStateOf("") }
    fun cents(text: String) = if (text.isBlank()) 0 else Money.parse(text)
    val parts = if (method == Payment.VALES) listOf(0, 0, cents(vales)) else listOf(cents(card), cents(transfer), cents(vales))
    val partial = method == Payment.VALES || method == Payment.MIXED
    val sum = parts.sumOf { it ?: 0 }
    // Los vales no dan cambio: si suman más que el total, lo cubren y el sobrante se pierde.
    val valesPart = parts[2]?.let { if (method == Payment.VALES) minOf(it, totalCents) else it } ?: 0
    val cash = if (partial) totalCents - (parts[0] ?: 0) - (parts[1] ?: 0) - valesPart else if (method == Payment.CASH) totalCents else 0
    // Sin escribir lo recibido, es pago exacto.
    val got = if (cash <= 0) 0 else if (received.isBlank()) cash else Money.parse(received)
    val payment = when {
        !partial -> Payment.full(method, totalCents).copy(receivedCents = got ?: -1)
        parts.any { it == null } -> null
        else -> Payment(method, parts[0]!!, parts[1]!!, valesPart, got ?: -1)
    }?.takeIf { it.valid(totalCents) }

    PosDialog(stringResource(R.string.sell_charge_amount, Money.format(totalCents)), onDismiss, stringResource(R.string.sell_charge_button), payment != null,
        Kind.Success, { payment?.let(onPaid) }) {
        Text(stringResource(R.string.pay_how), color = PosMuted)
        Chips(Payment.METHODS, method, label = { stringResource(payLabel(it)) }, wrap = true) { method = it }
        if (method == Payment.MIXED) {
            Field(card, { card = it }, stringResource(R.string.pay_card), KeyboardType.Decimal)
            Field(transfer, { transfer = it }, stringResource(R.string.pay_transfer), KeyboardType.Decimal)
        }
        if (partial) Field(vales, { vales = it }, stringResource(R.string.pay_vales), KeyboardType.Decimal)
        if (method == Payment.TRANSFER || method == Payment.MIXED && (parts[1] ?: 0) > 0) TransferInfo(settings::get)
        if (partial && cash < 0) Text(stringResource(R.string.pay_over_total, Money.format(-cash)), color = PosError)
        if (method == Payment.VALES && sum > totalCents) Text(stringResource(R.string.pay_vales_no_change, Money.format(sum - totalCents)), color = PosError)
        if (partial && cash > 0) Text(stringResource(R.string.pay_rest_in_cash, Money.format(cash)), fontWeight = FontWeight.Bold)
        if (cash > 0) {
            Field(received, { received = it }, stringResource(R.string.sell_cash_received), KeyboardType.Decimal)
            // Billetes con los que casi siempre se paga.
            Row { listOf(50, 100, 200, 500).filter { it * 100L > cash }.take(3).forEach { b -> TextButton(onClick = { received = "$b" }) { Text("$$b") } } }
            if (got != null && got >= cash) Text(stringResource(R.string.sell_change, Money.format(got - cash)), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
            else if (got != null) Text(stringResource(R.string.sell_missing, Money.format(cash - got)), color = PosError)
        }
    }
}

/** Los datos para que el cliente transfiera (Ajustes › Pagos). */
@Composable
private fun TransferInfo(get: (String) -> String) {
    val clabe = get("transfer_clabe"); val codi = get("codi")
    if (clabe.isEmpty() && codi.isEmpty()) return Text(stringResource(R.string.pay_no_transfer_info), color = PosMuted)
    SelectionContainer {
        Text(listOf(clabe, get("transfer_holder"), get("transfer_bank")).filter { it.isNotEmpty() }.joinToString("\n"), fontWeight = FontWeight.Bold)
    }
    if (codi.isNotEmpty()) {
        Image(remember(codi) { QrCode.bitmap(codi).asImageBitmap() }, stringResource(R.string.pay_codi_qr), Modifier.size(200.dp))
        Text(stringResource(R.string.pay_codi_hint), color = PosMuted, fontSize = 13.sp)
    }
    Text(stringResource(R.string.pay_transfer_confirm), color = PosMuted, fontSize = 13.sp)
}

/** Caja cerrada desde el último corte: se cuenta el dinero que hay para poder cobrar. */
@Composable
fun OpenDrawerDialog(user: LocalUser, onDismiss: () -> Unit, onOpened: () -> Unit) {
    val c = appContainer()
    var text by remember { mutableStateOf("") }
    val cents = Money.parse(text)
    PosDialog(stringResource(R.string.cut_open_drawer), onDismiss, stringResource(R.string.cut_open_drawer), cents != null, Kind.Success, {
        c.cashCuts.move(user, "apertura", cents!!, "")
        c.telegram.notify(c.strings(R.string.cut_opening), user.fullName, Money.format(cents))
        onOpened()
    }) {
        Text(stringResource(R.string.cut_closed_hint), color = PosMuted)
        Field(text, { text = it }, stringResource(R.string.cut_cash_in_drawer), KeyboardType.Decimal)
    }
}
