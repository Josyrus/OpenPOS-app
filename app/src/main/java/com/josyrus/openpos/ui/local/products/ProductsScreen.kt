package com.josyrus.openpos.ui.local.products

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.R
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.formatQty
import com.josyrus.openpos.domain.model.LocalProduct
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.ui.common.ScreenScope
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.Chips
import com.josyrus.openpos.ui.components.Field
import com.josyrus.openpos.ui.components.Kind
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.components.PosButton
import com.josyrus.openpos.ui.components.PosDialog
import com.josyrus.openpos.ui.components.Thumb
import com.josyrus.openpos.ui.components.ToastHost
import com.josyrus.openpos.ui.local.components.Badge
import com.josyrus.openpos.ui.local.components.rememberAuthorizer
import com.josyrus.openpos.ui.local.components.tint
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosMuted

/** Productos: buscar, ver existencias y abrir el editor (nuevo o existente). */

@Composable
fun ProductsScreen(user: LocalUser) {
    val vm = appViewModel { ProductsViewModel(it.products, it.strings, it::readText, it::writeText) }
    val authorize = rememberAuthorizer(user)
    val csvAction = stringResource(R.string.perm_products_csv)
    val canCsv = user.role.has(Perm.PRODUCTS_CSV); val canEdit = user.role.has(Perm.PRODUCTS)
    var renaming by remember { mutableStateOf(false) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> uri?.let(vm::export) }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::import) }
    if (renaming) CategoryDialog(vm.category, { renaming = false }) { renaming = false; vm.renameCategory(vm.category, it) }
    vm.imported?.let { PosDialog(stringResource(R.string.csv_import), { vm.imported = null }) { Text(it) } }
    val refresh = vm.refresh
    val list = remember(vm.query, vm.category, refresh) { vm.list() }
    vm.editing?.let { p ->
        BackHandler { vm.closeEditor() }
        ScreenScope("product-${p.id}-$refresh") { ProductEditor(user, p, onClose = vm::closeEditor) }
        return
    }
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().imePadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Field(vm.query, { vm.query = it }, stringResource(R.string.common_search), modifier = Modifier.weight(1f))
            if (canEdit) PosButton(stringResource(R.string.common_new), icon = R.drawable.ic_plus) { vm.editing = LocalProduct() }
        }
        val categories = remember(refresh) { vm.categories }
        if (categories.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
            Chips(listOf("") + categories, vm.category, Modifier.weight(1f), { it.ifEmpty { stringResource(R.string.sell_all) } }) { vm.category = it }
            if (canEdit && vm.category.isNotEmpty()) TextButton(onClick = { renaming = true }) { Text(stringResource(R.string.products_rename_category)) }
        }
        if (canCsv) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PosButton(stringResource(if (vm.importing) R.string.csv_importing else R.string.csv_import), Kind.Plain, Modifier.weight(1f), R.drawable.ic_upload, !vm.importing) { authorize(Perm.PRODUCTS_CSV, csvAction) { import.launch(arrayOf("text/*", "application/vnd.ms-excel", "application/octet-stream")) } }
            PosButton(stringResource(R.string.csv_export), Kind.Plain, Modifier.weight(1f), R.drawable.ic_download) { authorize(Perm.PRODUCTS_CSV, csvAction) { export.launch("productos.csv") } }
        }
        Panel(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn {
                items(list) { p ->
                    Row(Modifier.fillMaxWidth().clickable { vm.editing = p }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val bytes = remember(p.id, refresh) { if (p.hasImage) vm.photo(p.id) else null }
                        if (bytes != null) Thumb(bytes)
                        else Badge(p, 44.dp, Modifier.size(44.dp).background(tint(p), RoundedCornerShape(6.dp)))
                        Column(Modifier.weight(1f)) {
                            Text(p.title + if (!p.active) stringResource(R.string.products_inactive) else "", fontWeight = FontWeight.Bold,
                                color = if (p.active) Color.Unspecified else PosMuted)
                            Text(listOf(p.barcode, p.category).filter { it.isNotEmpty() }.joinToString(" · "), color = PosMuted, fontSize = 13.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(Money.format(p.priceCents) + if (p.byWeight) "/kg" else "")
                            if (p.trackStock) Text("${formatQty(p.stock)} ${if (p.byWeight) "kg" else stringResource(R.string.unit_pieces)}", color = if (p.crossesMinimum(0.0)) PosError else PosMuted, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
    ToastHost(vm.message, onGone = { vm.message = null }, modifier = Modifier.align(Alignment.TopCenter))
    }
}

/** Cambia el nombre de una categoría en todos sus productos; vacío la borra. */
@Composable
private fun CategoryDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(current) }
    PosDialog(stringResource(R.string.products_rename_category), onDismiss, stringResource(R.string.common_save), onConfirm = { onSave(name) }) {
        Field(name, { name = it.take(60) }, stringResource(R.string.products_category_name))
        Text(stringResource(R.string.products_category_hint), color = PosMuted, fontSize = 13.sp)
    }
}
