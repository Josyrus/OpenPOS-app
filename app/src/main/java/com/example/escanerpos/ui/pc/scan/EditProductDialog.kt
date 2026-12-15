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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment
import com.example.escanerpos.ui.components.Thumb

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
        title = { Text("Editar producto") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Thumb(p.thumb, 96)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(p.code, color = PosMuted, fontSize = 13.sp)
                        OutlinedButton(onClick = onPhoto, enabled = !busy, shape = RoundedCornerShape(6.dp)) {
                            Text(if (p.thumb == null) "Tomar foto" else "Cambiar foto")
                        }
                    }
                }
                OutlinedTextField(title, { title = it }, label = { Text("Nombre") }, singleLine = true, shape = RoundedCornerShape(6.dp))
                OutlinedTextField(price, { price = it }, label = { Text(if (p.soldByWeight) "Precio por kilo" else "Precio") },
                    singleLine = true, shape = RoundedCornerShape(6.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(category, { category = it }, label = { Text("Categoría (opcional)") }, singleLine = true,
                    shape = RoundedCornerShape(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Activo (se puede vender)", Modifier.weight(1f))
                    Switch(checked = active, onCheckedChange = { active = it })
                }
                Text("La foto se guarda en cuanto la tomas; lo demás al tocar Guardar.", fontSize = 13.sp, color = PosMuted)
            }
        },
        confirmButton = { HideNavigationBar();
            Button(onClick = {
                onSave(title, priceValue!!, category, active)
            }, enabled = valid && !busy, colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
