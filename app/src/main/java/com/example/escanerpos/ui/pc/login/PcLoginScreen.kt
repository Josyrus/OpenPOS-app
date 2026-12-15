package com.example.escanerpos.ui.pc.login

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.escanerpos.data.remote.PosConfig
import com.example.escanerpos.ui.common.appViewModel
import com.example.escanerpos.ui.components.Panel
import com.example.escanerpos.ui.theme.PosError
import com.example.escanerpos.ui.theme.PosGreen
import com.example.escanerpos.ui.theme.PosGreenDark
import com.example.escanerpos.ui.theme.PosMuted

/** Usuario y contraseña del POS: el teléfono solo actúa si es la misma persona que está en la computadora. */
@Composable
fun PcLoginScreen(config: PosConfig, onLoggedIn: (token: String, user: String) -> Unit) {
    val vm = appViewModel { PcLoginViewModel(it.posApi(config)) }

    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Tu usuario del POS", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                Text("El mismo con el que entras en la computadora. Solo podrás escanear cuando esa computadora tenga tu sesión abierta.",
                    color = PosMuted, fontSize = 14.sp)
                OutlinedTextField(
                    value = vm.user, onValueChange = vm::onUser,
                    label = { Text("Usuario") }, singleLine = true, shape = RoundedCornerShape(6.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = vm.pass, onValueChange = vm::onPass,
                    label = { Text("Contraseña") }, singleLine = true, shape = RoundedCornerShape(6.dp),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { vm.submit(onLoggedIn) }),
                    modifier = Modifier.fillMaxWidth(),
                )
                vm.error?.let { Text(it, color = PosError, fontSize = 13.sp) }
            }
        }
        Button(
            onClick = { vm.submit(onLoggedIn) },
            enabled = vm.canSubmit,
            shape = RoundedCornerShape(6.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PosGreen),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(if (vm.busy) "Entrando…" else "Entrar", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
    }
}
