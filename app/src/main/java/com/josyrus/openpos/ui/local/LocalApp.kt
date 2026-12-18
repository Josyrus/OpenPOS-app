package com.josyrus.openpos.ui.local

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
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
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.ui.common.ScreenScope
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.LogoImage
import com.josyrus.openpos.ui.components.TopBar
import com.josyrus.openpos.ui.local.cut.CutScreen
import com.josyrus.openpos.ui.local.login.LocalLoginScreen
import com.josyrus.openpos.ui.local.onboarding.FirstAdminScreen
import com.josyrus.openpos.ui.local.products.ProductsScreen
import com.josyrus.openpos.ui.local.sell.SellScreen
import com.josyrus.openpos.ui.local.settings.SettingsSection
import com.josyrus.openpos.ui.local.users.UsersScreen
import com.josyrus.openpos.ui.theme.PosBackground
import com.josyrus.openpos.ui.theme.PosBorder
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosGreenDark
import com.josyrus.openpos.ui.theme.PosGreenLight
import com.josyrus.openpos.ui.theme.PosMuted
import com.josyrus.openpos.ui.theme.PosSurface
import com.josyrus.openpos.ui.theme.PosText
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
                TopBar(stringResource(R.string.section_new_store), null) {}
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
                    NavigationDrawerItem(label = { Text(stringResource(s.label), fontSize = 17.sp) }, selected = s == section,
                        onClick = { onSection(s); scope.launch { drawer.close() } },
                        colors = NavigationDrawerItemDefaults.colors(selectedContainerColor = PosGreenLight,
                            selectedTextColor = PosGreenDark, unselectedTextColor = PosText))
                }
                HorizontalDivider(color = PosBorder, modifier = Modifier.padding(vertical = 8.dp))
                NavigationDrawerItem(label = { Text(stringResource(R.string.section_log_out), fontSize = 17.sp, color = PosError) }, selected = false,
                    onClick = { scope.launch { drawer.close() }; onLogout() })
            }
        }
    }) {
        Column(Modifier.fillMaxSize()) {
            TopBar(stringResource(section.label), null, onMenu = { scope.launch { drawer.open() } }) {}
            Box(Modifier.weight(1f).navigationBarsPadding()) { content() }
        }
    }
}
