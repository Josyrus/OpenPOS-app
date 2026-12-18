package com.josyrus.openpos.domain.print

/**
 * Etiqueta de anaquel en ESC/POS: nombre, precio grande y código de barras CODE128, que lee cualquier lector.
 * Una por copia, separadas por unos renglones; corta al final (si la impresora tiene cuchilla).
 */
object Label {
    fun escPos(title: String, price: String, barcode: String, width: Int, copies: Int = 1): ByteArray {
        val code = Receipt.plain(barcode).take(40)
        require(code.isNotEmpty()) { "Sin código de barras" } // la pantalla no deja imprimir sin código
        val one = ArrayList<Byte>()
        fun add(vararg b: Int) = b.forEach { one.add(it.toByte()) }
        fun add(s: String) = s.toByteArray(Charsets.US_ASCII).forEach { one.add(it) }
        add(0x1B, 0x61, 1)                         // centrado
        add(0x1B, 0x45, 1); add(Receipt.plain(title).take(width) + "\n"); add(0x1B, 0x45, 0) // nombre en negritas
        add(0x1D, 0x21, 0x11); add(Receipt.plain(price) + "\n"); add(0x1D, 0x21, 0x00)    // precio a doble tamaño
        add(0x1D, 0x68, 80)                         // alto de las barras (puntos)
        add(0x1D, 0x77, if (code.length > 14 && width < 48) 1 else 2) // ancho: en 58 mm, códigos largos más delgados
        add(0x1D, 0x48, 2)                          // números legibles debajo
        add(0x1D, 0x6B, 73, code.length + 2, '{'.code, 'B'.code); add(code) // GS k 73 = CODE128, juego B
        add(0x1B, 0x64, 3)                          // separación entre etiquetas
        val body = one.toByteArray()
        val init = byteArrayOf(0x1B, 0x40)
        val cut = byteArrayOf(0x1B, 0x64, 2, 0x1D, 0x56, 1)
        return init + (1..copies.coerceIn(1, 50)).fold(ByteArray(0)) { acc, _ -> acc + body } + cut
    }
}
