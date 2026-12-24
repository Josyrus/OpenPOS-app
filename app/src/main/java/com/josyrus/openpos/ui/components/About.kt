package com.josyrus.openpos.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.R
import com.josyrus.openpos.ui.theme.PosGreenDark
import com.josyrus.openpos.ui.theme.PosMuted

/** Acerca de: versión, enlaces del proyecto, autor y créditos. Lo mismo que Configuración → Acerca de en el escritorio. */
@Composable
fun About() {
    val context = LocalContext.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    var showCredits by rememberSaveable { mutableStateOf(false) }
    Panel(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                // El dibujo del lanzador trae margen para sus recortes: aquí sale más grande que el cuadro para llenarlo.
                Box(Modifier.size(80.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFFEF6C00)), Alignment.Center) {
                    Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(120.dp))
                }
                Text("OpenPOS $version", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text(stringResource(R.string.settings_about_description), color = PosMuted, fontSize = 13.sp, textAlign = TextAlign.Center)
            }
            Link(stringResource(R.string.settings_about_website), "josyrus.github.io/OpenPOS-Page")
            Link(stringResource(R.string.settings_about_app_code), "github.com/Josyrus/OpenPOS-app")
            Link(stringResource(R.string.settings_about_desktop), "github.com/Josyrus/OpenPOS")
            // Al publicarse: Link("F-Droid", "f-droid.org/packages/com.josyrus.openpos")
            Column {
                Text("F-Droid", color = PosMuted, fontSize = 13.sp)
                Text(stringResource(R.string.settings_about_soon))
            }
            Link(stringResource(R.string.settings_about_author) + " (josyrus)", "github.com/Josyrus")
            TextButton(onClick = { showCredits = !showCredits }) {
                Text(stringResource(R.string.settings_about_credits) + if (showCredits) " ▴" else " ▾", fontWeight = FontWeight.Bold, color = PosGreenDark)
            }
            if (showCredits) Text(remember { context.assets.open("CREDITOS.txt").bufferedReader().use { it.readText() } }, fontSize = 12.sp)
        }
    }
}

@Composable
private fun Link(name: String, address: String) {
    val uri = LocalUriHandler.current
    // Sin navegador instalado openUri lanza una excepción: la dirección queda a la vista para copiarla.
    Column(Modifier.fillMaxWidth().clickable { runCatching { uri.openUri("https://$address") } }) {
        Text(name, color = PosMuted, fontSize = 13.sp)
        Text(address, color = PosGreenDark)
    }
}
