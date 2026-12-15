package com.example.escanerpos.ui.local.cut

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

/** Corte de caja: cuánto debe haber en caja, el efectivo contado y los cortes anteriores. */

@Composable
fun CutScreen(user: LocalUser) {
    val vm = appViewModel { CutViewModel(user, it.cashCuts) }
    val summary = vm.summary
    Column(Modifier.fillMaxSize().imePadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Desde el último corte", fontWeight = FontWeight.Bold, color = PosGreenDark)
                Text("${summary.salesCount} ventas · esperado en caja: ${Money.format(summary.expectedCents)}", fontSize = 18.sp)
                Field(vm.counted, vm::onCounted, "Efectivo contado", KeyboardType.Decimal)
                vm.result?.let { Text(it, fontWeight = FontWeight.Bold) }
            }
        }
        BigButton("Hacer corte", vm.canCut, vm::cut)
        Text("Cortes anteriores", fontWeight = FontWeight.Bold)
        Panel(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn {
                items(vm.history) { c ->
                    val diff = c.countedCents - c.expectedCents
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text("${c.date} · ${c.userName}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("${c.salesCount} ventas · esperado ${Money.format(c.expectedCents)} · contado ${Money.format(c.countedCents)}" +
                            if (diff != 0L) " · diferencia ${Money.format(diff)}" else "",
                            fontSize = 13.sp, color = if (diff == 0L) PosMuted else PosError)
                    }
                }
            }
        }
    }
}
