package com.example.escanerpos

import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.Button
import com.journeyapps.barcodescanner.CaptureManager
import com.journeyapps.barcodescanner.DecoratedBarcodeView

/** La cámara de escaneo con un botón para prender y apagar el flash mientras se apunta al código. */
class ScanActivity : Activity() {
    private lateinit var capture: CaptureManager
    private lateinit var barcodeView: DecoratedBarcodeView
    private var torchOn = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_scan)
        barcodeView = findViewById(R.id.zxing_barcode_scanner)
        val torch = findViewById<Button>(R.id.torch)

        if (packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)) {
            // El texto cambia cuando la cámara confirma, no al tocar: si el flash falla, no miente.
            barcodeView.setTorchListener(object : DecoratedBarcodeView.TorchListener {
                override fun onTorchOn() { torchOn = true; torch.text = "Apagar flash" }
                override fun onTorchOff() { torchOn = false; torch.text = "Encender flash" }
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
