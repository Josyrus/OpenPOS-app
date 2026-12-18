package com.josyrus.openpos.ui.local.settings

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
import com.josyrus.openpos.i18n.AppLanguage
import com.josyrus.openpos.ui.components.LanguageChoice

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.BigButton
import com.josyrus.openpos.ui.components.Field
import com.josyrus.openpos.ui.components.HideNavigationBar
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.components.Switchline
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosGreen
import com.josyrus.openpos.ui.theme.PosGreenDark
import com.josyrus.openpos.ui.theme.PosMuted
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Switch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import com.josyrus.openpos.ui.common.ScreenScope
import com.josyrus.openpos.ui.components.LogoImage
import com.josyrus.openpos.ui.components.ModeSwitchCard
import com.josyrus.openpos.ui.components.TwoChoice
import com.josyrus.openpos.ui.components.ViewChoice
import com.josyrus.openpos.ui.printers.PrinterTabs
import com.josyrus.openpos.ui.theme.PosGreenLight
import com.josyrus.openpos.ui.theme.PosThemes

/** Ajustes: una lista de subsecciones; cada una abre con "← Ajustes" arriba ("atrás" también regresa). */
@Composable
fun SettingsSection(onUsePc: () -> Unit) {
    var sub by rememberSaveable { mutableStateOf("") }
    BackHandler(sub.isNotEmpty()) { sub = "" }
    if (sub.isEmpty()) Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(Triple("tienda", stringResource(R.string.settings_store), stringResource(R.string.settings_name_and_logo)),
            Triple("tema", stringResource(R.string.settings_theme), stringResource(R.string.settings_theme_hint)),
            Triple("impresoras", stringResource(R.string.settings_printers), stringResource(R.string.settings_receipts_and_labels)),
            Triple("idioma", stringResource(R.string.common_language), AppLanguage.choices.values.joinToString())).forEach { (key, title, detail) ->
            Panel(Modifier.fillMaxWidth().clickable { sub = key }) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(detail, color = PosMuted, fontSize = 13.sp)
                    }
                    Text("›", fontSize = 24.sp, color = PosMuted)
                }
            }
        }
    } else Column(Modifier.fillMaxSize()) {
        TextButton(onClick = { sub = "" }, Modifier.padding(start = 4.dp)) { Text(stringResource(R.string.settings_back), fontWeight = FontWeight.Bold) }
        ScreenScope("ajustes-$sub") {
            if (sub == "tienda") StoreConfigScreen(onUsePc)
            else if (sub == "tema") ThemeScreen()
            else if (sub == "idioma") Column(Modifier.fillMaxSize().padding(12.dp)) { LanguageChoice() }
            else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) { PrinterTabs() }
        }
    }
}
