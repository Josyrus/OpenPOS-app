package com.example.escanerpos.ui.pc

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
import com.example.escanerpos.ui.common.ScreenScope
import com.example.escanerpos.ui.common.appViewModel
import com.example.escanerpos.ui.components.TopBar
import com.example.escanerpos.ui.pc.login.PcLoginScreen
import com.example.escanerpos.ui.pc.scan.ScanScreen
import com.example.escanerpos.ui.pc.settings.PcSettingsScreen
import com.example.escanerpos.ui.pc.waiter.WaiterScreen
import com.example.escanerpos.ui.theme.PosBackground
import com.example.escanerpos.ui.theme.PosMuted

/** Modo extensión de una PC: Configuración, inicio de sesión, y escáner (comercio) o mesero (restaurante). */
@Composable
fun PcApp(onUseLocal: () -> Unit) {
    val vm = appViewModel { c -> PcSessionViewModel(c.prefs, c::posApi) }
    BackHandler(enabled = vm.showSettings && vm.config.isComplete) { vm.showSettings = false }

    // En horizontal los botones del sistema van a un lado: que no tapen nada.
    Column(Modifier.fillMaxSize().background(PosBackground).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        TopBar(
            title = vm.title,
            action = if (vm.showSettings) (if (vm.config.isComplete) "← Volver" else null) else "⚙  Configuración",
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
                    true -> ScreenScope("waiter-${vm.token}") { WaiterScreen(vm.api, vm.waiterOrders, onLoggedOut = { vm.setSession("", "") }) }
                    false -> ScreenScope("scan-${vm.token}") { ScanScreen(vm.api, vm.userName, onLoggedOut = { vm.setSession("", "") }) }
                    null -> Text("Conectando con el POS…", color = PosMuted, modifier = Modifier.padding(16.dp))
                }
            }
        }
    }
}
