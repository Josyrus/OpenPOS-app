package com.josyrus.openpos.ui.components

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.ui.theme.PosGreen

/** Barra verde con título y botón tipo píldora, igual que la del POS. */
@Composable
fun TopBar(title: String, action: String?, onMenu: (() -> Unit)? = null, onAction: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(PosGreen).statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val menuLabel = stringResource(R.string.common_open_menu)
        if (onMenu != null) Text("☰", color = Color.White, fontSize = 26.sp,
            modifier = Modifier.padding(end = 12.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onMenu).padding(horizontal = 6.dp)
                .semantics { contentDescription = menuLabel })
        Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (action != null) {
            OutlinedButton(
                onClick = onAction,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White.copy(alpha = 0.15f), contentColor = Color.White),
            ) { Text(action, fontWeight = FontWeight.Bold) }
        }
    }
}
