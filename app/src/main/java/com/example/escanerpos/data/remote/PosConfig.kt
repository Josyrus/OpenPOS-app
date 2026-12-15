package com.example.escanerpos.data.remote

/** Dónde está el POS: los datos de su Configuración de tienda → Escáner de teléfono (o su código QR). */
data class PosConfig(val ip: String, val port: String, val key: String, val fingerprint: String = "") {
    val isComplete get() = ip.isNotBlank() && port.isNotBlank() && key.isNotBlank() && PosLink.isFingerprint(fingerprint)
}
