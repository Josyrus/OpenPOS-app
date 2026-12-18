package com.josyrus.openpos.ui.local.settings

import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.R
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.josyrus.openpos.data.local.DemoProducts
import com.josyrus.openpos.data.local.ProductRepository
import com.josyrus.openpos.data.local.SettingsRepository
import com.josyrus.openpos.device.logo.LogoRepository
import com.josyrus.openpos.device.printer.PrinterSettings

/** Tienda: nombre, logo, dónde va el logo en el ticket y, escondido, productos de prueba. */
class StoreConfigViewModel(private val settings: SettingsRepository, private val logo: LogoRepository,
                           private val printerSettings: PrinterSettings, private val products: ProductRepository,
                           private val strings: AppStrings) : ViewModel() {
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

    fun saveName() { settings.set("store_name", name.trim()); status = strings(R.string.settings_saved) }
    fun pickLogo(uri: Uri) { status = if (logo.save(uri)) strings(R.string.settings_logo_saved) else strings(R.string.settings_could_not_read_image); hasLogo = logo.exists() }
    fun removeLogo() { logo.remove(); hasLogo = false; status = strings(R.string.settings_logo_removed) }
    fun changeCorner(on: Boolean) { corner = on; printerSettings.logoInCorner = on }

    /** 7 toques en la versión piden crear productos de prueba. */
    fun tapVersion() { if (++taps >= 7) { taps = 0; askDemo = true } }
    fun addDemo() { status = strings(R.string.settings_sample_products_added, products.addDemoProducts()); askDemo = false }
}
