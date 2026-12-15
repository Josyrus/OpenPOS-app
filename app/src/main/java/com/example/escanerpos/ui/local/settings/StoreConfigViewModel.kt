package com.example.escanerpos.ui.local.settings

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.escanerpos.data.local.DemoProducts
import com.example.escanerpos.data.local.ProductRepository
import com.example.escanerpos.data.local.SettingsRepository
import com.example.escanerpos.device.logo.LogoRepository
import com.example.escanerpos.device.printer.PrinterSettings

/** Tienda: nombre, logo, dónde va el logo en el ticket y, escondido, productos de prueba. */
class StoreConfigViewModel(private val settings: SettingsRepository, private val logo: LogoRepository,
                           private val printerSettings: PrinterSettings, private val products: ProductRepository) : ViewModel() {
    var name by mutableStateOf(settings.storeName)
    var status by mutableStateOf<String?>(null)
        private set
    var corner by mutableStateOf(printerSettings.logoInCorner)
        private set
    var hasLogo by mutableStateOf(logo.exists())
        private set
    var askDemo by mutableStateOf(false)
    private var taps = 0
    val demoCount = DemoProducts.size

    fun saveName() { settings.set("store_name", name.trim()); status = "Guardado" }
    fun pickLogo(uri: Uri) { status = if (logo.save(uri)) "Logo guardado" else "No se pudo leer la imagen"; hasLogo = logo.exists() }
    fun removeLogo() { logo.remove(); hasLogo = false; status = "Logo quitado" }
    fun changeCorner(on: Boolean) { corner = on; printerSettings.logoInCorner = on }

    /** 7 toques en la versión piden crear productos de prueba. */
    fun tapVersion() { if (++taps >= 7) { taps = 0; askDemo = true } }
    fun addDemo() { status = "Se agregaron ${products.addDemoProducts()} productos de prueba"; askDemo = false }
}
