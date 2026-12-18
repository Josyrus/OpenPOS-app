package com.josyrus.openpos.ui.pc.login

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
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
import com.josyrus.openpos.data.remote.PosConfig
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosGreen
import com.josyrus.openpos.ui.theme.PosGreenDark
import com.josyrus.openpos.ui.theme.PosMuted

/** Usuario y contraseña del POS: el teléfono solo actúa si es la misma persona que está en la computadora. */
@Composable
fun PcLoginScreen(config: PosConfig, onLoggedIn: (token: String, user: String) -> Unit) {
    val vm = appViewModel { PcLoginViewModel(it.posApi(config), it.strings) }

    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.pc_login_your_pos_user), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                Text(stringResource(R.string.pc_login_hint),
                    color = PosMuted, fontSize = 14.sp)
                OutlinedTextField(
                    value = vm.user, onValueChange = vm::onUser,
                    label = { Text(stringResource(R.string.common_username)) }, singleLine = true, shape = RoundedCornerShape(6.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = vm.pass, onValueChange = vm::onPass,
                    label = { Text(stringResource(R.string.common_password)) }, singleLine = true, shape = RoundedCornerShape(6.dp),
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
        ) { Text(if (vm.busy) stringResource(R.string.pc_login_signing_in) else stringResource(R.string.common_sign_in_button), fontSize = 16.sp, fontWeight = FontWeight.Bold) }
    }
}
