package com.example.escanerpos.domain.print

/** Lo que la app sabe de cada impresora por el nombre con que aparece en Bluetooth. */
object PrinterModels {
    /**
     * Ancho del rollo (mm) → letras por renglón (fuente A: 12 puntos a 203 dpi). Los estándar imprimen 48 y 72 mm;
     * otro ancho: se calcula con 4 mm de margen por lado.
     */
    fun receiptChars(paperMm: Int) = when (paperMm) {
        58 -> 32
        80 -> 48
        else -> ((paperMm - 8) * 8 / 12).coerceAtLeast(16)
    }

    /**
     * La clase Bluetooth dice "impresora": clase mayor de imagen (0x0600) con el bit de impresora (0x80).
     * No dice si es de recibos o de etiquetas: eso lo elige el usuario.
     */
    fun isPrinterClass(deviceClass: Int) = (deviceClass and 0x1F00) == 0x0600 && (deviceClass and 0x80) != 0

    /** "40x30" → 40 a 30; null si no es un tamaño válido (ancho 10–50 mm, el cabezal de la M110; alto 10–200). */
    fun labelSize(s: String): Pair<Int, Int>? {
        val (w, h) = s.split("x").takeIf { it.size == 2 }?.map { it.trim().toIntOrNull() ?: return null } ?: return null
        return if (w in 10..50 && h in 10..200) w to h else null
    }
}
