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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment
import com.josyrus.openpos.ui.components.Thumb

/** Editar desde el teléfono (modo extensión): datos básicos y foto. Lo guarda el POS, que vuelve a revisar el permiso. */
@Composable
fun EditProductDialog(p: ProductInfo, busy: Boolean, onDismiss: () -> Unit, onPhoto: () -> Unit,
                      onSave: (title: String, price: Double, category: String, active: Boolean) -> Unit) {
    var title by remember { mutableStateOf(p.title) }
    var price by remember { mutableStateOf("%.2f".format(java.util.Locale.US, p.price)) }
    var category by remember { mutableStateOf(p.category) }
    var active by remember { mutableStateOf(p.active) }
    val priceValue = price.replace(',', '.').replace("$", "").trim().toDoubleOrNull()
    val valid = title.isNotBlank() && priceValue != null && priceValue > 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.common_edit_product)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Thumb(p.thumb, 96)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(p.code, color = PosMuted, fontSize = 13.sp)
                        OutlinedButton(onClick = onPhoto, enabled = !busy, shape = RoundedCornerShape(6.dp)) {
                            Text(if (p.thumb == null) stringResource(R.string.common_take_photo) else stringResource(R.string.common_change_photo))
                        }
                    }
                }
                OutlinedTextField(title, { title = it }, label = { Text(stringResource(R.string.common_name)) }, singleLine = true, shape = RoundedCornerShape(6.dp))
                OutlinedTextField(price, { price = it }, label = { Text(if (p.soldByWeight) stringResource(R.string.common_price_per_kilo) else stringResource(R.string.common_price)) },
                    singleLine = true, shape = RoundedCornerShape(6.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(category, { category = it }, label = { Text(stringResource(R.string.common_category_optional)) }, singleLine = true,
                    shape = RoundedCornerShape(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.common_active_product), Modifier.weight(1f))
                    Switch(checked = active, onCheckedChange = { active = it })
                }
                Text(stringResource(R.string.scan_photo_hint), fontSize = 13.sp, color = PosMuted)
            }
        },
        confirmButton = { HideNavigationBar();
            Button(onClick = {
                onSave(title, priceValue!!, category, active)
            }, enabled = valid && !busy, colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}
