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

/** Ajustes: una lista de subsecciones; cada una abre con "← Ajustes" arriba ("atrás" también regresa). */
@Composable
fun SettingsSection(onUsePc: () -> Unit) {
    var sub by rememberSaveable { mutableStateOf("") }
    BackHandler(sub.isNotEmpty()) { sub = "" }
    if (sub.isEmpty()) Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(Triple("tienda", "Tienda", "Nombre y logo"),
            Triple("tema", "Tema", "Color, modo oscuro y cómo se ven los productos"),
            Triple("impresoras", "Impresoras", "Recibos y etiquetas")).forEach { (key, title, detail) ->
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
        TextButton(onClick = { sub = "" }, Modifier.padding(start = 4.dp)) { Text("← Ajustes", fontWeight = FontWeight.Bold) }
        ScreenScope("ajustes-$sub") {
            if (sub == "tienda") StoreConfigScreen(onUsePc)
            else if (sub == "tema") ThemeScreen()
            else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) { PrinterTabs() }
        }
    }
}
