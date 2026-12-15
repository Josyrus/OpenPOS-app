package com.example.escanerpos.ui.local.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.example.escanerpos.domain.initials
import com.example.escanerpos.domain.model.LocalProduct
import com.example.escanerpos.ui.components.rememberImage

/** Foto del producto, ya decodificada; null si no tiene. [load]: lee la foto guardada del producto. */
@Composable
fun rememberPhoto(p: LocalProduct, load: (Long) -> ByteArray?) = rememberImage(remember(p.id, p.hasImage) { if (p.hasImage) load(p.id) else null })

/** Producto sin foto: su emoji, o si no tiene, sus iniciales, en blanco sobre su color. [size]: lado del cuadro. */
@Composable
fun Badge(p: LocalProduct, size: Dp, modifier: Modifier = Modifier) = Box(modifier, contentAlignment = Alignment.Center) {
    if (p.emoji.isNotEmpty()) Text(p.emoji, fontSize = (size.value * 0.45f).sp)
    else Text(initials(p.title), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.36f).sp)
}

/** Último carácter visible de [s] (un emoji compuesto cuenta como uno): el campo de emoji guarda solo uno. */
fun lastGrapheme(s: String): String {
    val it = android.icu.text.BreakIterator.getCharacterInstance().apply { setText(s) }
    val end = it.last(); val start = it.previous()
    return if (start == android.icu.text.BreakIterator.DONE) "" else s.substring(start, end)
}

/** Color fijo por nombre para el producto sin foto: siempre el mismo, se reconoce. */
fun tint(p: LocalProduct) = Color(listOf(0xFF5C6BC0, 0xFF26A69A, 0xFFEF6C00, 0xFF8D6E63, 0xFFAB47BC, 0xFF42A5F5, 0xFF7CB342, 0xFFEC407A)
    .let { it[Math.floorMod(p.title.hashCode(), it.size)] })
