package com.example.escanerpos.ui.local

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.escanerpos.domain.model.LocalUser
import com.example.escanerpos.ui.common.ScreenScope
import com.example.escanerpos.ui.common.appViewModel
import com.example.escanerpos.ui.components.LogoImage
import com.example.escanerpos.ui.components.TopBar
import com.example.escanerpos.ui.local.cut.CutScreen
import com.example.escanerpos.ui.local.login.LocalLoginScreen
import com.example.escanerpos.ui.local.onboarding.FirstAdminScreen
import com.example.escanerpos.ui.local.products.ProductsScreen
import com.example.escanerpos.ui.local.sell.SellScreen
import com.example.escanerpos.ui.local.settings.SettingsSection
import com.example.escanerpos.ui.local.users.UsersScreen
import com.example.escanerpos.ui.theme.PosBackground
import com.example.escanerpos.ui.theme.PosBorder
import com.example.escanerpos.ui.theme.PosError
import com.example.escanerpos.ui.theme.PosGreenDark
import com.example.escanerpos.ui.theme.PosGreenLight
import com.example.escanerpos.ui.theme.PosMuted
import com.example.escanerpos.ui.theme.PosSurface
import com.example.escanerpos.ui.theme.PosText
import kotlinx.coroutines.launch

/** La tienda completa en el teléfono, sin PC. [onUsePc]: pasar a usarlo como extensión de la PC. */
@Composable
fun LocalApp(onUsePc: () -> Unit) {
    val vm = appViewModel { LocalSessionViewModel(it.users, it.settings) }
    var userId by rememberSaveable { mutableLongStateOf(0L) }
    val user = remember(userId, vm.hasUsers) { vm.activeUser(userId) }
    var section by rememberSaveable { mutableStateOf(Section.Sell) }

    Column(Modifier.fillMaxSize().background(PosBackground).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        when {
            !vm.hasUsers -> {
                TopBar("Nueva tienda", null) {}
                ScreenScope("first-admin") { FirstAdminScreen(onUsePc, vm::onStoreCreated) }
            }
            user == null -> {
                TopBar(vm.storeName, null) {}
                ScreenScope("local-login") { LocalLoginScreen(onUsePc) { userId = it.id; section = Section.Sell } }
            }
            else -> SessionDrawer(vm.storeName, user, section, { section = it }, onLogout = { userId = 0 }) {
                ScreenScope("${section.name}-${user.id}") {
                    when (section) {
                        Section.Sell -> SellScreen(user)
                        Section.Cut -> CutScreen(user)
                        Section.Products -> ProductsScreen()
                        Section.Users -> UsersScreen(user)
                        Section.Config -> SettingsSection(onUsePc)
                    }
                }
            }
        }
    }
}

/** Menú lateral: se jala desde el borde izquierdo o se abre con ☰. Deja toda la pantalla a la sección. */
@Composable
private fun SessionDrawer(storeName: String, user: LocalUser, section: Section, onSection: (Section) -> Unit,
                          onLogout: () -> Unit, content: @Composable () -> Unit) {
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    BackHandler(drawer.isOpen) { scope.launch { drawer.close() } } // "atrás" cierra el menú, no la app
    ModalNavigationDrawer(drawerState = drawer, drawerContent = {
        ModalDrawerSheet(drawerContainerColor = PosSurface) {
            Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(12.dp)) {
                Row(Modifier.padding(start = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    LogoImage(40.dp, Modifier.padding(end = 10.dp))
                    Text(storeName, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                }
                Text(user.fullName, color = PosMuted, modifier = Modifier.padding(start = 12.dp, bottom = 12.dp))
                Section.entries.filter { it.allowed(user.role) }.forEach { s ->
                    NavigationDrawerItem(label = { Text(s.label, fontSize = 17.sp) }, selected = s == section,
                        onClick = { onSection(s); scope.launch { drawer.close() } },
                        colors = NavigationDrawerItemDefaults.colors(selectedContainerColor = PosGreenLight,
                            selectedTextColor = PosGreenDark, unselectedTextColor = PosText))
                }
                HorizontalDivider(color = PosBorder, modifier = Modifier.padding(vertical = 8.dp))
                NavigationDrawerItem(label = { Text("Salir", fontSize = 17.sp, color = PosError) }, selected = false,
                    onClick = { scope.launch { drawer.close() }; onLogout() })
            }
        }
    }) {
        Column(Modifier.fillMaxSize()) {
            TopBar(section.label, null, onMenu = { scope.launch { drawer.open() } }) {}
            Box(Modifier.weight(1f).navigationBarsPadding()) { content() }
        }
    }
}
