package com.example.escanerpos.ui.pc.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.escanerpos.data.remote.PosConfig
import com.example.escanerpos.ui.common.ScreenScope
import com.example.escanerpos.ui.common.appViewModel
import com.example.escanerpos.ui.components.HideNavigationBar
import com.example.escanerpos.ui.components.ModeSwitchCard
import com.example.escanerpos.ui.components.Panel
import com.example.escanerpos.ui.components.ViewChoice
import com.example.escanerpos.ui.components.scrollbar
import com.example.escanerpos.ui.printers.PrinterTabs
import com.example.escanerpos.ui.scanner.BarcodeScan
import com.journeyapps.barcodescanner.ScanContract
import com.example.escanerpos.ui.theme.PosError
import com.example.escanerpos.ui.theme.PosGreen
import com.example.escanerpos.ui.theme.PosGreenDark
import com.example.escanerpos.ui.theme.PosMuted

/** Configuración del modo PC: sesión, conexión con el POS, vista de la carta e impresoras. */
@Composable
fun PcSettingsScreen(initial: PosConfig, onUseLocal: () -> Unit, sessionUser: String?, onLogout: () -> Unit,
                     unsentDrafts: Int, onSave: (PosConfig) -> Unit) {
    val vm = appViewModel { PcSettingsViewModel(initial, it.prefs) }
    var askLogout by remember { mutableStateOf(false) }
    val qrScanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.let { vm.onQrScanned(it) }?.let(onSave)
    }
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().scrollbar(scroll).verticalScroll(scroll).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Sesión: quién está conectado y el único lugar para cerrarla (con confirmación: no se cierra por un toque sin querer).
        if (sessionUser != null) Panel(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Sesión", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                    Text(sessionUser.ifEmpty { "Conectado" }, color = PosMuted, fontSize = 14.sp)
                }
                OutlinedButton(onClick = { askLogout = true }, shape = RoundedCornerShape(6.dp)) {
                    Text("Cerrar sesión", color = PosError, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (askLogout) AlertDialog(
            onDismissRequest = { askLogout = false },
            title = { Text("¿Cerrar sesión?") },
            text = {
                Text((if (unsentDrafts > 0) "Tienes $unsentDrafts platillo(s) sin enviar a cocina: se perderán. " else "") +
                    "Las mesas y lo ya enviado al POS se quedan. Para volver, inicia sesión con tu usuario.")
            },
            confirmButton = { HideNavigationBar(); Button(onClick = { askLogout = false; onLogout() }) { Text("Cerrar sesión") } },
            dismissButton = { TextButton(onClick = { askLogout = false }) { Text("Cancelar") } },
        )
        if (sessionUser != null) ViewChoice(vm.waiterAsList, vm::setWaiterView) // la carta del mesero: cuadros o lista
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Conexión con el POS", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                Text("Escanea el código QR del POS: Configuración de tienda → Escáner de teléfono → Mostrar código QR "
                    + "(solo el administrador lo ve). O copia los datos a mano.", color = PosMuted, fontSize = 14.sp)
                Button(
                    onClick = {
                        vm.startQrScan()
                        qrScanner.launch(BarcodeScan.posQr())
                    },
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PosGreen),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text("Escanear código QR del POS", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                vm.qrError?.let { Text(it, color = PosError, fontSize = 13.sp) }
                OutlinedTextField(
                    value = vm.ip, onValueChange = { vm.ip = it },
                    label = { Text("IP local del POS") }, placeholder = { Text("192.168.1.50") },
                    singleLine = true, shape = RoundedCornerShape(6.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = vm.port, onValueChange = vm::onPort,
                    label = { Text("Puerto") },
                    singleLine = true, shape = RoundedCornerShape(6.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                // El código va oculto, como en el POS: solo se ve al tocar "Mostrar".
                OutlinedTextField(
                    value = vm.key, onValueChange = { vm.key = it },
                    label = { Text("Código de conexión") },
                    singleLine = true, shape = RoundedCornerShape(6.dp),
                    visualTransformation = if (vm.showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    trailingIcon = { TextButton(onClick = { vm.showKey = !vm.showKey }) { Text(if (vm.showKey) "Ocultar" else "Mostrar") } },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = vm.fingerprint, onValueChange = { vm.fingerprint = it },
                    label = { Text("Huella del certificado") },
                    supportingText = { Text("64 letras y números; aparece como \"Huella\" en el POS") },
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (vm.showInvalid) {
                    Text("Escribe solo la IP (sin http://), el puerto, el código y la huella completa.", color = PosError, fontSize = 13.sp)
                }
            }
        }
        Button(
            onClick = { onSave(vm.config) },
            enabled = vm.valid,
            shape = RoundedCornerShape(6.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PosGreen),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Guardar", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        // Para etiquetas en el modo Etiqueta: la impresora es del teléfono, no del POS.
        ScreenScope("printers") { PrinterTabs() }
        ModeSwitchCard("Usar solo en este teléfono", "Tienda completa sin PC: ventas, productos, usuarios y corte", onUseLocal)
    }
}
