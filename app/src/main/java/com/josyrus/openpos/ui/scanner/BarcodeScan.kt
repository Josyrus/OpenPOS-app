package com.josyrus.openpos.ui.scanner

import com.journeyapps.barcodescanner.ScanOptions

/** Cómo se abre la cámara de escaneo (ZXing, sin Google Play services) en cada caso; siempre con botón de flash. */
object BarcodeScan {
    /** Código de barras de un producto. [beep]: sin PC pita el escáner; con PC el pitido lo da la respuesta del POS. */
    fun product(beep: Boolean, prompt: String): ScanOptions = ScanOptions().setPrompt(prompt).setBeepEnabled(beep)
        .setOrientationLocked(false).setCaptureActivity(ScanActivity::class.java)

    /** El QR de Configuración de tienda del POS. */
    fun posQr(prompt: String): ScanOptions = ScanOptions().setPrompt(prompt).setBeepEnabled(false)
        .setDesiredBarcodeFormats(ScanOptions.QR_CODE).setOrientationLocked(false).setCaptureActivity(ScanActivity::class.java)
}
