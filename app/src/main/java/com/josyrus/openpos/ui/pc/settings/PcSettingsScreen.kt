package com.josyrus.openpos.ui.pc.settings

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
import com.josyrus.openpos.ui.components.About
import com.josyrus.openpos.ui.components.LanguageChoice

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
import com.josyrus.openpos.data.remote.PosConfig
import com.josyrus.openpos.ui.common.ScreenScope
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.HideNavigationBar
import com.josyrus.openpos.ui.components.ModeSwitchCard
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.components.ViewChoice
import com.josyrus.openpos.ui.components.scrollbar
import com.josyrus.openpos.ui.printers.PrinterTabs
import com.josyrus.openpos.ui.scanner.BarcodeScan
import com.journeyapps.barcodescanner.ScanContract
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosGreen
import com.josyrus.openpos.ui.theme.PosGreenDark
import com.josyrus.openpos.ui.theme.PosMuted

/** Configuración del modo PC: sesión, conexión con el POS, vista de la carta e impresoras. */
@Composable
fun PcSettingsScreen(initial: PosConfig, onUseLocal: () -> Unit, sessionUser: String?, onLogout: () -> Unit,
                     unsentDrafts: Int, onSave: (PosConfig) -> Unit) {
    val vm = appViewModel { PcSettingsViewModel(initial, it.prefs, it.strings) }
    var askLogout by remember { mutableStateOf(false) }
    val qrPrompt = stringResource(R.string.scanner_point_at_qr)
    val qrScanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.let { vm.onQrScanned(it) }?.let(onSave)
    }
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().scrollbar(scroll).verticalScroll(scroll).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Sesión: quién está conectado y el único lugar para cerrarla (con confirmación: no se cierra por un toque sin querer).
        if (sessionUser != null) Panel(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.pc_settings_session), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                    Text(sessionUser.ifEmpty { stringResource(R.string.pc_settings_connected) }, color = PosMuted, fontSize = 14.sp)
                }
                OutlinedButton(onClick = { askLogout = true }, shape = RoundedCornerShape(6.dp)) {
                    Text(stringResource(R.string.pc_settings_sign_out), color = PosError, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (askLogout) AlertDialog(
            onDismissRequest = { askLogout = false },
            title = { Text(stringResource(R.string.pc_settings_sign_out_confirm)) },
            text = {
                Text((if (unsentDrafts > 0) stringResource(R.string.pc_settings_unsent_dishes, unsentDrafts) else "") +
                    stringResource(R.string.pc_settings_sign_out_hint))
            },
            confirmButton = { HideNavigationBar(); Button(onClick = { askLogout = false; onLogout() }) { Text(stringResource(R.string.pc_settings_sign_out)) } },
            dismissButton = { TextButton(onClick = { askLogout = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
        if (sessionUser != null) ViewChoice(vm.waiterAsList, vm::setWaiterView) // la carta del mesero: cuadros o lista
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.pc_settings_connection_to_pos), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                Text(stringResource(R.string.pc_settings_qr_hint), color = PosMuted, fontSize = 14.sp)
                Button(
                    onClick = {
                        vm.startQrScan()
                        qrScanner.launch(BarcodeScan.posQr(qrPrompt))
                    },
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PosGreen),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text(stringResource(R.string.pc_settings_scan_qr), fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                vm.qrError?.let { Text(it, color = PosError, fontSize = 13.sp) }
                OutlinedTextField(
                    value = vm.ip, onValueChange = { vm.ip = it },
                    label = { Text(stringResource(R.string.pc_settings_ip)) }, placeholder = { Text("192.168.1.50") },
                    singleLine = true, shape = RoundedCornerShape(6.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = vm.port, onValueChange = vm::onPort,
                    label = { Text(stringResource(R.string.pc_settings_port)) },
                    singleLine = true, shape = RoundedCornerShape(6.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                // El código va oculto, como en el POS: solo se ve al tocar "Mostrar".
                OutlinedTextField(
                    value = vm.key, onValueChange = { vm.key = it },
                    label = { Text(stringResource(R.string.pc_settings_connection_code)) },
                    singleLine = true, shape = RoundedCornerShape(6.dp),
                    visualTransformation = if (vm.showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    trailingIcon = { TextButton(onClick = { vm.showKey = !vm.showKey }) { Text(if (vm.showKey) stringResource(R.string.pc_settings_hide) else stringResource(R.string.pc_settings_show)) } },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = vm.fingerprint, onValueChange = { vm.fingerprint = it },
                    label = { Text(stringResource(R.string.pc_settings_certificate_fingerprint)) },
                    supportingText = { Text(stringResource(R.string.pc_settings_fingerprint_hint)) },
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (vm.showInvalid) {
                    Text(stringResource(R.string.pc_settings_manual_hint), color = PosError, fontSize = 13.sp)
                }
            }
        }
        Button(
            onClick = { onSave(vm.config) },
            enabled = vm.valid,
            shape = RoundedCornerShape(6.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PosGreen),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(stringResource(R.string.common_save), fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        // Para etiquetas en el modo Etiqueta: la impresora es del teléfono, no del POS.
        LanguageChoice()
        ScreenScope("printers") { PrinterTabs() }
        ModeSwitchCard(stringResource(R.string.pc_settings_use_local), stringResource(R.string.pc_settings_local_mode_hint), onUseLocal)
        About()
    }
}
