package com.example.escanerpos.device.logo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/** Logo de la tienda (modo sin PC): un PNG en este teléfono, con su transparencia. */
class LogoRepository(private val context: Context) {
    private val _version = MutableStateFlow(0)
    /** Cambia al elegir o quitar el logo: lo que lo muestra se vuelve a leer. */
    val version: StateFlow<Int> = _version

    private val file get() = File(context.filesDir, "logo.png")

    /** Copia la imagen elegida, reducida a 512 px. Falso si no se pudo leer. */
    fun save(uri: Uri): Boolean = runCatching {
        val bmp = context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it) } ?: return false
        val scale = minOf(1f, 512f / maxOf(bmp.width, bmp.height))
        val small = Bitmap.createScaledBitmap(bmp, maxOf(1, (bmp.width * scale).toInt()), maxOf(1, (bmp.height * scale).toInt()), true)
        file.outputStream().use { small.compress(Bitmap.CompressFormat.PNG, 100, it) }
        _version.value++
        true
    }.getOrDefault(false)

    fun remove() { file.delete(); _version.value++ }

    fun exists() = file.exists()

    fun bitmap(): Bitmap? = file.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
}
