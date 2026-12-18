package com.josyrus.openpos.ui.local.products

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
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
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.BigButton
import com.josyrus.openpos.ui.components.Field
import com.josyrus.openpos.ui.components.HideNavigationBar
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.components.Switchline
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosGreen
import com.josyrus.openpos.ui.theme.PosGreenDark
import com.josyrus.openpos.ui.theme.PosMuted
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.material3.Switch
import com.josyrus.openpos.domain.model.LocalProduct
import com.josyrus.openpos.ui.camera.rememberCameraCapture
import com.josyrus.openpos.ui.common.ScreenScope
import com.josyrus.openpos.ui.components.rememberImage
import com.josyrus.openpos.ui.local.components.Badge
import com.josyrus.openpos.ui.local.components.lastGrapheme
import com.josyrus.openpos.ui.local.components.tint
import com.josyrus.openpos.ui.printers.LabelPrintRow
import com.josyrus.openpos.ui.scanner.BarcodeScan
import com.journeyapps.barcodescanner.ScanContract

/** Alta o edición de un producto, con foto, emoji y etiqueta. */

@Composable
fun ProductEditor(initial: LocalProduct, onClose: () -> Unit) {
    val vm = appViewModel { ProductEditorViewModel(initial, it.products, it.strings) }
    val scanPrompt = stringResource(R.string.scanner_point_at_barcode)
    val scanner = rememberLauncherForActivityResult(ScanContract()) { r -> r.contents?.let { vm.barcode = it } }
    val noCamera = stringResource(R.string.common_no_camera_permission)
    val takePhoto = rememberCameraCapture("local.jpg", onResult = { saved, file -> if (saved) vm.onPhoto(file) },
        onDenied = { vm.error = noCamera })
    val title = vm.title
    val emoji = vm.emoji
    val byWeight = vm.byWeight
    val shownImage = vm.shownImage

    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if (initial.id == 0L) stringResource(R.string.products_new_product) else stringResource(R.string.common_edit_product), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Field(vm.barcode, { vm.barcode = it.trim() }, stringResource(R.string.products_barcode), modifier = Modifier.weight(1f))
            OutlinedButton(onClick = { scanner.launch(BarcodeScan.product(beep = true, scanPrompt)) }, shape = RoundedCornerShape(6.dp)) { Text(stringResource(R.string.common_scan)) }
        }
        Field(title, { vm.title = it }, stringResource(R.string.common_name))
        // Categoría como en el POS: una existente o una nueva.
        Field(vm.category, { vm.category = it }, stringResource(R.string.common_category_optional))
        OutlinedTextField(vm.description, { vm.description = it.take(300) }, label = { Text(stringResource(R.string.products_description_optional)) }, minLines = 2, maxLines = 5,
            shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth(),
            supportingText = { Text(stringResource(R.string.products_description_hint, vm.description.length)) })
        if (vm.categories.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            vm.categories.forEach { c -> OutlinedButton(onClick = { vm.category = c }, shape = RoundedCornerShape(16.dp)) { Text(c, fontSize = 13.sp) } }
        }
        Switchline(stringResource(R.string.products_sold_by_weight_kg), byWeight) { vm.byWeight = it }
        Field(vm.price, { vm.price = it }, if (byWeight) stringResource(R.string.common_price_per_kilo) else stringResource(R.string.common_price), KeyboardType.Decimal)
        Switchline(stringResource(R.string.products_track_stock), vm.trackStock) { vm.trackStock = it }
        if (vm.trackStock) Field(vm.stock, { vm.stock = it }, if (byWeight) stringResource(R.string.products_stock_kg) else stringResource(R.string.products_stock_pieces), KeyboardType.Decimal)
        Switchline(stringResource(R.string.common_active_product), vm.active) { vm.active = it }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            rememberImage(shownImage)?.let {
                Image(it, contentDescription = stringResource(R.string.products_photo_of, title), modifier = Modifier.size(96.dp))
            }
            if (shownImage == null) Badge(initial.copy(title = title, emoji = emoji), 96.dp,
                Modifier.size(96.dp).background(tint(initial.copy(title = title)), RoundedCornerShape(6.dp)))
            OutlinedButton(onClick = takePhoto, shape = RoundedCornerShape(6.dp)) { Text(if (shownImage == null) stringResource(R.string.common_take_photo) else stringResource(R.string.common_change_photo)) }
        }
        if (shownImage == null) OutlinedTextField(emoji, { vm.emoji = lastGrapheme(it.trim()) }, singleLine = true, shape = RoundedCornerShape(6.dp),
            label = { Text(stringResource(R.string.products_emoji_optional)) }, modifier = Modifier.fillMaxWidth(),
            supportingText = { Text(stringResource(R.string.products_emoji_hint)) })
        vm.error?.let { Text(it, color = PosError, fontSize = 13.sp) }
        // Etiqueta con lo que hay en pantalla, aunque aún no se guarde.
        ScreenScope("label-editor") { LabelPrintRow(title, vm.labelPrice, vm.barcode, enabled = vm.valid) }
        BigButton(stringResource(R.string.common_save), vm.valid) { if (vm.save()) onClose() }
        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.common_cancel)) }
    }
}
