package com.josyrus.openpos.ui.local.onboarding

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.BigButton
import com.josyrus.openpos.ui.components.Field
import com.josyrus.openpos.ui.components.ModeSwitchCard
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosGreenDark
import com.josyrus.openpos.ui.theme.PosMuted

/** Primera vez: quien instala crea la cuenta de administrador (sin contraseña de fábrica). */
@Composable
fun FirstAdminScreen(onUsePc: () -> Unit, onCreated: () -> Unit) {
    val vm = appViewModel { FirstAdminViewModel(it.users, it.settings, it.strings) }
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.onboarding_store_on_this_phone), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                Text(stringResource(R.string.onboarding_local_data_hint),
                    color = PosMuted, fontSize = 14.sp)
                Field(vm.storeName, { vm.storeName = it }, stringResource(R.string.onboarding_store_name))
                Field(vm.fullName, { vm.fullName = it }, stringResource(R.string.onboarding_your_name))
                Field(vm.username, { vm.username = it }, stringResource(R.string.common_username))
                Field(vm.pass, { vm.pass = it }, stringResource(R.string.common_password_min), KeyboardType.Password, true)
                Field(vm.pass2, { vm.pass2 = it }, stringResource(R.string.onboarding_repeat_password), KeyboardType.Password, true)
                vm.error?.let { Text(it, color = PosError, fontSize = 13.sp) }
            }
        }
        BigButton(stringResource(R.string.onboarding_create_store), vm.canCreate) { if (vm.create()) onCreated() }
        ModeSwitchCard(stringResource(R.string.common_use_with_pc), stringResource(R.string.common_use_with_pc_hint), onUsePc)
    }
}
