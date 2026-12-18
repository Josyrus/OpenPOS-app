package com.josyrus.openpos.ui.components

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.domain.formatQty
import com.josyrus.openpos.domain.parseQuantity
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosGreen
import com.josyrus.openpos.ui.theme.PosGreenDark
import com.josyrus.openpos.ui.theme.PosMuted
import com.josyrus.openpos.ui.theme.PosSurface
import com.josyrus.openpos.ui.theme.PosText

/**
 * Todo del producto, desde abajo (2/3 de la pantalla): foto que se desvanece, nombre completo, descripción, precio,
 * y cuántos lleva con − / + o escrito a mano. Sube con el teclado para ver lo que se escribe. Sin PC y mesero.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailSheet(photo: ImageBitmap?, background: Color, title: String, category: String, description: String, price: String,
                         byWeight: Boolean, maxQty: Double = 100000.0, placeholder: @Composable () -> Unit = {},
                         total: (Double) -> String, onDismiss: () -> Unit, onAdd: (Double) -> Unit) {
    var text by remember(title) { mutableStateOf("1") }
    val q = parseQuantity(text, byWeight)?.takeIf { it <= maxQty }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        // Teclado o botones del sistema (si se asoman): "Agregar" siempre queda arriba de ellos.
        containerColor = PosSurface, contentWindowInsets = { WindowInsets.ime.union(WindowInsets.navigationBars) }) {
        HideNavigationBar()
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.66f).verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().height(220.dp).background(background)) {
                if (photo != null) Image(photo, title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else placeholder()
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to PosSurface)))
            }
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold) // completo: aquí no se corta
                if (category.isNotEmpty()) Text(category, color = PosMuted, fontSize = 13.sp)
                Text(description.ifEmpty { stringResource(R.string.common_no_description) }, color = if (description.isEmpty()) PosMuted else PosText)
                Text(price, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Por kilo no tiene caso contar de uno en uno: se escriben los kilos.
                    if (!byWeight) SheetStep("−", stringResource(R.string.common_one_less), PosError, enabled = (q ?: 0.0) > 1) { text = formatQty((q ?: 2.0) - 1) }
                    OutlinedTextField(text, { text = it }, singleLine = true, shape = RoundedCornerShape(6.dp),
                        label = { Text(if (byWeight) stringResource(R.string.common_kilos) else stringResource(R.string.common_quantity)) },
                        textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center, fontSize = 20.sp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f), isError = q == null)
                    if (!byWeight) SheetStep("+", stringResource(R.string.common_one_more), PosGreen, enabled = (q ?: 0.0) < maxQty) { text = formatQty((q ?: 0.0) + 1) }
                }
                Button(onClick = { onAdd(q!!) }, enabled = q != null, modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(8.dp), colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) {
                    Text(stringResource(R.string.common_add) + (q?.let { " · " + total(it) } ?: ""),
                        fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SheetStep(symbol: String, description: String, color: Color, enabled: Boolean = true, onClick: () -> Unit) =
    Button(onClick = onClick, enabled = enabled, shape = CircleShape, contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color), modifier = Modifier.size(52.dp).semantics { contentDescription = description }) {
        Text(symbol, fontSize = 26.sp, fontWeight = FontWeight.Bold)
    }
