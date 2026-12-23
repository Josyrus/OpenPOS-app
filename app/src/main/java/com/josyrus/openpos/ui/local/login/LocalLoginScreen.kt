package com.josyrus.openpos.ui.local.login

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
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
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.BigButton
import com.josyrus.openpos.ui.components.Field
import com.josyrus.openpos.ui.components.LogoImage
import com.josyrus.openpos.ui.components.ModeSwitchCard
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosGreenDark

@Composable
fun LocalLoginScreen(onUsePc: () -> Unit, onLoggedIn: (LocalUser) -> Unit) {
    val vm = appViewModel { LocalLoginViewModel(it.users, it.loginLock, it.strings) }
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LogoImage(96.dp, Modifier.align(Alignment.CenterHorizontally))
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.common_sign_in_title), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                Field(vm.username, vm::onUsername, stringResource(R.string.common_username))
                Field(vm.pass, vm::onPass, stringResource(R.string.common_password), KeyboardType.Password, true)
                vm.error?.let { Text(it, color = PosError, fontSize = 13.sp) }
            }
        }
        BigButton(stringResource(R.string.common_sign_in_button), vm.canLogin) { vm.login()?.let(onLoggedIn) }
        ModeSwitchCard(stringResource(R.string.common_use_with_pc), stringResource(R.string.common_use_with_pc_hint), onUsePc)
    }
}
