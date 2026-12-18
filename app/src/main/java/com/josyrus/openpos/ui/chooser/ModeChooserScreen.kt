package com.josyrus.openpos.ui.chooser

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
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
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.components.TopBar
import com.josyrus.openpos.ui.theme.PosBackground
import com.josyrus.openpos.ui.theme.PosGreen
import com.josyrus.openpos.ui.theme.PosGreenDark
import com.josyrus.openpos.ui.theme.PosMuted

/** Primera vez: ¿solo en este teléfono o como extensión de una PC? */

@Composable
fun ModeChooserScreen(onChoose: (String) -> Unit) {
    Column(Modifier.fillMaxSize().background(PosBackground)) {
        TopBar("OpenPOS", null) {}
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.chooser_title), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
            listOf(
                Triple("local", stringResource(R.string.chooser_local_mode), stringResource(R.string.chooser_local_mode_hint)),
                Triple("pc", stringResource(R.string.chooser_pc_mode), stringResource(R.string.chooser_pc_mode_hint)),
            ).forEach { (mode, title, desc) ->
                Panel(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(desc, color = PosMuted, fontSize = 14.sp)
                        Button(onClick = { onChoose(mode) }, shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PosGreen), modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.chooser_choose)) }
                    }
                }
            }
            Text(stringResource(R.string.chooser_change_later), color = PosMuted, fontSize = 13.sp)
        }
    }
}
