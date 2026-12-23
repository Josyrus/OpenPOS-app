package com.josyrus.openpos.ui.local.products

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.R
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.ProductCsv
import com.josyrus.openpos.domain.formatQty
import com.josyrus.openpos.domain.model.LocalProduct
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.MIN_WARRANTY_DAYS
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.domain.parseQuantity
import com.josyrus.openpos.store.rememberProductScanner
import com.josyrus.openpos.ui.camera.rememberCameraCapture
import com.josyrus.openpos.ui.common.ScreenScope
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.Chips
import com.josyrus.openpos.ui.components.ConfirmDialog
import com.josyrus.openpos.ui.components.Field
import com.josyrus.openpos.ui.components.Kind
import com.josyrus.openpos.ui.components.ListRow
import com.josyrus.openpos.ui.components.PosButton
import com.josyrus.openpos.ui.components.PosDialog
import com.josyrus.openpos.ui.components.Switchline
import com.josyrus.openpos.ui.components.rememberImage
import com.josyrus.openpos.ui.local.components.Badge
import com.josyrus.openpos.ui.local.components.lastGrapheme
import com.josyrus.openpos.ui.local.components.rememberAuthorizer
import com.josyrus.openpos.ui.local.components.tint
import com.josyrus.openpos.ui.printers.LabelPrintRow
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosGreenDark
import com.josyrus.openpos.ui.theme.PosMuted

/** Alta o edición de un producto, con foto, emoji y etiqueta. */

@Composable
fun ProductEditor(user: LocalUser, initial: LocalProduct, onClose: () -> Unit) {
    val vm = appViewModel { ProductEditorViewModel(initial, user, it.products, it.strings) }
    val authorize = rememberAuthorizer(user)
    val saveAction = stringResource(R.string.products_save); val offAction = stringResource(R.string.products_turn_off)
    val canEdit = user.role.has(Perm.PRODUCTS)
    val scan = rememberProductScanner(stringResource(R.string.scanner_point_at_barcode), beep = true) { vm.barcode = it }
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
            Field(vm.barcode, { vm.barcode = it.trim() }, stringResource(R.string.products_barcode_optional), modifier = Modifier.weight(1f))
            PosButton(stringResource(R.string.common_scan), Kind.Plain, icon = R.drawable.ic_barcode, onClick = scan)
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
        if (!byWeight) Switchline(stringResource(R.string.products_composite), vm.composite) { vm.composite = it }
        if (vm.composite) Components(vm)
        else Field(vm.price, { vm.price = it }, if (byWeight) stringResource(R.string.common_price_per_kilo) else stringResource(R.string.common_price), KeyboardType.Decimal)
        Switchline(stringResource(R.string.products_track_stock), vm.trackStock) { vm.trackStock = it }
        if (vm.trackStock) Field(vm.stock, { vm.stock = it }, if (byWeight) stringResource(R.string.products_stock_kg) else stringResource(R.string.products_stock_pieces), KeyboardType.Decimal)
        if (vm.trackStock) {
            Field(vm.minStock, { vm.minStock = it }, stringResource(R.string.products_min_stock), KeyboardType.Decimal)
            if (initial.id > 0 && canEdit) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Field(vm.entry, { vm.entry = it }, stringResource(R.string.products_stock_in), KeyboardType.Decimal, modifier = Modifier.weight(1f))
                PosButton(stringResource(R.string.common_add), Kind.Success, enabled = parseQuantity(vm.entry, initial.byWeight) != null) { authorize(Perm.PRODUCTS, "$saveAction: ${initial.title}", vm::addStock) }
            }
        }
        Field(vm.warranty, { vm.warranty = it.filter(Char::isDigit).take(5) }, stringResource(R.string.products_warranty, MIN_WARRANTY_DAYS), KeyboardType.Number)
        CustomFields(vm)
        if (user.role.has(Perm.PRODUCTS_OFF)) Switchline(stringResource(R.string.common_active_product), vm.active) { vm.active = it }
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
        // Dar de baja o reactivar es otro permiso que editar: se pide el que toque (o los dos).
        val changesActive = vm.active != initial.active
        PosButton(saveAction, Kind.Success, Modifier.fillMaxWidth(), enabled = vm.valid && (canEdit || changesActive)) {
            fun save() { if (vm.save(onlyActive = !canEdit)) onClose() }
            fun edit() = if (canEdit) authorize(Perm.PRODUCTS, "$saveAction: ${vm.title}", ::save) else save()
            if (changesActive) authorize(Perm.PRODUCTS_OFF, "$offAction: ${vm.title}", ::edit) else edit()
        }
        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.common_cancel)) }
    }
}

