package com.josyrus.openpos.ui.pc

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.josyrus.openpos.ui.common.ScreenScope
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.TopBar
import com.josyrus.openpos.ui.pc.login.PcLoginScreen
import com.josyrus.openpos.ui.pc.scan.ScanScreen
import com.josyrus.openpos.ui.pc.settings.PcSettingsScreen
import com.josyrus.openpos.ui.pc.waiter.WaiterScreen
import com.josyrus.openpos.ui.pc.cook.CookScreen
import com.josyrus.openpos.ui.theme.PosBackground
import com.josyrus.openpos.ui.theme.PosMuted

/** Modo extensión de una PC: Configuración, inicio de sesión, y escáner (comercio) o mesero (restaurante). */
@Composable
fun PcApp(onUseLocal: () -> Unit) {
    val vm = appViewModel { c -> PcSessionViewModel(c.prefs, c::posApi) }
    BackHandler(enabled = vm.showSettings && vm.config.isComplete) { vm.showSettings = false }

    // En horizontal los botones del sistema van a un lado: que no tapen nada.
    Column(Modifier.fillMaxSize().background(PosBackground).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        TopBar(
            title = stringResource(vm.title),
            action = if (vm.showSettings) (if (vm.config.isComplete) stringResource(R.string.pc_back) else null) else stringResource(R.string.pc_settings_button),
            onAction = { vm.showSettings = !vm.showSettings },
        )
        when {
            vm.showSettings -> ScreenScope("pc-settings") {
                PcSettingsScreen(vm.config, onUseLocal, sessionUser = vm.userName.takeIf { vm.token.isNotEmpty() }, onLogout = vm::logout,
                    unsentDrafts = vm.waiterOrders.unsentCount, onSave = vm::saveConfig)
            }
            vm.token.isEmpty() -> ScreenScope("pc-login") { PcLoginScreen(vm.config, onLoggedIn = vm::setSession) }
            else -> {
                LaunchedEffect(vm.token) { vm.detectStoreType() }
                when (vm.restaurant) {
                    true -> if (vm.cook) ScreenScope("cook-${vm.token}") { CookScreen(vm.api, onLoggedOut = { vm.setSession("", "") }) }
                        else ScreenScope("waiter-${vm.token}") { WaiterScreen(vm.api, vm.waiterOrders, onLoggedOut = { vm.setSession("", "") }) }
                    false -> ScreenScope("scan-${vm.token}") { ScanScreen(vm.api, vm.userName, onLoggedOut = { vm.setSession("", "") }) }
                    null -> Text(stringResource(R.string.pc_connecting_to_pos), color = PosMuted, modifier = Modifier.padding(16.dp))
                }
            }
        }
    }
}
