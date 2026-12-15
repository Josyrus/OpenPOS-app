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
import androidx.activity.compose.BackHandler
import com.example.escanerpos.domain.formatQty
import com.example.escanerpos.domain.model.LocalProduct
import com.example.escanerpos.ui.common.ScreenScope
import com.example.escanerpos.ui.components.Thumb
import com.example.escanerpos.ui.local.components.Badge
import com.example.escanerpos.ui.local.components.tint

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
            Field(vm.query, { vm.query = it }, "Buscar", modifier = Modifier.weight(1f))
            Button(onClick = { vm.editing = LocalProduct() }, shape = RoundedCornerShape(6.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text("+ Nuevo") }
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
                            Text(p.title + if (!p.active) " (inactivo)" else "", fontWeight = FontWeight.Bold,
                                color = if (p.active) Color.Unspecified else PosMuted)
                            Text(listOf(p.barcode, p.category).filter { it.isNotEmpty() }.joinToString(" · "), color = PosMuted, fontSize = 13.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(Money.format(p.priceCents) + if (p.byWeight) "/kg" else "")
                            if (p.trackStock) Text("${formatQty(p.stock)} ${if (p.byWeight) "kg" else "pzs"}", color = PosMuted, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
