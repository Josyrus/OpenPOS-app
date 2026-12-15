package com.example.escanerpos.device.printer

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.example.escanerpos.domain.print.Raster

/** Etiqueta de anaquel dibujada como imagen, para impresoras que solo imprimen imágenes (Phomemo M110). */
object LabelImage {
    /** Puntos a 203 dpi (8 por mm): nombre (2 renglones máx.), precio grande y código de barras con sus números. */
    fun raster(title: String, price: String, barcode: String, widthMm: Int, heightMm: Int): ByteArray {
        val w = widthMm * 8; val h = heightMm * 8; val m = 8 // 1 mm de margen
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp).apply { drawColor(Color.WHITE) }
        val inner = w - 2 * m
        // Nombre: arriba, hasta 2 renglones, cortado con "…".
        val name = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = h * 0.11f; typeface = Typeface.DEFAULT_BOLD }
        val layout = StaticLayout.Builder.obtain(title, 0, title.length, name, inner).setMaxLines(2)
            .setEllipsize(TextUtils.TruncateAt.END).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
        canvas.save(); canvas.translate(m.toFloat(), m.toFloat()); layout.draw(canvas); canvas.restore()
        var y = m + layout.height + h * 0.02f
        // Precio: lo más grande.
        val big = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = h * 0.2f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
        y -= big.ascent()
        canvas.drawText(price, w / 2f, y, big)
        y += big.descent() + h * 0.02f
        // Código de barras CODE128 (lo lee cualquier lector) con sus números debajo.
        val digits = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = h * 0.08f; textAlign = Paint.Align.CENTER }
        val barsH = (h - m - y - (digits.descent() - digits.ascent())).toInt()
        if (barsH > 8) {
            val bars = MultiFormatWriter().encode(barcode, BarcodeFormat.CODE_128, inner, barsH, mapOf(EncodeHintType.MARGIN to 0))
            val black = Paint().apply { color = Color.BLACK }
            for (bx in 0 until bars.width) if (bars[bx, 0]) canvas.drawRect(m + bx.toFloat(), y, m + bx + 1f, y + barsH, black)
            canvas.drawText(barcode, w / 2f, y + barsH - digits.ascent(), digits)
        }
        val px = IntArray(w * h).also { bmp.getPixels(it, 0, w, 0, 0, w, h) }
        return Raster.escPos(w, h) { x, yy -> Color.red(px[yy * w + x]) < 128 } // negro y blanco: texto y barras nítidos
    }
}
