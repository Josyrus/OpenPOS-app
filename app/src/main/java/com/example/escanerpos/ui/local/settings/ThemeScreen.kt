package com.example.escanerpos.ui.local.settings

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
import com.example.escanerpos.domain.Money
import com.example.escanerpos.domain.model.LocalUser
import com.example.escanerpos.ui.common.appViewModel
import com.example.escanerpos.ui.components.BigButton
import com.example.escanerpos.ui.components.Field
import com.example.escanerpos.ui.components.HideNavigationBar
import com.example.escanerpos.ui.components.Panel
import com.example.escanerpos.ui.components.Switchline
import com.example.escanerpos.ui.theme.PosError
import com.example.escanerpos.ui.theme.PosGreen
import com.example.escanerpos.ui.theme.PosGreenDark
import com.example.escanerpos.ui.theme.PosMuted
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Switch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import com.example.escanerpos.ui.common.ScreenScope
import com.example.escanerpos.ui.components.LogoImage
import com.example.escanerpos.ui.components.ModeSwitchCard
import com.example.escanerpos.ui.components.TwoChoice
import com.example.escanerpos.ui.components.ViewChoice
import com.example.escanerpos.ui.printers.PrinterTabs
import com.example.escanerpos.ui.theme.PosGreenLight
import com.example.escanerpos.ui.theme.PosThemes

/** Tema: color, claro u oscuro, y cuadros o lista al vender. Se guarda en este teléfono. */
@Composable
fun ThemeScreen() {
    val vm = appViewModel { ThemeViewModel(it.theme, it.settings) }
    val theme = vm.theme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Tema", fontWeight = FontWeight.Bold, color = PosGreenDark)
                Switchline("Modo oscuro", vm.dark, onChange = vm::changeDark)
                Text("Color", color = PosMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                PosThemes.forEach { (label, accent) ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                        .clickable { vm.pickTheme(label) }
                        .background(if (theme == label) PosGreenLight else Color.Transparent).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(28.dp).background(accent, CircleShape))
                        Text(label, Modifier.weight(1f), fontWeight = if (theme == label) FontWeight.Bold else FontWeight.Normal)
                        if (theme == label) Text("✓", color = PosGreenDark, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        ViewChoice(vm.asList, vm::setList)
    }
}
