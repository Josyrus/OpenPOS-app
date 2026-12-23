package com.josyrus.openpos.data.hub

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.util.Base64
import com.josyrus.openpos.data.local.ProductRepository
import com.josyrus.openpos.data.local.SettingsRepository
import com.josyrus.openpos.data.local.TableRepository
import com.josyrus.openpos.data.local.UserRepository
import com.josyrus.openpos.device.printer.PrintService
import com.josyrus.openpos.device.printer.PrinterSettings
import com.josyrus.openpos.domain.model.LocalProduct
import com.josyrus.openpos.domain.model.LocalTable
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.TableLine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** [HubStore] sobre la base de este teléfono: el teléfono central es la base de todos los demás. */
class LocalHubStore(private val users: UserRepository, private val products: ProductRepository, private val tableRepo: TableRepository,
                    private val settings: SettingsRepository, private val printerSettings: PrinterSettings,
                    private val printing: PrintService) : HubStore {
    override val restaurant get() = settings.get("restaurant") == "1"
    override fun login(username: String, password: String) = users.login(username, password)
    override fun activeUser(id: Long) = users.activeUser(id)
    override fun passwordHash(id: Long) = users.passwordHash(id)
    override fun tables() = tableRepo.tables()
    override fun menu() = products.search(onlyActive = true).filter { !it.byWeight }
    override fun product(code: String) = products.byBarcode(code)
    override fun open(tableId: Long, waiter: LocalUser, guests: Int) = tableRepo.open(tableId, waiter, guests)
    override fun items(sessionId: Long) = tableRepo.items(sessionId)
    override fun kitchenItems(sessionId: Long) = tableRepo.kitchenItems(sessionId)
    override fun addItems(sessionId: Long, lines: List<TableLine>) = tableRepo.addItems(sessionId, lines)
    override fun requestBill(sessionId: Long) = tableRepo.requestBill(sessionId)
    override fun markDone(sessionId: Long, itemId: Long) = tableRepo.markDone(sessionId, itemId)
    override fun code(productId: Long) = products.find(productId)?.barcode.orEmpty()
    override fun requests(sessionId: Long) = tableRepo.requests(sessionId)
    override fun confirmPreorder(sessionId: Long, requestId: Long) = tableRepo.confirmPreorder(sessionId, requestId)
    override fun resolveRequest(sessionId: Long, requestId: Long) = tableRepo.resolveRequest(sessionId, requestId)
    override fun setPreorder(sessionId: Long, requestId: Long, json: String) = tableRepo.setPreorder(sessionId, requestId, json)
    override fun setCustomer(sessionId: Long, customerId: Long, diner: String) = tableRepo.setCustomer(sessionId, customerId, diner)

    private val background = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val thumbs = HashMap<Long, String>() // la carta se pide a menudo; las fotos casi no cambian
    private var thumbsOf = 0
    @Synchronized override fun thumb(productId: Long): String {
        products.photosVersion.let { if (it != thumbsOf) { thumbs.clear(); thumbsOf = it } }
        return thumbs.getOrPut(productId) { makeThumb(productId) }
    }
    private fun makeThumb(productId: Long): String {
        val bytes = products.image(productId) ?: return ""
        val img = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return ""
        val scale = 200f / maxOf(img.width, img.height)
        val small = Bitmap.createScaledBitmap(img, maxOf(1, (img.width * scale).toInt()), maxOf(1, (img.height * scale).toInt()), true)
        // JPG no tiene transparencia: va sobre blanco, como en el POS.
        val flat = Bitmap.createBitmap(small.width, small.height, Bitmap.Config.RGB_565).also { Canvas(it).apply { drawColor(Color.WHITE); drawBitmap(small, 0f, 0f, null) } }
        return Base64.encodeToString(ByteArrayOutputStream().also { flat.compress(Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray(), Base64.NO_WRAP)
    }

    override fun printKitchen(table: LocalTable, lines: List<TableLine>): Boolean? {
        if (printerSettings.receiptPrinter.isEmpty()) return null
        val date = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date())
        // Con la impresora apagada tarda más que la espera del mesero (10 s), y mandaría el pedido otra vez: se le contesta antes.
        val printed = background.async { printing.printKitchenOrder(table.name, table.waiter, date, lines) == null }
        return runBlocking { withTimeoutOrNull(7_000) { printed.await() } } ?: false
    }
}
