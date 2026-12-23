package com.josyrus.openpos.device.printer

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.josyrus.openpos.domain.print.Raster
import com.journeyapps.barcodescanner.BarcodeEncoder

/** QR en pantalla o en papel. */
object QrCode {
    fun bitmap(text: String, size: Int = 600): Bitmap = BarcodeEncoder().encodeBitmap(text, BarcodeFormat.QR_CODE, size, size)
    fun escPos(text: String): ByteArray = bitmap(text, 320).let { b -> Raster.escPos(b.width, b.height) { x, y -> b.getPixel(x, y) == Color.BLACK } }
    /** Lo que lee la cámara de cualquier teléfono para conectarse al wifi. */
    fun wifi(ssid: String, password: String): String {
        fun esc(s: String) = s.replace(Regex("([\\\\;,:\"])"), "\\\\$1")
        return "WIFI:T:${if (password.isEmpty()) "nopass" else "WPA"};S:${esc(ssid)};P:${esc(password)};;"
    }
}