/** De qué se forma: buscar y agregar productos con su cantidad, y lo que se cobra de más sobre la suma. */
@Composable
private fun Components(vm: ProductEditorViewModel) {
    var query by remember { mutableStateOf("") }
    Text(stringResource(R.string.products_composite_hint), color = PosMuted, fontSize = 13.sp)
    vm.parts.forEach { (p, q) ->
        var text by remember(p.id) { mutableStateOf(formatQty(q)) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${p.title} · ${Money.format(p.priceCents)}", Modifier.weight(1f))
            Field(text, { text = it; parseQuantity(it, p.byWeight)?.let { n -> vm.setPart(p, n) } }, stringResource(if (p.byWeight) R.string.unit_kg else R.string.unit_pieces),
                KeyboardType.Decimal, modifier = Modifier.width(96.dp))
            TextButton(onClick = { vm.setPart(p, 0.0) }) { Text(stringResource(R.string.common_remove), color = PosError) }
        }
    }
    Field(query, { query = it }, stringResource(R.string.scan_search_product_or_code))
    remember(query) { vm.search(query) }.forEach { p -> ListRow(p.title, p.barcode, Money.format(p.priceCents)) { vm.setPart(p, 1.0); query = "" } }
    Field(vm.extra, { vm.extra = it }, stringResource(R.string.products_extra), KeyboardType.Decimal)
    vm.priceCents?.let { Text(stringResource(R.string.products_sale_price, Money.format(it)), fontWeight = FontWeight.Bold) }
}

/** Datos propios de la tienda (marca, proveedor, caducidad…), iguales en todos los productos. */
@Composable
private fun CustomFields(vm: ProductEditorViewModel) {
    var adding by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<String?>(null) }
    val labels = mapOf("texto" to R.string.field_text, "numero" to R.string.field_number, "fecha" to R.string.field_date, "sino" to R.string.field_yes_no)
    removing?.let { n -> ConfirmDialog(stringResource(R.string.products_field_remove_confirm, n), stringResource(R.string.products_field_remove), { removing = null }) { vm.removeField(n); removing = null } }
    if (adding) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("texto") }
        PosDialog(stringResource(R.string.products_field_add), { adding = false }, stringResource(R.string.common_add), name.isNotBlank(), onConfirm = { vm.addField(name, type); adding = false }) {
            Field(name, { name = it.take(40) }, stringResource(R.string.products_field_name))
            Chips(ProductCsv.TYPES, type, label = { stringResource(labels.getValue(it)) }) { type = it }
        }
    }
    vm.types.forEach { (name, type) ->
        val value = vm.custom[name].orEmpty()
        if (type == "sino") Switchline(name, value == "Sí") { vm.custom += name to if (it) "Sí" else "No" }
        else Row(verticalAlignment = Alignment.CenterVertically) {
            Field(value, { vm.custom += name to it }, name + if (type == "fecha") " (aaaa-mm-dd)" else "", if (type == "numero") KeyboardType.Decimal else KeyboardType.Text, modifier = Modifier.weight(1f))
            TextButton(onClick = { removing = name }) { Text("✕", color = PosError) }
        }
    }
    TextButton(onClick = { adding = true }) { Text("+ " + stringResource(R.string.products_field_add)) }
}
