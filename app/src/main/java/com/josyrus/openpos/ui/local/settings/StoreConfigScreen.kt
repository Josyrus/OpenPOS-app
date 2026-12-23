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
import android.Manifest
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeEncoder
import com.josyrus.openpos.data.hub.HubServer
import com.josyrus.openpos.device.hub.HubService

/** Tienda: nombre, logo y dónde va en el ticket. */

@Composable
fun StoreConfigScreen(onUsePc: () -> Unit) {
    val vm = appViewModel { c -> StoreConfigViewModel(c.settings, c.logo, c.printerSettings, c.products, c.strings) { c.hubIdentity } }

    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.settings_store), fontWeight = FontWeight.Bold, color = PosGreenDark)
                Field(vm.name, { vm.name = it }, stringResource(R.string.settings_store_name))
                Button(onClick = vm::saveName, enabled = vm.name.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = PosGreen), shape = RoundedCornerShape(6.dp)) { Text(stringResource(R.string.settings_save_name)) }
            }
        }
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.settings_logo), fontWeight = FontWeight.Bold, color = PosGreenDark)
                Text(stringResource(R.string.settings_logo_hint), color = PosMuted, fontSize = 13.sp)
                LogoImage(96.dp)
                val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                    if (uri != null) vm.pickLogo(uri)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pick.launch("image/*") }, shape = RoundedCornerShape(6.dp)) { Text(stringResource(R.string.settings_choose_image)) }
                    if (vm.hasLogo)
                        TextButton(onClick = vm::removeLogo) { Text(stringResource(R.string.common_remove)) }
                }
            }
        }
        StoreExtras(vm.restaurant)
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Switchline(stringResource(R.string.tables_restaurant_mode), vm.restaurant, onChange = vm::changeRestaurant)
                Text(stringResource(R.string.tables_restaurant_hint), color = PosMuted, fontSize = 13.sp)
            }
        }
        if (vm.restaurant) HubPanel(vm)
        TwoChoice(stringResource(R.string.settings_logo_on_receipt), stringResource(R.string.settings_on_top), stringResource(R.string.settings_in_corner), vm.corner, vm::changeCorner)
        vm.status?.let { Text(it, color = PosMuted) }
        ModeSwitchCard(stringResource(R.string.common_use_with_pc), stringResource(R.string.settings_use_with_pc_hint), onUsePc)
        // Escondido: 7 toques en la versión crean productos de prueba (para enseñar la app o probar la impresora).
        Text(stringResource(R.string.settings_openpos_mobile), color = PosMuted, fontSize = 12.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clickable(interactionSource = null, indication = null) { vm.tapVersion() }
                .padding(8.dp))
        if (vm.askDemo) AlertDialog(
            onDismissRequest = { vm.askDemo = false },
            title = { Text(stringResource(R.string.settings_sample_products)) },
            text = { Text(stringResource(R.string.settings_sample_products_hint, vm.demoCount)) },
            confirmButton = { HideNavigationBar(); TextButton(onClick = vm::addDemo) { Text(stringResource(R.string.common_add)) } },
            dismissButton = { TextButton(onClick = { vm.askDemo = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}

/** Teléfono central: encenderlo y mostrar el QR que escanean los teléfonos de meseros y cocina. */
@Composable
private fun HubPanel(vm: StoreConfigViewModel) {
    val context = LocalContext.current
    // Android 13+: sin este permiso el aviso fijo no se ve, pero el servidor funciona igual.
    val notify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    Panel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Switchline(stringResource(R.string.hub_switch), vm.hub) { on ->
                vm.changeHub(on)
                if (on) {
                    if (Build.VERSION.SDK_INT >= 33) notify.launch(Manifest.permission.POST_NOTIFICATIONS)
                    HubService.start(context)
                } else HubService.stop(context)
            }
            Text(stringResource(R.string.hub_hint), color = PosMuted, fontSize = 13.sp)
            HubService.error?.let { Text(stringResource(R.string.hub_failed, it), color = PosError) }
            if (vm.hub && HubService.running) {
                val ip = remember { HubService.address() }
                val qr = remember(ip) { vm.hubQr(ip)?.let { BarcodeEncoder().encodeBitmap(it, BarcodeFormat.QR_CODE, 600, 600).asImageBitmap() } }
                if (qr == null) Text(stringResource(R.string.hub_no_wifi), color = PosError)
                else {
                    Image(qr, stringResource(R.string.hub_qr_description), Modifier.size(240.dp).align(Alignment.CenterHorizontally))
                    Text("$ip:${HubServer.PORT}", fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterHorizontally))
                }
            }
        }
    }
}
