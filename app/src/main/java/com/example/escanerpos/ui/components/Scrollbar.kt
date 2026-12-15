package com.example.escanerpos.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.example.escanerpos.ui.theme.PosMuted

// Barra visible a la derecha: Compose no la dibuja sola. Va antes de verticalScroll para medir la ventana, no el contenido.
fun Modifier.scrollbar(state: ScrollState): Modifier = drawWithContent {
    drawContent()
    if (state.maxValue > 0) {
        val bar = size.height * size.height / (size.height + state.maxValue)
        val y = state.value.toFloat() / state.maxValue * (size.height - bar)
        drawRoundRect(PosMuted.copy(alpha = 0.6f), Offset(size.width - 6.dp.toPx(), y), Size(4.dp.toPx(), bar), CornerRadius(2.dp.toPx()))
    }
}
