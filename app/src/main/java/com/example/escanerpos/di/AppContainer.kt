package com.example.escanerpos.di

import android.content.Context
import com.example.escanerpos.data.local.CashCutRepository
import com.example.escanerpos.data.local.PosDatabase
import com.example.escanerpos.data.local.ProductRepository
import com.example.escanerpos.data.local.SaleRepository
import com.example.escanerpos.data.local.SettingsRepository
import com.example.escanerpos.data.local.UserRepository
import com.example.escanerpos.data.prefs.PosPreferences
import com.example.escanerpos.data.remote.PosApi
import com.example.escanerpos.data.remote.PosConfig
import com.example.escanerpos.data.remote.PosHttpClient
import com.example.escanerpos.device.Beeper
import com.example.escanerpos.device.logo.LogoRepository
import com.example.escanerpos.device.printer.BluetoothPrinter
import com.example.escanerpos.device.printer.PrintService
import com.example.escanerpos.device.printer.PrinterSettings
import com.example.escanerpos.device.printer.ReceiptHeaderRenderer
import com.example.escanerpos.ui.theme.ThemeManager

/** Crea una sola vez cada pieza de la app y se las da a los ViewModels (inyección a mano, sin librerías). */
class AppContainer(context: Context) {
    private val app = context.applicationContext
    private val database = PosDatabase(app)

    val prefs = PosPreferences(app)
    val settings = SettingsRepository(database)
    val users = UserRepository(database)
    val products = ProductRepository(database)
    val sales = SaleRepository(database)
    val cashCuts = CashCutRepository(database)

    val theme = ThemeManager(prefs, settings)
    private val http = PosHttpClient(onThemeHeader = theme::applyPosHeader)
    fun posApi(config: PosConfig, token: String = "") = PosApi(http, config, token)

    val logo = LogoRepository(app)
    val bluetooth = BluetoothPrinter(app)
    val printerSettings = PrinterSettings(settings)
    val printing = PrintService(bluetooth, printerSettings, settings, ReceiptHeaderRenderer(logo, settings, printerSettings))
    val beeper by lazy { Beeper() }
}
