package com.example.escanerpos.domain.print

/** Imagen en blanco y negro para ESC/POS (GS v 0): un bit por punto, renglón por renglón, el más alto a la izquierda. */
object Raster {
    fun escPos(w: Int, h: Int, dark: (x: Int, y: Int) -> Boolean): ByteArray {
        val row = (w + 7) / 8
        val out = ByteArray(8 + row * h)
        byteArrayOf(0x1D, 0x76, 0x30, 0, (row % 256).toByte(), (row / 256).toByte(), (h % 256).toByte(), (h / 256).toByte()).copyInto(out)
        for (y in 0 until h) for (x in 0 until w)
            if (dark(x, y)) { val i = 8 + y * row + x / 8; out[i] = (out[i].toInt() or (0x80 ushr (x % 8))).toByte() }
        return out
    }

    /**
     * Tramado Floyd–Steinberg: grises (0 negro … 255 blanco, renglón por renglón) a puntos negros.
     * El error de cada punto pasa a sus vecinos, así un degradado sale como más o menos puntos y no a dos tonos.
     */
    fun dither(w: Int, h: Int, gray: IntArray): BooleanArray {
        val v = gray.copyOf()
        val dark = BooleanArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            dark[i] = v[i] < 128
            val err = v[i] - if (dark[i]) 0 else 255
            if (x + 1 < w) v[i + 1] += err * 7 / 16
            if (y + 1 < h) {
                if (x > 0) v[i + w - 1] += err * 3 / 16
                v[i + w] += err * 5 / 16
                if (x + 1 < w) v[i + w + 1] += err / 16
            }
        }
        return dark
    }
}
