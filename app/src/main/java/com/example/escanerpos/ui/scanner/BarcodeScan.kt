package com.example.escanerpos.ui.scanner

import com.journeyapps.barcodescanner.ScanOptions

/** Cómo se abre la cámara de escaneo (ZXing, sin Google Play services) en cada caso; siempre con botón de flash. */
object BarcodeScan {
    /** Código de barras de un producto. [beep]: sin PC pita el escáner; con PC el pitido lo da la respuesta del POS. */
    fun product(beep: Boolean): ScanOptions = ScanOptions().setPrompt("Apunta al código de barras").setBeepEnabled(beep)
        .setOrientationLocked(false).setCaptureActivity(ScanActivity::class.java)

    /** El QR de Configuración de tienda del POS. */
    fun posQr(): ScanOptions = ScanOptions().setPrompt("Apunta al código QR del POS").setBeepEnabled(false)
        .setDesiredBarcodeFormats(ScanOptions.QR_CODE).setOrientationLocked(false).setCaptureActivity(ScanActivity::class.java)
}
