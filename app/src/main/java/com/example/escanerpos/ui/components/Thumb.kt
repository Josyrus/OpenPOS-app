package com.example.escanerpos.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.escanerpos.ui.theme.PosBorder

/** Foto en bytes (JPEG/PNG) lista para pantalla; null si no hay o no se puede leer. */
@Composable
fun rememberImage(bytes: ByteArray?): ImageBitmap? =
    remember(bytes) { bytes?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull() } }

/** Miniatura del producto, o un cuadro gris si no tiene foto. */
@Composable
fun Thumb(bytes: ByteArray?, size: Int = 44) {
    val bitmap = rememberImage(bytes)
    if (bitmap != null) Image(bitmap, contentDescription = null, contentScale = ContentScale.Crop,
        modifier = Modifier.size(size.dp).clip(RoundedCornerShape(6.dp)))
    else Box(Modifier.size(size.dp).background(PosBorder, RoundedCornerShape(6.dp)))
}
