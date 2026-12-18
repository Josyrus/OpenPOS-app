package com.josyrus.openpos.ui.components

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.ui.theme.PosGreen
import com.josyrus.openpos.ui.theme.PosGreenDark
import com.josyrus.openpos.ui.theme.PosMuted

/** Cómo se ven los productos al vender (o la carta del mesero): cuadros con foto o lista de renglones. */
@Composable
fun ViewChoice(asList: Boolean, onChange: (Boolean) -> Unit) = TwoChoice(stringResource(R.string.common_show_products), stringResource(R.string.common_grid), stringResource(R.string.common_list), asList, onChange)

/** Panel con dos opciones; la elegida resaltada. [second]: está elegida la segunda. */
@Composable
fun TwoChoice(title: String, first: String, secondLabel: String, second: Boolean, onChange: (Boolean) -> Unit) = Panel(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontWeight = FontWeight.Bold, color = PosGreenDark)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to first, true to secondLabel).forEach { (list, label) ->
                if (list == second) Button(onClick = {}, Modifier.weight(1f), shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text(label, fontWeight = FontWeight.Bold) }
                else OutlinedButton(onClick = { onChange(list) }, Modifier.weight(1f), shape = RoundedCornerShape(6.dp)) { Text(label) }
            }
        }
    }
}

@Composable
fun Pick(selected: Boolean, label: String, detail: String? = null, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(if (selected) "●" else "○", color = PosGreen, fontSize = 18.sp)
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(label)
            detail?.let { Text(it, color = PosMuted, fontSize = 12.sp) }
        }
    }

/** Tamaños estándar como botones, y "Otro:" que abre un campo para escribir el propio. */
@Composable
fun SizeChoice(title: String, standard: List<Pair<String, String>>, current: String, customLabel: String,
                       valid: (String) -> Boolean, onPick: (String) -> Unit) {
    var custom by remember { mutableStateOf(standard.none { it.first == current }) }
    var text by remember { mutableStateOf(if (custom) current else "") }
    Text(title, color = PosMuted, modifier = Modifier.padding(top = 8.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        standard.forEach { (value, label) ->
            if (!custom && value == current) Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = PosGreen), shape = RoundedCornerShape(6.dp)) { Text(label) }
            else OutlinedButton(onClick = { custom = false; onPick(value) }, shape = RoundedCornerShape(6.dp)) { Text(label) }
        }
        if (custom) Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = PosGreen), shape = RoundedCornerShape(6.dp)) { Text(stringResource(R.string.common_other)) }
        else OutlinedButton(onClick = { custom = true }, shape = RoundedCornerShape(6.dp)) { Text(stringResource(R.string.common_other)) }
    }
    if (custom) OutlinedTextField(text, { t -> text = t; if (valid(t.trim())) onPick(t.trim()) }, singleLine = true, shape = RoundedCornerShape(6.dp),
        label = { Text(customLabel) }, isError = text.isNotEmpty() && !valid(text.trim()), modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
}
