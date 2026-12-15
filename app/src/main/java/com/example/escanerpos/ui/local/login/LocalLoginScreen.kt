package com.example.escanerpos.ui.local.login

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.escanerpos.domain.model.LocalUser
import com.example.escanerpos.ui.common.appViewModel
import com.example.escanerpos.ui.components.BigButton
import com.example.escanerpos.ui.components.Field
import com.example.escanerpos.ui.components.LogoImage
import com.example.escanerpos.ui.components.ModeSwitchCard
import com.example.escanerpos.ui.components.Panel
import com.example.escanerpos.ui.theme.PosError
import com.example.escanerpos.ui.theme.PosGreenDark

@Composable
fun LocalLoginScreen(onUsePc: () -> Unit, onLoggedIn: (LocalUser) -> Unit) {
    val vm = appViewModel { LocalLoginViewModel(it.users) }
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LogoImage(96.dp, Modifier.align(Alignment.CenterHorizontally))
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Iniciar sesión", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                Field(vm.username, vm::onUsername, "Usuario")
                Field(vm.pass, vm::onPass, "Contraseña", KeyboardType.Password, true)
                vm.error?.let { Text(it, color = PosError, fontSize = 13.sp) }
            }
        }
        BigButton("Entrar", vm.canLogin) { vm.login()?.let(onLoggedIn) }
        ModeSwitchCard("Usar con PC", "Como extensión del POS de escritorio: escanear, inventario, fotos y etiquetas", onUsePc)
    }
}
