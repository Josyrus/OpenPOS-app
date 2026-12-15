package com.example.escanerpos.ui.local.products

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.escanerpos.domain.Money
import com.example.escanerpos.domain.model.LocalUser
import com.example.escanerpos.ui.common.appViewModel
import com.example.escanerpos.ui.components.BigButton
import com.example.escanerpos.ui.components.Field
import com.example.escanerpos.ui.components.HideNavigationBar
import com.example.escanerpos.ui.components.Panel
import com.example.escanerpos.ui.components.Switchline
import com.example.escanerpos.ui.theme.PosError
import com.example.escanerpos.ui.theme.PosGreen
import com.example.escanerpos.ui.theme.PosGreenDark
import com.example.escanerpos.ui.theme.PosMuted
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.material3.Switch
import com.example.escanerpos.domain.model.LocalProduct
import com.example.escanerpos.ui.camera.rememberCameraCapture
import com.example.escanerpos.ui.common.ScreenScope
import com.example.escanerpos.ui.components.rememberImage
import com.example.escanerpos.ui.local.components.Badge
import com.example.escanerpos.ui.local.components.lastGrapheme
import com.example.escanerpos.ui.local.components.tint
import com.example.escanerpos.ui.printers.LabelPrintRow
import com.example.escanerpos.ui.scanner.BarcodeScan
import com.journeyapps.barcodescanner.ScanContract

/** Alta o edición de un producto, con foto, emoji y etiqueta. */

@Composable
fun ProductEditor(initial: LocalProduct, onClose: () -> Unit) {
    val vm = appViewModel { ProductEditorViewModel(initial, it.products) }
    val scanner = rememberLauncherForActivityResult(ScanContract()) { r -> r.contents?.let { vm.barcode = it } }
    val takePhoto = rememberCameraCapture("local.jpg", onResult = { saved, file -> if (saved) vm.onPhoto(file) },
        onDenied = { vm.error = "Sin permiso de cámara" })
    val title = vm.title
    val emoji = vm.emoji
    val byWeight = vm.byWeight
    val shownImage = vm.shownImage

    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if (initial.id == 0L) "Nuevo producto" else "Editar producto", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Field(vm.barcode, { vm.barcode = it.trim() }, "Código de barras", modifier = Modifier.weight(1f))
            OutlinedButton(onClick = { scanner.launch(BarcodeScan.product(beep = true)) }, shape = RoundedCornerShape(6.dp)) { Text("Escanear") }
        }
        Field(title, { vm.title = it }, "Nombre")
        // Categoría como en el POS: una existente o una nueva.
        Field(vm.category, { vm.category = it }, "Categoría (opcional)")
        OutlinedTextField(vm.description, { vm.description = it.take(300) }, label = { Text("Descripción (opcional)") }, minLines = 2, maxLines = 5,
            shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth(),
            supportingText = { Text("Se ve al mantener presionado el producto en Vender · ${vm.description.length}/300") })
        if (vm.categories.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            vm.categories.forEach { c -> OutlinedButton(onClick = { vm.category = c }, shape = RoundedCornerShape(16.dp)) { Text(c, fontSize = 13.sp) } }
        }
        Switchline("Se vende por peso (kg)", byWeight) { vm.byWeight = it }
        Field(vm.price, { vm.price = it }, if (byWeight) "Precio por kilo" else "Precio", KeyboardType.Decimal)
        Switchline("Llevar existencias", vm.trackStock) { vm.trackStock = it }
        if (vm.trackStock) Field(vm.stock, { vm.stock = it }, if (byWeight) "Existencias (kg)" else "Existencias (piezas)", KeyboardType.Decimal)
        Switchline("Activo (se puede vender)", vm.active) { vm.active = it }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            rememberImage(shownImage)?.let {
                Image(it, contentDescription = "Foto de $title", modifier = Modifier.size(96.dp))
            }
            if (shownImage == null) Badge(initial.copy(title = title, emoji = emoji), 96.dp,
                Modifier.size(96.dp).background(tint(initial.copy(title = title)), RoundedCornerShape(6.dp)))
            OutlinedButton(onClick = takePhoto, shape = RoundedCornerShape(6.dp)) { Text(if (shownImage == null) "Tomar foto" else "Cambiar foto") }
        }
        if (shownImage == null) OutlinedTextField(emoji, { vm.emoji = lastGrapheme(it.trim()) }, singleLine = true, shape = RoundedCornerShape(6.dp),
            label = { Text("Emoji (opcional)") }, modifier = Modifier.fillMaxWidth(),
            supportingText = { Text("Sin foto se ven las iniciales; con un emoji, se ve el emoji. Bórralo para volver a las iniciales.") })
        vm.error?.let { Text(it, color = PosError, fontSize = 13.sp) }
        // Etiqueta con lo que hay en pantalla, aunque aún no se guarde.
        ScreenScope("label-editor") { LabelPrintRow(title, vm.labelPrice, vm.barcode, enabled = vm.valid) }
        BigButton("Guardar", vm.valid) { if (vm.save()) onClose() }
        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Cancelar") }
    }
}
