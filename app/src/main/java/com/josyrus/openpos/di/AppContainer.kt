package com.josyrus.openpos.di

import android.content.Context
import com.josyrus.openpos.data.hub.CustomerApi
import com.josyrus.openpos.data.hub.HubIdentity
import com.josyrus.openpos.data.local.CustomerRepository
import com.josyrus.openpos.data.local.GameRepository
import com.josyrus.openpos.data.local.LogRepository
import com.josyrus.openpos.data.local.OrderRepository
import com.josyrus.openpos.data.local.PromotionRepository
import com.josyrus.openpos.data.local.StatsRepository
import com.josyrus.openpos.data.remote.Telegram
import com.josyrus.openpos.device.hub.HubFinder
import com.josyrus.openpos.domain.LoginLock
import com.josyrus.openpos.data.hub.LocalHubStore
import com.josyrus.openpos.data.local.CashCutRepository
import com.josyrus.openpos.data.local.RoleRepository
import com.josyrus.openpos.data.local.PosDatabase
import com.josyrus.openpos.data.local.ProductRepository
import com.josyrus.openpos.data.local.SaleRepository
import com.josyrus.openpos.data.local.SettingsRepository
import com.josyrus.openpos.data.local.TableRepository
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
    val prefs = PosPreferences(app)
    /** Textos en el idioma elegido, para lo que no es pantalla. */
    val strings = LocalizedStrings(app) { prefs.language }
    private val database = PosDatabase(app, strings)
    val roles = RoleRepository(database, strings)
    val settings = SettingsRepository(database, strings)
    val users = UserRepository(database, strings)
    /** Uno para toda la app: salir de la pantalla no borra los intentos fallidos. */
    val loginLock = LoginLock()
    val products = ProductRepository(database, settings, strings)
    val sales = SaleRepository(database)
    val cashCuts = CashCutRepository(database)
    val customers = CustomerRepository(database, strings)
    val promotions = PromotionRepository(database, strings)
    val orders = OrderRepository(database)
    val logs = LogRepository(database)
    val stats = StatsRepository(database, users)
    val games = GameRepository(database, strings)
    val tables = TableRepository(database, sales, products, customers)
    val telegram = Telegram(app, settings, strings)

    val theme = ThemeManager(prefs, settings)
    /** Texto de un archivo que eligió el usuario; null si no se puede leer o pasa de [limit] bytes. */
    fun readText(uri: android.net.Uri, limit: Int): String? = runCatching {
        app.contentResolver.openInputStream(uri)?.use { input ->
            val bytes = ByteArray(limit + 1)
            var n = 0
            while (n < bytes.size) { val r = input.read(bytes, n, bytes.size - n); if (r < 0) break; n += r }
            if (n > limit) null else String(bytes, 0, n, Charsets.UTF_8)
        }
    }.getOrNull()
    /** Guarda [text] en el archivo que eligió el usuario; false si no se pudo. */
    fun writeText(uri: android.net.Uri, text: String): Boolean =
        runCatching { app.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) } }.isSuccess
    private val http = PosHttpClient(strings, onThemeHeader = theme::applyPosHeader) { c ->
        // el teléfono central cambió de IP: se busca en el wifi y se guarda la nueva (la PC no se anuncia)
        HubFinder.find(app, c.fingerprint)?.let { (ip, port) -> c.copy(ip = ip, port = port.toString()) }
            ?.takeIf { it.ip != c.ip || it.port != c.port }
            ?.also { if (prefs.config.fingerprint == it.fingerprint) prefs.config = it }
    }
    fun posApi(config: PosConfig, token: String = "") = PosApi(http, config, token)

    val logo = LogoRepository(app)
    val bluetooth = BluetoothPrinter(app, strings)
    val printerSettings = PrinterSettings(settings)
    val printing = PrintService(bluetooth, printerSettings, settings, ReceiptHeaderRenderer(logo, settings, printerSettings), strings)
    val beeper by lazy { Beeper() }

    /** Teléfono central (restaurante sin PC): su identidad TLS y lo que sirve de esta base a los otros teléfonos. */
    val hubIdentity by lazy { HubIdentity(app.noBackupFilesDir) }
    val customerApi by lazy {
        CustomerApi(settings, tables, products, customers, users, games) { path -> runCatching { app.assets.open(path).use { it.readBytes() } }.getOrNull() }
    }
    val hubStore by lazy { LocalHubStore(users, products, tables, settings, printerSettings, printing) }
}
