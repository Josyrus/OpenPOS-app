package com.josyrus.openpos.ui.pc.scan

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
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
import com.josyrus.openpos.domain.pc.ProductInfo
import com.josyrus.openpos.ui.components.HideNavigationBar
import com.josyrus.openpos.ui.theme.PosGreen
import com.josyrus.openpos.ui.theme.PosMuted
import com.josyrus.openpos.domain.pc.formatPcQty
import com.josyrus.openpos.ui.common.ScreenScope
import com.josyrus.openpos.ui.printers.LabelPrintRow

/** Confirma la acción sobre el producto escaneado; la cantidad va en piezas o gramos, como en el POS. */
@Composable
fun ActionDialog(mode: ScanMode, p: ProductInfo, onDismiss: () -> Unit, onConfirm: (qty: String, reason: String, sale: String) -> Unit) {
    var qty by remember { mutableStateOf("1") }
    var reason by remember { mutableStateOf("") }
    var sale by remember { mutableStateOf("") }
    val qtyValue = qty.replace(',', '.').toDoubleOrNull()
    // El POS exige el número de venta para devolver: valida contra lo vendido y reembolsa lo que se pagó.
    val valid = mode == ScanMode.Label || (qtyValue != null && qtyValue > 0 && (mode != ScanMode.Refund || sale.isNotEmpty()))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(when (mode) { ScanMode.Stock -> stringResource(R.string.scan_add_to_inventory); ScanMode.Refund -> stringResource(R.string.scan_return)
            ScanMode.Label -> stringResource(R.string.scan_label); else -> stringResource(R.string.scan_product_photo) }) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(p.title, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.scan_stock, "${formatPcQty(p.stock)} ${stringResource(p.unit)}"), color = PosMuted)
                if (mode == ScanMode.Label) {
                    Text(p.priceText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    ScreenScope("label-${p.code}") { LabelPrintRow(p.title, p.priceText, p.code) }
                }
                if (mode != ScanMode.Label) {
                    OutlinedTextField(
                        value = qty, onValueChange = { qty = it },
                        label = { Text(if (p.soldByWeight) stringResource(R.string.scan_quantity_grams) else stringResource(R.string.scan_quantity_pieces)) },
                        singleLine = true, shape = RoundedCornerShape(6.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }
                if (mode == ScanMode.Refund) {
                    OutlinedTextField(
                        value = reason, onValueChange = { reason = it },
                        label = { Text(stringResource(R.string.scan_reason_optional)) }, shape = RoundedCornerShape(6.dp),
                    )
                    OutlinedTextField(
                        value = sale, onValueChange = { sale = it.filter(Char::isDigit) },
                        label = { Text(stringResource(R.string.scan_sale_number)) }, singleLine = true, shape = RoundedCornerShape(6.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                if (mode != ScanMode.Label)
                    Text(stringResource(R.string.scan_recorded_under, p.user), fontSize = 13.sp, color = PosMuted)
            }
        },
        confirmButton = { HideNavigationBar();
            if (mode == ScanMode.Label) TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_done)) }
            else Button(
                onClick = { onConfirm(qtyValue?.toString().orEmpty(), reason.trim(), sale) },
                enabled = valid,
                colors = ButtonDefaults.buttonColors(containerColor = PosGreen),
            ) { Text(when (mode) { ScanMode.Stock -> stringResource(R.string.common_add); ScanMode.Refund -> stringResource(R.string.scan_register); else -> stringResource(R.string.common_take_photo) }) }
        },
        dismissButton = { if (mode != ScanMode.Label) TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}
