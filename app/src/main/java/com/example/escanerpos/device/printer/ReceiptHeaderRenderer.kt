package com.example.escanerpos.device.printer

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.example.escanerpos.data.local.SettingsRepository
import com.example.escanerpos.device.logo.LogoRepository
import com.example.escanerpos.domain.print.Raster

/** Dibuja el encabezado del ticket con el logo de la tienda, listo para la impresora. */
class ReceiptHeaderRenderer(private val logo: LogoRepository, private val settings: SettingsRepository,
                            private val printerSettings: PrinterSettings) {
    /**
     * Encabezado del ticket en puntos de impresora (58 mm = 384, 80 mm = 576), o nulo sin logo.
     * Arriba: el logo centrado en 200×110. En la esquina: el logo chico y el nombre a su lado (va dentro de la imagen).
     */
    fun render(width: Int): ByteArray? {
        val logo = logo.bitmap() ?: return null
        val dots = width * 12 // letras por renglón × 12 puntos (58 mm = 384, 80 mm = 576)
        val corner = printerSettings.logoInCorner
        val box = if (corner) 72f else 0f
        val s = if (corner) minOf(box / logo.width, box / logo.height) else minOf(200f / logo.width, 110f / logo.height, 1.5f)
        val w = maxOf(1, (logo.width * s).toInt()); val h = maxOf(1, (logo.height * s).toInt())
        val out = Bitmap.createBitmap(if (corner) dots else w, if (corner) box.toInt() else h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE) // lo transparente es papel
        canvas.drawBitmap(logo, null, RectF(0f, if (corner) (box - h) / 2 else 0f, w.toFloat(), (if (corner) (box - h) / 2 else 0f) + h),
            Paint(Paint.FILTER_BITMAP_FLAG))
        if (corner) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 30f; typeface = Typeface.DEFAULT_BOLD }
            val x = w + 14f
            var name = settings.storeName
            while (name.length > 1 && paint.measureText(name) > dots - x) name = name.dropLast(1)
            canvas.drawText(name, x, box / 2 - (paint.ascent() + paint.descent()) / 2, paint)
        }
        val px = IntArray(out.width * out.height).also { out.getPixels(it, 0, out.width, 0, 0, out.width, out.height) }
        val gray = IntArray(px.size) { (Color.red(px[it]) * 299 + Color.green(px[it]) * 587 + Color.blue(px[it]) * 114) / 1000 }
        val dark = Raster.dither(out.width, out.height, gray) // degradados como puntos, no a dos tonos
        return Raster.escPos(out.width, out.height) { x, y -> dark[y * out.width + x] }
    }
}
