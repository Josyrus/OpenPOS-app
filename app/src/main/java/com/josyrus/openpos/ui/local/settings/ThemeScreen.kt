package com.josyrus.openpos.ui.local.settings

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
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
import com.josyrus.openpos.ui.theme.ThemeManager

/** Nombre guardado de cada color (el mismo que en el POS de escritorio) -> su texto en pantalla. */
private val themeLabels = mapOf("Naranja" to R.string.theme_orange, "Rojo" to R.string.theme_red, "Verde" to R.string.theme_green, "Verde azulado" to R.string.theme_teal, "Azul" to R.string.theme_blue,
    "Morado" to R.string.theme_purple, "Vino" to R.string.theme_wine, "Grafito" to R.string.theme_graphite)

/** Tema: color, claro u oscuro, y cuadros o lista al vender. Se guarda en este teléfono. */
@Composable
fun ThemeScreen() {
    val vm = appViewModel { ThemeViewModel(it.theme, it.settings, it::readText) }
    val pickTheme = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.loadCustom(uri) }
    val theme = vm.theme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.settings_theme), fontWeight = FontWeight.Bold, color = PosGreenDark)
                Switchline(stringResource(R.string.settings_dark_mode), vm.dark, onChange = vm::changeDark)
                Text(stringResource(R.string.settings_color), color = PosMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                PosThemes.forEach { (label, accent) ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                        .clickable { vm.pickTheme(label) }
                        .background(if (theme == label) PosGreenLight else Color.Transparent).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(28.dp).background(accent, CircleShape))
                        Text(stringResource(themeLabels.getValue(label)), Modifier.weight(1f), fontWeight = if (theme == label) FontWeight.Bold else FontWeight.Normal)
                        if (theme == label) Text("✓", color = PosGreenDark, fontWeight = FontWeight.Bold)
                    }
                }
                // Tema personalizado: archivo .opostema que solo cambia colores.
                vm.customName?.let { name ->
                    val on = theme == ThemeManager.CUSTOM
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { vm.pickTheme(ThemeManager.CUSTOM) }
                        .background(if (on) PosGreenLight else Color.Transparent).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(28.dp).background(PosGreen, CircleShape))
                        Text(name.ifEmpty { stringResource(R.string.theme_custom) }, Modifier.weight(1f), fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
                        if (on) Text("✓", color = PosGreenDark, fontWeight = FontWeight.Bold)
                    }
                }
                Text(stringResource(R.string.theme_custom_hint), color = PosMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                OutlinedButton(onClick = { pickTheme.launch(arrayOf("*/*")) }, shape = RoundedCornerShape(6.dp)) { Text(stringResource(R.string.theme_load)) }
                vm.error?.let { Text(stringResource(it.message, it.arg), color = PosError, fontSize = 13.sp) }
            }
        }
        ViewChoice(vm.asList, vm::setList)
    }
}
