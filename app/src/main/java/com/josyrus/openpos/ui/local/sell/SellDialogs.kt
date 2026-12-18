package com.josyrus.openpos.ui.local.sell

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.parseQuantity
import com.josyrus.openpos.domain.model.Ticket
import com.josyrus.openpos.ui.components.Field
import com.josyrus.openpos.ui.components.HideNavigationBar
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosGreen
import com.josyrus.openpos.ui.theme.PosGreenDark

@Composable
fun QuantityDialog(title: String, initial: String, byWeight: Boolean, onDismiss: () -> Unit,
                           onRemove: (() -> Unit)? = null, onConfirm: (Double) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val q = parseQuantity(text, byWeight)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Field(text, { text = it }, if (byWeight) stringResource(R.string.sell_kilos_example) else stringResource(R.string.sell_pieces), KeyboardType.Decimal) },
        confirmButton = { HideNavigationBar(); Button(onClick = { onConfirm(q!!) }, enabled = q != null,
            colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text(stringResource(R.string.sell_ok)) } },
        dismissButton = {
            Row {
                onRemove?.let { TextButton(onClick = it) { Text(stringResource(R.string.common_remove), color = PosError) } }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
            }
        },
    )
}

@Composable
fun PayDialog(totalCents: Long, onDismiss: () -> Unit, onPaid: (receivedCents: Long) -> Unit) {
    var text by remember { mutableStateOf("") }
    val received = Money.parse(text)
    val enough = received != null && received >= totalCents
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sell_charge_amount, Money.format(totalCents))) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(text, { text = it }, stringResource(R.string.sell_cash_received), KeyboardType.Decimal)
                TextButton(onClick = { text = Money.format(totalCents).removePrefix("$") }) { Text(stringResource(R.string.sell_exact_amount)) }
                if (enough) Text(stringResource(R.string.sell_change, Money.format(received!! - totalCents)), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                else if (received != null) Text(stringResource(R.string.sell_missing, Money.format(totalCents - received)), color = PosError)
            }
        },
        confirmButton = { HideNavigationBar(); Button(onClick = { onPaid(received!!) }, enabled = enough,
            colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text(stringResource(R.string.sell_charge_button)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/** Venta guardada: el cambio en grande y, si hay impresora, imprimir el ticket. */
@Composable
fun SaleDoneDialog(t: Ticket, canPrint: Boolean, printing: Boolean, printError: String?, onPrint: () -> Unit, onDismiss: () -> Unit) =
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sell_sale_saved, t.saleId)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.sell_total, Money.format(t.totalCents)))
                Text(stringResource(R.string.sell_change, Money.format(t.changeCents)), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                printError?.let { Text(it, color = PosError, fontSize = 13.sp) }
            }
        },
        confirmButton = { HideNavigationBar(); TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_done)) } },
        dismissButton = {
            if (canPrint) TextButton(enabled = !printing, onClick = onPrint) { Text(if (printing) stringResource(R.string.common_printing) else stringResource(R.string.sell_print_receipt)) }
        },
    )
