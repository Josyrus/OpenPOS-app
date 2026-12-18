package com.josyrus.openpos.ui.scanner

import android.content.Context
import com.josyrus.openpos.OpenPosApp
import com.josyrus.openpos.i18n.AppLanguage
import com.josyrus.openpos.R

import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.content.res.ColorStateList
import android.widget.ImageButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.josyrus.openpos.ui.theme.PosGreen
import com.josyrus.openpos.ui.theme.PosSurface
import com.josyrus.openpos.ui.theme.PosText
import com.journeyapps.barcodescanner.CaptureManager
import com.journeyapps.barcodescanner.DecoratedBarcodeView

/** La cámara de escaneo con un botón para prender y apagar el flash mientras se apunta al código. */
class ScanActivity : Activity() {
    private lateinit var capture: CaptureManager
    private lateinit var barcodeView: DecoratedBarcodeView
    private var torchOn = false

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLanguage.wrap(base, (base.applicationContext as OpenPosApp).container.prefs.language))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_scan)
        barcodeView = findViewById(R.id.zxing_barcode_scanner)
        val torch = findViewById<ImageButton>(R.id.torch)
        // Círculo con foco (íconos de Tabler): apagado en el color de las tarjetas del tema, encendido en el acento.
        fun show(on: Boolean) {
            torchOn = on
            torch.setImageResource(if (on) R.drawable.ic_bulb_on else R.drawable.ic_bulb_off)
            torch.backgroundTintList = ColorStateList.valueOf((if (on) PosGreen else PosSurface).toArgb())
            torch.imageTintList = ColorStateList.valueOf((if (on) Color.White else PosText).toArgb())
            torch.contentDescription = if (on) getString(R.string.scanner_turn_off_flash) else getString(R.string.scanner_turn_on_flash)
        }
        show(false)

        if (packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)) {
            // El ícono cambia cuando la cámara confirma, no al tocar: si el flash falla, no miente.
            barcodeView.setTorchListener(object : DecoratedBarcodeView.TorchListener {
                override fun onTorchOn() = show(true)
                override fun onTorchOff() = show(false)
            })
            torch.setOnClickListener { if (torchOn) barcodeView.setTorchOff() else barcodeView.setTorchOn() }
        } else {
            torch.visibility = View.GONE // teléfono sin flash
        }

        capture = CaptureManager(this, barcodeView)
        capture.initializeFromIntent(intent, savedInstanceState)
        capture.decode()
    }

    override fun onResume() { super.onResume(); capture.onResume() }
    override fun onPause() { super.onPause(); capture.onPause() }
    override fun onDestroy() { super.onDestroy(); capture.onDestroy() }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        capture.onSaveInstanceState(outState)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        capture.onRequestPermissionsResult(requestCode, permissions, grantResults) // permiso de cámara
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?) = barcodeView.onKeyDown(keyCode, event) || super.onKeyDown(keyCode, event)
}
