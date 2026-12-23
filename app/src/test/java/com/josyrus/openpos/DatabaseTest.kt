package com.josyrus.openpos

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.josyrus.openpos.data.hub.CustomerApi
import com.josyrus.openpos.data.local.CashCutRepository
import com.josyrus.openpos.data.local.CustomerRepository
import com.josyrus.openpos.data.local.GameRepository
import com.josyrus.openpos.data.local.PosDatabase
import com.josyrus.openpos.data.local.ProductRepository
import com.josyrus.openpos.data.local.PromotionRepository
import com.josyrus.openpos.data.local.SaleRepository
import com.josyrus.openpos.data.local.SettingsRepository
import com.josyrus.openpos.data.local.TableRepository
import com.josyrus.openpos.data.local.UserRepository
import com.josyrus.openpos.data.local.VoucherUsedException
import com.josyrus.openpos.data.local.query
import com.josyrus.openpos.domain.ReturnRow
import com.josyrus.openpos.domain.model.CartLine
import com.josyrus.openpos.domain.model.Customer
import com.josyrus.openpos.domain.model.LocalProduct
import com.josyrus.openpos.domain.model.Payment
import com.josyrus.openpos.domain.model.Role
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** El dinero y las existencias contra SQLite de verdad (Robolectric): ventas, devoluciones, cortes, mesas y la actualización de la base. */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class DatabaseTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val db by lazy { PosDatabase(context, TestStrings) }
    private val settings by lazy { SettingsRepository(db, TestStrings) }
    private val users by lazy { UserRepository(db, TestStrings) }
    private val products by lazy { ProductRepository(db, settings, TestStrings) }
    private val sales by lazy { SaleRepository(db) }
    private val cuts by lazy { CashCutRepository(db) }
    private val customers by lazy { CustomerRepository(db, TestStrings) }
    private val promotions by lazy { PromotionRepository(db, TestStrings) }
    private val tables by lazy { TableRepository(db, sales, products, customers) }
    private val eva by lazy { users.save(0, "eva", "Eva", Role.Admin, true, "secreto1"); users.users().single() }
    private val taco by lazy { assertNull(products.save(LocalProduct(barcode = "TACO", title = "Taco", priceCents = 2500, stock = 10.0), null)); products.byBarcode("TACO")!! }

    @After fun close() = db.close()

    private fun sell(qty: Double, voucher: String = "") = sales.sell(eva, listOf(taco.toCart(qty)), Payment(receivedCents = 100_000), voucher = voucher)
    private fun stock() = products.find(taco.id)!!.stock

    @Test fun ventaDevolucionYCorte() {
        val id = sell(4.0)
        assertEquals(6.0, stock(), 0.0)
        val voucher = promotions.createVouchers(1, false, 100, true).single().code
        assertEquals(voucher, sales.find(sell(1.0, voucher))!!.voucher)
        assertThrows(VoucherUsedException::class.java) { sell(1.0, voucher) }
        assertEquals("la venta rechazada no deja nada", 5.0, stock(), 0.0)

        fun giveBack(qty: Double) = sales.saveReturn(eva, id, listOf(ReturnRow(taco.id, "Taco", qty, (2500 * qty).toLong())), true, "caduco", true, Payment.CASH, "devolución", promotions)
        giveBack(3.0)
        assertThrows(IllegalStateException::class.java) { giveBack(2.0) } // solo queda uno
        assertEquals(8.0, stock(), 0.0)

        val s = cuts.pending(eva)
        assertEquals(12_500 - 7_500, s.expectedCents)
        cuts.save(eva, s, s.expectedCents, "")
        assertTrue(!cuts.isOpen(eva))
        cuts.move(eva, "apertura", 90_000, "")
        assertTrue(cuts.isOpen(eva))
        assertEquals(90_000, cuts.pending(eva).expectedCents)
    }

    @Test fun mesaSeCobraUnaVezYLaPreordenEntraUnaVez() {
        tables.addTable("Mesa 1", 4)
        val table = tables.tables().single().id
        assertTrue(tables.open(table, eva, 2))
        val session = tables.tables().single().sessionId
        assertTrue(tables.addRequest(session, "preorden", """[{"code":"${taco.barcode}","qty":2,"diner":"Ana"}]"""))
        val request = tables.requests(session).single().id
        assertEquals(2, tables.confirmPreorder(session, request)!!.single().qty)
        assertNull("la caja y el mesero a la vez", tables.confirmPreorder(session, request))

        val item = tables.items(session).single()
        fun pay() = tables.pay(session, eva, listOf(item.id), listOf(item.toCart()), Payment(receivedCents = 5000), "", "")
        pay()
        assertThrows(IllegalStateException::class.java) { pay() }
        assertEquals(8.0, stock(), 0.0)
        assertEquals("cobrada, queda libre", 0L, tables.tables().single().sessionId)
    }

    @Test fun categoriaDespuesDeCientosDeProductos() {
        db.transaction { repeat(1050) { products.save(LocalProduct(barcode = "A$it", title = "Abarrote $it", category = "Abarrotes", priceCents = 100), null) } }
        products.save(LocalProduct(barcode = "V", title = "Vino", category = "Vinos", priceCents = 100), null)
        assertEquals("Vino", products.search(onlyActive = true, category = "vinos").single().title)
        assertEquals(1000, products.search().size)
    }

    @Test fun leerNoEsperaAQuienEscribe() {
        taco
        val read = java.util.concurrent.Executors.newSingleThreadExecutor()
        db.transaction { w ->
            w.execSQL("UPDATE products SET stock = 0")
            assertEquals("lo guardado antes, sin esperar", 10.0, read.submit<Double> { stock() }.get(5, java.util.concurrent.TimeUnit.SECONDS), 0.0)
        }
        read.shutdown()
        assertEquals(0.0, stock(), 0.0)
    }

    @Test fun noSeAdivinaElTelefonoDelCliente() {
        settings.set("restaurant", "1")
        tables.addTable("Mesa 1", 4)
        assertNull(customers.save(Customer(number = "7", name = "Ana Ruiz", phone = "5512345678")))
        var clock = 1_000L
        val api = CustomerApi(settings, tables, products, customers, users, GameRepository(db, TestStrings), { clock }) { null }
        val table = tables.tables().single().id
        fun identify(tel: String) = api.handle("POST", "/api/cliente", mapOf("mesa" to "$table", "k" to tables.qrKey(table), "numero" to "7", "tel" to tel), "").status
        repeat(5) { assertEquals(404, identify("000$it")) }
        assertEquals(429, identify("5678"))
        clock += 30_000
        assertEquals(200, identify("5678"))
    }

    /** Una tienda de la primera versión pasa por todas las migraciones sin perder nada. */
    @Test fun actualizaDesdeLaPrimeraVersion() {
        val old = context.getDatabasePath(PosDatabase.NAME).also { it.parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(old, null).use { v1 ->
            listOf(
                "CREATE TABLE users (id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT NOT NULL UNIQUE COLLATE NOCASE, full_name TEXT NOT NULL, role TEXT NOT NULL, password TEXT NOT NULL, active INTEGER NOT NULL DEFAULT 1)",
                "CREATE TABLE products (id INTEGER PRIMARY KEY AUTOINCREMENT, barcode TEXT NOT NULL UNIQUE, title TEXT NOT NULL, category TEXT NOT NULL DEFAULT '', price_cents INTEGER NOT NULL, by_weight INTEGER NOT NULL, stock REAL NOT NULL DEFAULT 0, track_stock INTEGER NOT NULL DEFAULT 1, active INTEGER NOT NULL DEFAULT 1, image BLOB)",
                "CREATE TABLE sales (id INTEGER PRIMARY KEY AUTOINCREMENT, ts TEXT NOT NULL, user_id INTEGER NOT NULL REFERENCES users(id), total_cents INTEGER NOT NULL, received_cents INTEGER NOT NULL)",
                "CREATE TABLE sale_items (id INTEGER PRIMARY KEY AUTOINCREMENT, sale_id INTEGER NOT NULL REFERENCES sales(id), product_id INTEGER NOT NULL REFERENCES products(id), title TEXT NOT NULL, qty REAL NOT NULL, price_cents INTEGER NOT NULL, by_weight INTEGER NOT NULL)",
                "CREATE TABLE cash_cuts (id INTEGER PRIMARY KEY AUTOINCREMENT, ts TEXT NOT NULL, user_id INTEGER NOT NULL REFERENCES users(id), last_sale_id INTEGER NOT NULL, sales_count INTEGER NOT NULL, expected_cents INTEGER NOT NULL, counted_cents INTEGER NOT NULL)",
                "CREATE TABLE settings (key TEXT PRIMARY KEY, value TEXT NOT NULL)",
                "INSERT INTO users VALUES (1, 'eva', 'Eva', 'Admin', 'x', 1), (2, 'beto', 'Beto', 'Vendedor', 'x', 1)",
                "INSERT INTO products VALUES (1, 'TACO', 'Taco', '', 2500, 0, 10, 1, 1, NULL)",
                "INSERT INTO sales VALUES (1, '2026-01-01 10:00:00', 2, 5000, 5000), (2, '2026-01-02 10:00:00', 2, 2500, 2500)",
                "INSERT INTO sale_items VALUES (1, 1, 1, 'Taco', 2, 2500, 0), (2, 2, 1, 'Taco', 1, 2500, 0)",
                "INSERT INTO cash_cuts VALUES (1, '2026-01-01 20:00:00', 1, 1, 1, 5000, 5000)",
            ).forEach(v1::execSQL)
            v1.version = 1
        }
        val beto = users.users().single { it.username == "beto" }
        assertEquals("Vendedor", beto.role.name)
        assertEquals(CartLine(1, "Taco", 2500, false, 2.0), sales.find(1)!!.lines.single())
        assertEquals("solo lo vendido después del corte de antes", 2500, cuts.pending(beto).expectedCents)
        assertEquals("ok", db.query("PRAGMA integrity_check") { it.getString(0) }.single())
        assertNotNull(sales.sell(beto, listOf(products.byBarcode("TACO")!!.toCart(1.0)), Payment(receivedCents = 2500)))
        assertEquals(8, db.readableDatabase.version)
    }
}
