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

/** Tienda: nombre, logo y dónde va en el ticket. */

@Composable
fun StoreConfigScreen(onUsePc: () -> Unit) {
    val vm = appViewModel { StoreConfigViewModel(it.settings, it.logo, it.printerSettings, it.products, it.strings) }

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
