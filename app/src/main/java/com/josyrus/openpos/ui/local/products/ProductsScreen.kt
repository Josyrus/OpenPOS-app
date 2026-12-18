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
import androidx.activity.compose.BackHandler
import com.josyrus.openpos.domain.formatQty
import com.josyrus.openpos.domain.model.LocalProduct
import com.josyrus.openpos.ui.common.ScreenScope
import com.josyrus.openpos.ui.components.Thumb
import com.josyrus.openpos.ui.local.components.Badge
import com.josyrus.openpos.ui.local.components.tint

/** Productos: buscar, ver existencias y abrir el editor (nuevo o existente). */

@Composable
fun ProductsScreen() {
    val vm = appViewModel { ProductsViewModel(it.products) }
    val refresh = vm.refresh
    val list = remember(vm.query, refresh) { vm.list() }
    vm.editing?.let { p ->
        BackHandler { vm.closeEditor() }
        ScreenScope("product-${p.id}-$refresh") { ProductEditor(p, onClose = vm::closeEditor) }
        return
    }
    Column(Modifier.fillMaxSize().imePadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Field(vm.query, { vm.query = it }, stringResource(R.string.common_search), modifier = Modifier.weight(1f))
            Button(onClick = { vm.editing = LocalProduct() }, shape = RoundedCornerShape(6.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text(stringResource(R.string.products_new)) }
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
                            if (p.trackStock) Text("${formatQty(p.stock)} ${if (p.byWeight) "kg" else stringResource(R.string.unit_pieces)}", color = PosMuted, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
