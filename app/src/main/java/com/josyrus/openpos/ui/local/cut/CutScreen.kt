package com.josyrus.openpos.ui.local.cut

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

/** Corte de caja: cuánto debe haber en caja, el efectivo contado y los cortes anteriores. */

@Composable
fun CutScreen(user: LocalUser) {
    val vm = appViewModel { CutViewModel(user, it.cashCuts, it.strings) }
    val summary = vm.summary
    Column(Modifier.fillMaxSize().imePadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.cut_since_last_cash_cut), fontWeight = FontWeight.Bold, color = PosGreenDark)
                Text(stringResource(R.string.cut_sales_expected, summary.salesCount, Money.format(summary.expectedCents)), fontSize = 18.sp)
                Field(vm.counted, vm::onCounted, stringResource(R.string.cut_cash_counted), KeyboardType.Decimal)
                vm.result?.let { Text(it, fontWeight = FontWeight.Bold) }
            }
        }
        BigButton(stringResource(R.string.cut_do_cash_cut), vm.canCut, vm::cut)
        Text(stringResource(R.string.cut_previous_cash_cuts), fontWeight = FontWeight.Bold)
        Panel(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn {
                items(vm.history) { c ->
                    val diff = c.countedCents - c.expectedCents
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text("${c.date} · ${c.userName}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(stringResource(R.string.cut_sales_counted, c.salesCount, Money.format(c.expectedCents), Money.format(c.countedCents)) +
                            if (diff != 0L) " · " + stringResource(R.string.cut_difference, Money.format(diff)) else "",
                            fontSize = 13.sp, color = if (diff == 0L) PosMuted else PosError)
                    }
                }
            }
        }
    }
}
