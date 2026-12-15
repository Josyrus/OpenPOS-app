package com.example.escanerpos.ui.local.settings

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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Switch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import com.example.escanerpos.ui.common.ScreenScope
import com.example.escanerpos.ui.components.LogoImage
import com.example.escanerpos.ui.components.ModeSwitchCard
import com.example.escanerpos.ui.components.TwoChoice
import com.example.escanerpos.ui.components.ViewChoice
import com.example.escanerpos.ui.printers.PrinterTabs
import com.example.escanerpos.ui.theme.PosGreenLight
import com.example.escanerpos.ui.theme.PosThemes

/** Tienda: nombre, logo y dónde va en el ticket. */

@Composable
fun StoreConfigScreen(onUsePc: () -> Unit) {
    val vm = appViewModel { StoreConfigViewModel(it.settings, it.logo, it.printerSettings, it.products) }

    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Tienda", fontWeight = FontWeight.Bold, color = PosGreenDark)
                Field(vm.name, { vm.name = it }, "Nombre (sale en el ticket)")
                Button(onClick = vm::saveName, enabled = vm.name.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = PosGreen), shape = RoundedCornerShape(6.dp)) { Text("Guardar nombre") }
            }
        }
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Logo", fontWeight = FontWeight.Bold, color = PosGreenDark)
                Text("Sale en el menú, al iniciar sesión y en el ticket (en blanco y negro).", color = PosMuted, fontSize = 13.sp)
                LogoImage(96.dp)
                val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                    if (uri != null) vm.pickLogo(uri)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pick.launch("image/*") }, shape = RoundedCornerShape(6.dp)) { Text("Elegir imagen") }
                    if (vm.hasLogo)
                        TextButton(onClick = vm::removeLogo) { Text("Quitar") }
                }
            }
        }
        TwoChoice("Logo en el ticket", "Arriba", "En la esquina", vm.corner, vm::changeCorner)
        vm.status?.let { Text(it, color = PosMuted) }
        ModeSwitchCard("Usar con PC", "Como extensión del POS de escritorio. Los datos de aquí se conservan.", onUsePc)
        // Escondido: 7 toques en la versión crean productos de prueba (para enseñar la app o probar la impresora).
        Text("OpenPOS móvil", color = PosMuted, fontSize = 12.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clickable(interactionSource = null, indication = null) { vm.tapVersion() }
                .padding(8.dp))
        if (vm.askDemo) AlertDialog(
            onDismissRequest = { vm.askDemo = false },
            title = { Text("Productos de prueba") },
            text = { Text("Se agregan ${vm.demoCount} productos de ejemplo (códigos que empiezan con 99). Los que ya existan no se tocan.") },
            confirmButton = { HideNavigationBar(); TextButton(onClick = vm::addDemo) { Text("Agregar") } },
            dismissButton = { TextButton(onClick = { vm.askDemo = false }) { Text("Cancelar") } },
        )
    }
}
