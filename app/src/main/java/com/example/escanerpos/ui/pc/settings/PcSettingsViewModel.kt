package com.example.escanerpos.ui.pc.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.escanerpos.data.prefs.PosPreferences
import com.example.escanerpos.data.remote.PosConfig
import com.example.escanerpos.data.remote.PosLink

/** Formulario de conexión con el POS (a mano o por QR) y la vista de la carta del mesero. */
class PcSettingsViewModel(initial: PosConfig, private val prefs: PosPreferences) : ViewModel() {
    var ip by mutableStateOf(initial.ip)
    var port by mutableStateOf(initial.port)
        private set
    var key by mutableStateOf(initial.key)
    var fingerprint by mutableStateOf(initial.fingerprint)
    var showKey by mutableStateOf(false)
    var qrError by mutableStateOf<String?>(null)
        private set
    var waiterAsList by mutableStateOf(!prefs.waiterGrid)
        private set

    fun onPort(v: String) { port = v.filter(Char::isDigit) }

    val config get() = PosConfig(ip.trim(), port.trim(), key.trim(), PosLink.normalizeFingerprint(fingerprint))
    val valid get() = PosLink.scanUrl(config, "0") != null && config.isComplete
    val showInvalid get() = !valid && (ip.isNotBlank() || key.isNotBlank())

    fun startQrScan() { qrError = null }

    /** El QR de Configuración de tienda trae todo: IP, puerto, código y huella. null si no es el del POS. */
    fun onQrScanned(text: String): PosConfig? = PosLink.fromQr(text).also {
        if (it == null) qrError = "Ese no es el código QR del POS. Está en Configuración de tienda → Escáner de teléfono."
    }

    fun setWaiterView(asList: Boolean) { waiterAsList = asList; prefs.waiterGrid = !asList }
}
