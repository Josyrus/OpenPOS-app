package com.josyrus.openpos.di

import android.content.Context
import com.josyrus.openpos.data.local.CashCutRepository
import com.josyrus.openpos.data.local.PosDatabase
import com.josyrus.openpos.data.local.ProductRepository
import com.josyrus.openpos.data.local.SaleRepository
import com.josyrus.openpos.data.local.SettingsRepository
import com.josyrus.openpos.data.local.UserRepository
import com.josyrus.openpos.data.prefs.PosPreferences
import com.josyrus.openpos.data.remote.PosApi
import com.josyrus.openpos.data.remote.PosConfig
import com.josyrus.openpos.data.remote.PosHttpClient
import com.josyrus.openpos.device.Beeper
import com.josyrus.openpos.device.logo.LogoRepository
import com.josyrus.openpos.device.printer.BluetoothPrinter
import com.josyrus.openpos.device.printer.PrintService
import com.josyrus.openpos.device.printer.PrinterSettings
import com.josyrus.openpos.device.printer.ReceiptHeaderRenderer
import com.josyrus.openpos.i18n.LocalizedStrings
import com.josyrus.openpos.ui.theme.ThemeManager

/** Crea una sola vez cada pieza de la app y se las da a los ViewModels (inyección a mano, sin librerías). */
class AppContainer(context: Context) {
    private val app = context.applicationContext
    private val database = PosDatabase(app)

    val prefs = PosPreferences(app)
    /** Textos en el idioma elegido, para lo que no es pantalla. */
    val strings = LocalizedStrings(app) { prefs.language }
    val settings = SettingsRepository(database, strings)
    val users = UserRepository(database, strings)
    val products = ProductRepository(database, strings)
    val sales = SaleRepository(database)
    val cashCuts = CashCutRepository(database)

    val theme = ThemeManager(prefs, settings)
    private val http = PosHttpClient(strings, onThemeHeader = theme::applyPosHeader)
    fun posApi(config: PosConfig, token: String = "") = PosApi(http, config, token)

    val logo = LogoRepository(app)
    val bluetooth = BluetoothPrinter(app, strings)
    val printerSettings = PrinterSettings(settings)
    val printing = PrintService(bluetooth, printerSettings, settings, ReceiptHeaderRenderer(logo, settings, printerSettings), strings)
    val beeper by lazy { Beeper() }
}
