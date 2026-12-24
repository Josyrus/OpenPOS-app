package com.josyrus.openpos.ui.local.settings

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.R
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.ui.common.ScreenScope
import com.josyrus.openpos.ui.common.appContainer
import com.josyrus.openpos.ui.components.About
import com.josyrus.openpos.ui.components.LanguageChoice
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.local.components.Gate
import com.josyrus.openpos.ui.printers.PrinterTabs
import com.josyrus.openpos.ui.theme.PosGreenDark
import com.josyrus.openpos.ui.theme.PosMuted

/** Una subsección: sale con cualquiera de sus permisos [any] (0 = a quien pueda entrar a Ajustes). */
private class Sub(val key: String, @param:StringRes val title: Int, @param:StringRes val detail: Int, @param:DrawableRes val icon: Int, val any: Long)

private val subs = listOf(
    Sub("tienda", R.string.settings_store, R.string.settings_store_detail, R.drawable.ic_building_store, Perm.CFG_STORE),
    Sub("tema", R.string.settings_theme, R.string.settings_theme_hint, R.drawable.ic_palette, Perm.CFG_STORE),
    Sub("impresoras", R.string.settings_printers, R.string.settings_receipts_and_labels, R.drawable.ic_printer, 0),
    Sub("pagos", R.string.settings_payments, R.string.settings_payments_detail, R.drawable.ic_credit_card, Perm.CFG_STORE),
    Sub("devoluciones", R.string.settings_returns, R.string.settings_returns_detail, R.drawable.ic_receipt_refund, Perm.CFG_RETURNS),
    Sub("menu", R.string.settings_menu, R.string.settings_menu_detail, R.drawable.ic_device_gamepad_2, Perm.CFG_STORE or Perm.CFG_GAMES),
    Sub("telegram", R.string.settings_telegram, R.string.settings_telegram_detail, R.drawable.ic_brand_telegram, Perm.CFG_TELEGRAM),
    Sub("idioma", R.string.common_language, R.string.common_language_saved_hint, R.drawable.ic_language, 0),
    Sub("acerca", R.string.settings_about, R.string.settings_about_detail, R.drawable.ic_file_text, 0),
)

/** Ajustes: una lista de subsecciones; cada una abre con "← Ajustes" arriba ("atrás" también regresa). */
@Composable
fun SettingsSection(user: LocalUser, onUsePc: () -> Unit) {
    var open by rememberSaveable { mutableStateOf("") }
    val restaurant = appContainer().settings.get("restaurant") == "1"
    BackHandler(open.isNotEmpty()) { open = "" }
    val sub = subs.firstOrNull { it.key == open }
    if (sub == null) return Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        subs.filter { s -> (user.role.isAdmin || s.any == 0L || user.role.perms and s.any != 0L) && (s.key != "menu" || restaurant) && (s.key != "devoluciones" || !restaurant) }.forEach { s ->
            Panel(Modifier.fillMaxWidth().clickable { open = s.key }) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Icon(painterResource(s.icon), null, Modifier.size(26.dp), tint = PosGreenDark)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(s.title), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(stringResource(s.detail), color = PosMuted, fontSize = 13.sp)
                    }
                    Text("›", fontSize = 24.sp, color = PosMuted)
                }
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        TextButton(onClick = { open = "" }, Modifier.padding(start = 4.dp)) { Text(stringResource(R.string.settings_back), fontWeight = FontWeight.Bold) }
        ScreenScope("ajustes-${sub.key}") {
            when (sub.key) {
                "impresoras" -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) { PrinterTabs() }
                "idioma" -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) { LanguageChoice() }
                "acerca" -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) { About() }
                else -> {
                    // El menú web junta dos permisos: basta uno, y cada quien ve solo su parte.
                    val perm = if (sub.key == "menu" && !user.role.has(Perm.CFG_STORE)) Perm.CFG_GAMES else if (sub.key == "menu") Perm.CFG_STORE else sub.any
                    Gate(user, perm, stringResource(sub.title)) {
                        when (sub.key) {
                            "tienda" -> StoreConfigScreen(onUsePc)
                            "tema" -> ThemeScreen()
                            "pagos" -> PaymentsConfig()
                            "devoluciones" -> ReturnsConfig()
                            "menu" -> MenuConfig(user)
                            else -> TelegramConfig()
                        }
                    }
                }
            }
        }
    }
}
