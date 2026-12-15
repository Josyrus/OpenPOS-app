package com.example.escanerpos.ui.chooser

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.escanerpos.ui.components.Panel
import com.example.escanerpos.ui.components.TopBar
import com.example.escanerpos.ui.theme.PosBackground
import com.example.escanerpos.ui.theme.PosGreen
import com.example.escanerpos.ui.theme.PosGreenDark
import com.example.escanerpos.ui.theme.PosMuted

/** Primera vez: ¿solo en este teléfono o como extensión de una PC? */

@Composable
fun ModeChooserScreen(onChoose: (String) -> Unit) {
    Column(Modifier.fillMaxSize().background(PosBackground)) {
        TopBar("OpenPOS", null) {}
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("¿Cómo vas a usar la app?", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
            listOf(
                Triple("local", "Solo en este teléfono", "Tienda completa aquí: vender, cobrar, corte, productos, usuarios e impresora Bluetooth. Sin PC."),
                Triple("pc", "Como extensión de una PC", "Escáner, inventario, devoluciones y fotos para el OpenPOS de escritorio, en la misma red wifi."),
            ).forEach { (mode, title, desc) ->
                Panel(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(desc, color = PosMuted, fontSize = 14.sp)
                        Button(onClick = { onChoose(mode) }, shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PosGreen), modifier = Modifier.fillMaxWidth()) { Text("Elegir") }
                    }
                }
            }
            Text("Puedes cambiarlo después; los datos de cada modo se conservan.", color = PosMuted, fontSize = 13.sp)
        }
    }
}
