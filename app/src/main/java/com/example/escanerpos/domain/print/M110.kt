package com.example.escanerpos.domain.print

/**
 * Phomemo M110 (y M120/M220): solo imprime imágenes. Bytes de phomemo-tools (github.com/vivier/phomemo-tools,
 * cups/filter/rastertopm110.py), capturados de la impresora real: velocidad 5, densidad 10, etiquetas con separación.
 */
object M110 {
    private val header = byteArrayOf(0x1B, 0x4E, 0x0D, 5, 0x1B, 0x4E, 0x04, 10, 0x1F, 0x11, 0x0A)
    private val footer = byteArrayOf(0x1F, 0xF0.toByte(), 0x05, 0x00, 0x1F, 0xF0.toByte(), 0x03, 0x00)

    /** [raster]: la etiqueta de [Raster.escPos]; se repite completa por copia (la impresora salta sola al hueco). */
    fun job(raster: ByteArray, copies: Int): ByteArray =
        (1..copies.coerceIn(1, 50)).fold(ByteArray(0)) { acc, _ -> acc + header + raster + footer }
}
