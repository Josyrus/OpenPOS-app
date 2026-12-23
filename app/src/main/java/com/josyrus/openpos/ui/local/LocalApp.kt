package com.josyrus.openpos.ui.local

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.R
import com.josyrus.openpos.device.hub.HubService
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.ui.common.ScreenScope
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.ConfirmDialog
import com.josyrus.openpos.ui.components.LogoImage
import com.josyrus.openpos.ui.components.TopBar
import com.josyrus.openpos.ui.local.components.Gate
import com.josyrus.openpos.ui.local.components.rememberAuthorizer
import com.josyrus.openpos.ui.local.customers.CustomersScreen
import com.josyrus.openpos.ui.local.cut.CutScreen
import com.josyrus.openpos.ui.local.login.LocalLoginScreen
import com.josyrus.openpos.ui.local.logs.LogsScreen
import com.josyrus.openpos.ui.local.onboarding.FirstAdminScreen
import com.josyrus.openpos.ui.local.orders.OrdersScreen
import com.josyrus.openpos.ui.local.products.ProductsScreen
import com.josyrus.openpos.ui.local.promotions.PromotionsScreen
import com.josyrus.openpos.ui.local.returns.ReturnsScreen
import com.josyrus.openpos.ui.local.sell.SellScreen
import com.josyrus.openpos.ui.local.settings.SettingsSection
import com.josyrus.openpos.ui.local.stats.StatsScreen
import com.josyrus.openpos.ui.local.tables.TablesScreen
import com.josyrus.openpos.ui.local.users.UsersScreen
import com.josyrus.openpos.ui.theme.PosBackground
import com.josyrus.openpos.ui.theme.PosBorder
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosGreen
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
    val context = LocalContext.current
    // El teléfono central sigue atendiendo al volver a abrir la app (p. ej. tras reiniciar el teléfono).
    LaunchedEffect(Unit) { if (vm.hubEnabled && !HubService.running) HubService.start(context) }

    Column(Modifier.fillMaxSize().background(PosBackground).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        when {
            !vm.hasUsers -> {
                TopBar(stringResource(R.string.section_new_store), null) {}
                ScreenScope("first-admin") { FirstAdminScreen(onUsePc, vm::onStoreCreated) }
            }
            user == null -> {
                TopBar(vm.storeName, null) {}
                ScreenScope("local-login") { LocalLoginScreen(onUsePc) { u ->
                    userId = u.id
                    section = vm.sections(u).let { s -> if (Section.Sell in s) Section.Sell else s.firstOrNull() ?: Section.Sell }
                } }
            }
            else -> {
                val authorize = rememberAuthorizer(user)
                var leaving by remember { mutableStateOf(false) }
                fun logOut() { vm.draft.clear(); leaving = false; userId = 0 }
                val discard = stringResource(R.string.sell_discard_ticket)
                if (leaving) ConfirmDialog(stringResource(R.string.sell_leave_with_ticket), stringResource(R.string.section_log_out), { leaving = false }) {
                    if (user.role.has(Perm.CANCEL)) authorize(Perm.CANCEL, discard, ::logOut) else leaving = false // sin permiso, termina la venta primero
                }
                Shell(vm.storeName, user, section, { vm.sections(user) }, { section = it }, onLogout = { if (vm.draft.lines.isEmpty()) logOut() else leaving = true }) {
                    ScreenScope("${section.name}-${user.id}") {
                        when (section) {
                            Section.Sell -> SellScreen(user, vm.draft)
                            Section.Tables -> TablesScreen(user)
                            Section.Orders -> OrdersScreen(vm.draft) { section = Section.Sell }
                            Section.Returns -> ReturnsScreen(user)
                            Section.Cut -> CutScreen(user)
                            Section.Stats -> Gate(user, Perm.STATS, stringResource(R.string.perm_stats)) { StatsScreen(vm.restaurant) }
                            Section.Products -> ProductsScreen(user)
                            Section.Customers -> CustomersScreen(user)
                            Section.Promotions -> PromotionsScreen(user)
                            Section.Users -> UsersScreen(user)
                            Section.Logs -> Gate(user, Perm.LOGS, stringResource(R.string.perm_logs)) { LogsScreen() }
                            Section.Config -> SettingsSection(user, onUsePc)
                        }
                    }
                }
            }
        }
    }
}

/** El marco del POS: barra del tema con la sección y el usuario, y el menú lateral con todas las secciones. */
@Composable
private fun Shell(storeName: String, user: LocalUser, section: Section, visible: () -> List<Section>, onSection: (Section) -> Unit,
                  onLogout: () -> Unit, content: @Composable () -> Unit) {
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    BackHandler(drawer.isOpen) { scope.launch { drawer.close() } } // "atrás" cierra el menú, no la app
    // Se relee al cambiar de sección o abrir el menú: pudieron cambiar en Ajustes.
    val sections = remember(drawer.targetValue, section) { visible() }
    ModalNavigationDrawer(drawerState = drawer, drawerContent = {
        ModalDrawerSheet(drawerContainerColor = PosSurface) {
            Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(12.dp)) {
                Row(Modifier.padding(start = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    LogoImage(40.dp, Modifier.padding(end = 10.dp))
                    Text(storeName, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                }
                Text(user.fullName, color = PosMuted, modifier = Modifier.padding(start = 12.dp, bottom = 12.dp))
                sections.forEach { s ->
                    NavigationDrawerItem(label = { Text(stringResource(s.label), fontSize = 17.sp) }, selected = s == section,
                        icon = { Icon(painterResource(s.icon), null, Modifier.size(24.dp)) },
                        onClick = { onSection(s); scope.launch { drawer.close() } }, shape = RoundedCornerShape(8.dp),
                        colors = NavigationDrawerItemDefaults.colors(selectedContainerColor = PosGreenLight, selectedTextColor = PosGreenDark,
                            selectedIconColor = PosGreenDark, unselectedTextColor = PosText, unselectedIconColor = PosMuted))
                }
                HorizontalDivider(color = PosBorder, modifier = Modifier.padding(vertical = 8.dp))
                NavigationDrawerItem(label = { Text(stringResource(R.string.section_log_out), fontSize = 17.sp, color = PosError) }, selected = false,
                    icon = { Icon(painterResource(R.drawable.ic_logout), null, Modifier.size(24.dp), tint = PosError) },
                    onClick = { scope.launch { drawer.close() }; onLogout() })
            }
        }
    }) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxWidth().background(PosGreen).statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    val menuLabel = stringResource(R.string.common_open_menu)
                    Text("☰", color = Color.White, fontSize = 24.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp))
                        .clickable { scope.launch { drawer.open() } }.padding(horizontal = 10.dp, vertical = 6.dp).semantics { contentDescription = menuLabel })
                    LogoImage(26.dp, Modifier.padding(end = 8.dp))
                    Text(stringResource(section.label), Modifier.weight(1f), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val change = stringResource(R.string.section_change_user)
                    Row(Modifier.clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.15f))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(16.dp)).clickable(onClickLabel = change, onClick = onLogout)
                        .padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(painterResource(R.drawable.ic_user), null, Modifier.size(16.dp), tint = Color.White)
                        Text(user.fullName.substringBefore(' '), Modifier.widthIn(max = 90.dp), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Box(Modifier.weight(1f).navigationBarsPadding()) { content() }
        }
    }
}
