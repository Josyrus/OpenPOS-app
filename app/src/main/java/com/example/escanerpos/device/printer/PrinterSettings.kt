package com.example.escanerpos.device.printer

import com.example.escanerpos.data.local.SettingsRepository
import com.example.escanerpos.domain.print.PrinterModels

/** Qué impresoras y papel eligió la tienda; guardado en [SettingsRepository]. Sirve en los dos modos. */
class PrinterSettings(private val s: SettingsRepository) {
    var receiptPrinter: String
        get() = s.get("printer")
        set(v) = s.set("printer", v)

    /** Vacío = la misma de los recibos. */
    var labelPrinter: String
        get() = s.get("label_printer")
        set(v) = s.set("label_printer", v)

    val effectiveLabelPrinter get() = labelPrinter.ifEmpty { receiptPrinter }

    /** Ancho del rollo en mm; al cambiarlo se recalculan las letras por renglón. */
    var paperMm: String
        get() = s.get("paper_mm").ifEmpty { if (s.get("paper", "32") == "48") "80" else "58" }
        set(mm) { s.set("paper_mm", mm); s.set("paper", PrinterModels.receiptChars(mm.toInt()).toString()) }

    val receiptChars get() = s.get("paper", "32").toInt()

    /** "" = térmica de recibos (ESC/POS); "m110" = Phomemo. */
    var labelKind: String
        get() = s.get("label_kind")
        set(v) = s.set("label_kind", v)

    var labelSize: String
        get() = s.get("label_size", "40x30")
        set(v) = s.set("label_size", v)

    /** Logo en la esquina del ticket (con el nombre al lado) en vez de arriba. */
    var logoInCorner: Boolean
        get() = s.get("logo_corner") == "1"
        set(v) = s.set("logo_corner", if (v) "1" else "0")
}
