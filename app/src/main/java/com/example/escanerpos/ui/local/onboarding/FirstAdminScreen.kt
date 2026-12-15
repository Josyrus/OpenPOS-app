package com.example.escanerpos.ui.local.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.escanerpos.ui.common.appViewModel
import com.example.escanerpos.ui.components.BigButton
import com.example.escanerpos.ui.components.Field
import com.example.escanerpos.ui.components.ModeSwitchCard
import com.example.escanerpos.ui.components.Panel
import com.example.escanerpos.ui.theme.PosError
import com.example.escanerpos.ui.theme.PosGreenDark
import com.example.escanerpos.ui.theme.PosMuted

/** Primera vez: quien instala crea la cuenta de administrador (sin contraseña de fábrica). */
@Composable
fun FirstAdminScreen(onUsePc: () -> Unit, onCreated: () -> Unit) {
    val vm = appViewModel { FirstAdminViewModel(it.users, it.settings) }
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Tienda en este teléfono", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                Text("Los datos se guardan solo aquí; no se comparten con la PC. Crea la cuenta del administrador.",
                    color = PosMuted, fontSize = 14.sp)
                Field(vm.storeName, { vm.storeName = it }, "Nombre de la tienda")
                Field(vm.fullName, { vm.fullName = it }, "Tu nombre")
                Field(vm.username, { vm.username = it }, "Usuario")
                Field(vm.pass, { vm.pass = it }, "Contraseña (mínimo 6)", KeyboardType.Password, true)
                Field(vm.pass2, { vm.pass2 = it }, "Repite la contraseña", KeyboardType.Password, true)
                vm.error?.let { Text(it, color = PosError, fontSize = 13.sp) }
            }
        }
        BigButton("Crear tienda", vm.canCreate) { if (vm.create()) onCreated() }
        ModeSwitchCard("Usar con PC", "Como extensión del POS de escritorio: escanear, inventario, fotos y etiquetas", onUsePc)
    }
}
