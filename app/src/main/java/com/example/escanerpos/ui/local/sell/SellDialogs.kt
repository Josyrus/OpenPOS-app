package com.example.escanerpos.ui.local.sell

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
import com.example.escanerpos.domain.Money
import com.example.escanerpos.domain.parseQuantity
import com.example.escanerpos.domain.model.Ticket
import com.example.escanerpos.ui.components.Field
import com.example.escanerpos.ui.components.HideNavigationBar
import com.example.escanerpos.ui.theme.PosError
import com.example.escanerpos.ui.theme.PosGreen
import com.example.escanerpos.ui.theme.PosGreenDark

@Composable
fun QuantityDialog(title: String, initial: String, byWeight: Boolean, onDismiss: () -> Unit,
                           onRemove: (() -> Unit)? = null, onConfirm: (Double) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val q = parseQuantity(text, byWeight)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Field(text, { text = it }, if (byWeight) "Kilos (ej. 0.250)" else "Piezas", KeyboardType.Decimal) },
        confirmButton = { HideNavigationBar(); Button(onClick = { onConfirm(q!!) }, enabled = q != null,
            colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text("Aceptar") } },
        dismissButton = {
            Row {
                onRemove?.let { TextButton(onClick = it) { Text("Quitar", color = PosError) } }
                TextButton(onClick = onDismiss) { Text("Cancelar") }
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
        title = { Text("Cobrar ${Money.format(totalCents)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(text, { text = it }, "Efectivo recibido", KeyboardType.Decimal)
                TextButton(onClick = { text = Money.format(totalCents).removePrefix("$") }) { Text("Pago exacto") }
                if (enough) Text("Cambio: ${Money.format(received!! - totalCents)}", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                else if (received != null) Text("Falta ${Money.format(totalCents - received)}", color = PosError)
            }
        },
        confirmButton = { HideNavigationBar(); Button(onClick = { onPaid(received!!) }, enabled = enough,
            colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text("Cobrar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Venta guardada: el cambio en grande y, si hay impresora, imprimir el ticket. */
@Composable
fun SaleDoneDialog(t: Ticket, canPrint: Boolean, printing: Boolean, printError: String?, onPrint: () -> Unit, onDismiss: () -> Unit) =
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Venta ${t.saleId} guardada") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Total: ${Money.format(t.totalCents)}")
                Text("Cambio: ${Money.format(t.changeCents)}", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                printError?.let { Text(it, color = PosError, fontSize = 13.sp) }
            }
        },
        confirmButton = { HideNavigationBar(); TextButton(onClick = onDismiss) { Text("Listo") } },
        dismissButton = {
            if (canPrint) TextButton(enabled = !printing, onClick = onPrint) { Text(if (printing) "Imprimiendo…" else "Imprimir ticket") }
        },
    )
