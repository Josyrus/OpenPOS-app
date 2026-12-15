package com.example.escanerpos.ui.pc.scan

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.escanerpos.domain.pc.ProductInfo
import com.example.escanerpos.ui.components.HideNavigationBar
import com.example.escanerpos.ui.theme.PosGreen
import com.example.escanerpos.ui.theme.PosMuted
import com.example.escanerpos.domain.pc.formatPcQty
import com.example.escanerpos.ui.common.ScreenScope
import com.example.escanerpos.ui.printers.LabelPrintRow

/** Confirma la acción sobre el producto escaneado; la cantidad va en piezas o gramos, como en el POS. */
@Composable
fun ActionDialog(mode: ScanMode, p: ProductInfo, onDismiss: () -> Unit, onConfirm: (qty: String, reason: String, sale: String) -> Unit) {
    var qty by remember { mutableStateOf("1") }
    var reason by remember { mutableStateOf("") }
    var sale by remember { mutableStateOf("") }
    val qtyValue = qty.replace(',', '.').toDoubleOrNull()
    val valid = mode == ScanMode.Label || (qtyValue != null && qtyValue > 0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(when (mode) { ScanMode.Stock -> "Agregar a inventario"; ScanMode.Refund -> "Devolución"
            ScanMode.Label -> "Etiqueta"; else -> "Foto del producto" }) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(p.title, fontWeight = FontWeight.Bold)
                Text("Existencias: ${formatPcQty(p.stock)} ${p.unit}", color = PosMuted)
                if (mode == ScanMode.Label) {
                    Text(p.priceText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    ScreenScope("label-${p.code}") { LabelPrintRow(p.title, p.priceText, p.code) }
                }
                if (mode != ScanMode.Label) {
                    OutlinedTextField(
                        value = qty, onValueChange = { qty = it },
                        label = { Text(if (p.soldByWeight) "Cantidad (gramos)" else "Cantidad (piezas)") },
                        singleLine = true, shape = RoundedCornerShape(6.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }
                if (mode == ScanMode.Refund) {
                    OutlinedTextField(
                        value = reason, onValueChange = { reason = it },
                        label = { Text("Motivo (opcional)") }, shape = RoundedCornerShape(6.dp),
                    )
                    OutlinedTextField(
                        value = sale, onValueChange = { sale = it.filter(Char::isDigit) },
                        label = { Text("No. de venta (opcional)") }, singleLine = true, shape = RoundedCornerShape(6.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                if (mode != ScanMode.Label)
                    Text("Queda registrado a nombre de ${p.user} (sesión abierta en el POS).", fontSize = 13.sp, color = PosMuted)
            }
        },
        confirmButton = { HideNavigationBar();
            if (mode == ScanMode.Label) TextButton(onClick = onDismiss) { Text("Listo") }
            else Button(
                onClick = { onConfirm(qtyValue?.toString().orEmpty(), reason.trim(), sale) },
                enabled = valid,
                colors = ButtonDefaults.buttonColors(containerColor = PosGreen),
            ) { Text(when (mode) { ScanMode.Stock -> "Agregar"; ScanMode.Refund -> "Registrar"; else -> "Tomar foto" }) }
        },
        dismissButton = { if (mode != ScanMode.Label) TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
