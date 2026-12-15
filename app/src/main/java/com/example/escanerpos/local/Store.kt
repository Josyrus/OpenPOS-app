package com.example.escanerpos.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LocalUser(val id: Long, val username: String, val fullName: String, val role: Role, val active: Boolean)

data class LocalProduct(
    val id: Long = 0, val barcode: String = "", val title: String = "", val category: String = "",
    val priceCents: Long = 0, val byWeight: Boolean = false, val stock: Double = 0.0, val trackStock: Boolean = true,
    val active: Boolean = true, val hasImage: Boolean = false,
)

data class CutSummary(val salesCount: Int, val expectedCents: Long, val lastSaleId: Long)
data class CutRecord(val date: String, val userName: String, val expectedCents: Long, val countedCents: Long, val salesCount: Int)

/**
 * La tienda guardada solo en este teléfono (SQLite de Android). No se comparte con la PC: es una tienda aparte.
 * Consultas cortas en el hilo de la UI: son unas cuantas filas.
 */
class Store(context: Context) : SQLiteOpenHelper(context, "tienda.db", null, 1) {

    override fun onConfigure(db: SQLiteDatabase) = db.setForeignKeyConstraintsEnabled(true)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE users (id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT NOT NULL UNIQUE COLLATE NOCASE,
            full_name TEXT NOT NULL, role TEXT NOT NULL, password TEXT NOT NULL, active INTEGER NOT NULL DEFAULT 1)""")
        db.execSQL("""CREATE TABLE products (id INTEGER PRIMARY KEY AUTOINCREMENT, barcode TEXT NOT NULL UNIQUE,
            title TEXT NOT NULL, category TEXT NOT NULL DEFAULT '', price_cents INTEGER NOT NULL, by_weight INTEGER NOT NULL,
            stock REAL NOT NULL DEFAULT 0, track_stock INTEGER NOT NULL DEFAULT 1, active INTEGER NOT NULL DEFAULT 1, image BLOB)""")
        db.execSQL("""CREATE TABLE sales (id INTEGER PRIMARY KEY AUTOINCREMENT, ts TEXT NOT NULL,
            user_id INTEGER NOT NULL REFERENCES users(id), total_cents INTEGER NOT NULL, received_cents INTEGER NOT NULL)""")
        db.execSQL("""CREATE TABLE sale_items (id INTEGER PRIMARY KEY AUTOINCREMENT, sale_id INTEGER NOT NULL REFERENCES sales(id),
            product_id INTEGER NOT NULL REFERENCES products(id), title TEXT NOT NULL, qty REAL NOT NULL,
            price_cents INTEGER NOT NULL, by_weight INTEGER NOT NULL)""")
        db.execSQL("""CREATE TABLE cash_cuts (id INTEGER PRIMARY KEY AUTOINCREMENT, ts TEXT NOT NULL,
            user_id INTEGER NOT NULL REFERENCES users(id), last_sale_id INTEGER NOT NULL, sales_count INTEGER NOT NULL,
            expected_cents INTEGER NOT NULL, counted_cents INTEGER NOT NULL)""")
        db.execSQL("CREATE TABLE settings (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    private fun now() = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

    // --- Configuración: nombre de la tienda, impresora ---
    fun setting(key: String, default: String = ""): String =
        readableDatabase.rawQuery("SELECT value FROM settings WHERE key = ?", arrayOf(key)).use { if (it.moveToFirst()) it.getString(0) else default }

    fun setSetting(key: String, value: String) {
        writableDatabase.insertWithOnConflict("settings", null, ContentValues().apply { put("key", key); put("value", value) },
            SQLiteDatabase.CONFLICT_REPLACE)
    }

    // --- Usuarios ---
    fun hasUsers() = readableDatabase.rawQuery("SELECT 1 FROM users LIMIT 1", null).use { it.moveToFirst() }

    private fun user(c: android.database.Cursor) = LocalUser(c.getLong(0), c.getString(1), c.getString(2),
        runCatching { Role.valueOf(c.getString(3)) }.getOrDefault(Role.Vendedor), c.getInt(4) == 1)

    fun users(): List<LocalUser> = readableDatabase.rawQuery(
        "SELECT id, username, full_name, role, active FROM users ORDER BY active DESC, full_name", null).use {
        buildList { while (it.moveToNext()) add(user(it)) }
    }

    /** Usuario activo con esa contraseña, o null. */
    fun login(username: String, password: String): LocalUser? = readableDatabase.rawQuery(
        "SELECT id, username, full_name, role, active, password FROM users WHERE username = ? AND active = 1", arrayOf(username.trim())).use {
        if (it.moveToFirst() && Passwords.verify(password, it.getString(5))) user(it) else null
    }

    /** null si salió bien; si no, el mensaje para mostrar. [password] vacía al editar = no cambiarla. */
    fun saveUser(id: Long, username: String, fullName: String, role: Role, active: Boolean, password: String): String? {
        val v = ContentValues().apply {
            put("username", username.trim()); put("full_name", fullName.trim()); put("role", role.name); put("active", if (active) 1 else 0)
            if (password.isNotEmpty()) put("password", Passwords.hash(password))
        }
        return try {
            if (id == 0L) writableDatabase.insertOrThrow("users", null, v)
            else writableDatabase.update("users", v, "id = ?", arrayOf(id.toString()))
            null
        } catch (e: SQLiteConstraintException) { "Ya existe un usuario \"${username.trim()}\"" }
    }

    /** Solo sin historial (ventas o cortes); si tiene, se desactiva en su lugar, igual que en la PC. */
    fun deleteUser(id: Long): String? = try {
        writableDatabase.delete("users", "id = ?", arrayOf(id.toString()))
        null
    } catch (e: SQLiteConstraintException) { "Tiene ventas o cortes registrados: desactívalo en lugar de borrarlo." }

    // --- Productos ---
    private val productCols = "id, barcode, title, category, price_cents, by_weight, stock, track_stock, active, image IS NOT NULL"
    private fun product(c: android.database.Cursor) = LocalProduct(c.getLong(0), c.getString(1), c.getString(2), c.getString(3),
        c.getLong(4), c.getInt(5) == 1, c.getDouble(6), c.getInt(7) == 1, c.getInt(8) == 1, c.getInt(9) == 1)

    /** Búsqueda por nombre, código o categoría; [onlyActive] para vender. */
    fun products(query: String = "", onlyActive: Boolean = false): List<LocalProduct> {
        val like = "%${query.trim().lowercase()}%"
        return readableDatabase.rawQuery(
            "SELECT $productCols FROM products WHERE (lower(title) LIKE ? OR barcode LIKE ? OR lower(category) LIKE ?)" +
                (if (onlyActive) " AND active = 1" else "") + " ORDER BY title LIMIT 200", arrayOf(like, like, like)).use {
            buildList { while (it.moveToNext()) add(product(it)) }
        }
    }

    fun productByBarcode(code: String): LocalProduct? =
        readableDatabase.rawQuery("SELECT $productCols FROM products WHERE barcode = ?", arrayOf(code.trim())).use {
            if (it.moveToFirst()) product(it) else null
        }

    fun categories(): List<String> = readableDatabase.rawQuery(
        "SELECT category FROM products WHERE category <> '' GROUP BY lower(category) ORDER BY lower(category)", null).use {
        buildList { while (it.moveToNext()) add(it.getString(0)) }
    }

    fun image(productId: Long): ByteArray? =
        readableDatabase.rawQuery("SELECT image FROM products WHERE id = ?", arrayOf(productId.toString())).use {
            if (it.moveToFirst() && !it.isNull(0)) it.getBlob(0) else null
        }

    /** [image]: null = dejar la que tenga. */
    fun saveProduct(p: LocalProduct, image: ByteArray?): String? {
        val v = ContentValues().apply {
            put("barcode", p.barcode.trim()); put("title", p.title.trim()); put("category", p.category.trim())
            put("price_cents", p.priceCents); put("by_weight", if (p.byWeight) 1 else 0); put("stock", p.stock)
            put("track_stock", if (p.trackStock) 1 else 0); put("active", if (p.active) 1 else 0)
            if (image != null) put("image", image)
        }
        return try {
            if (p.id == 0L) writableDatabase.insertOrThrow("products", null, v)
            else writableDatabase.update("products", v, "id = ?", arrayOf(p.id.toString()))
            null
        } catch (e: SQLiteConstraintException) { "Ya existe un producto con el código ${p.barcode.trim()}" }
    }

    // --- Ventas ---
    /** Guarda la venta y descuenta existencias en una sola transacción. Regresa el número de venta. */
    fun sell(user: LocalUser, lines: List<CartLine>, receivedCents: Long): Long {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val saleId = db.insertOrThrow("sales", null, ContentValues().apply {
                put("ts", now()); put("user_id", user.id); put("total_cents", cartTotal(lines)); put("received_cents", receivedCents)
            })
            for (l in lines) {
                db.insertOrThrow("sale_items", null, ContentValues().apply {
                    put("sale_id", saleId); put("product_id", l.productId); put("title", l.title); put("qty", l.qty)
                    put("price_cents", l.priceCents); put("by_weight", if (l.byWeight) 1 else 0)
                })
                db.execSQL("UPDATE products SET stock = stock - ? WHERE id = ? AND track_stock = 1", arrayOf<Any>(l.qty, l.productId))
            }
            db.setTransactionSuccessful()
            return saleId
        } finally {
            db.endTransaction()
        }
    }

    // --- Corte de caja: lo vendido desde el corte anterior ---
    fun pendingCut(): CutSummary {
        val db = readableDatabase
        val from = db.rawQuery("SELECT COALESCE(MAX(last_sale_id), 0) FROM cash_cuts", null).use { it.moveToFirst(); it.getLong(0) }
        return db.rawQuery("SELECT COUNT(*), COALESCE(SUM(total_cents), 0), COALESCE(MAX(id), ?) FROM sales WHERE id > ?",
            arrayOf(from.toString(), from.toString())).use { it.moveToFirst(); CutSummary(it.getInt(0), it.getLong(1), it.getLong(2)) }
    }

    fun doCut(user: LocalUser, summary: CutSummary, countedCents: Long) {
        writableDatabase.insertOrThrow("cash_cuts", null, ContentValues().apply {
            put("ts", now()); put("user_id", user.id); put("last_sale_id", summary.lastSaleId); put("sales_count", summary.salesCount)
            put("expected_cents", summary.expectedCents); put("counted_cents", countedCents)
        })
    }

    fun cuts(): List<CutRecord> = readableDatabase.rawQuery(
        "SELECT c.ts, u.full_name, c.expected_cents, c.counted_cents, c.sales_count FROM cash_cuts c JOIN users u ON u.id = c.user_id " +
            "ORDER BY c.id DESC LIMIT 30", null).use {
        buildList { while (it.moveToNext()) add(CutRecord(it.getString(0), it.getString(1), it.getLong(2), it.getLong(3), it.getInt(4))) }
    }

    /** Agrega los de [DemoProducts] que falten; regresa cuántos agregó. */
    fun addDemoProducts(): Int = DemoProducts.count { saveProduct(it, null) == null }
}

/** Productos de ejemplo para el botón escondido de Configuración. Códigos 99…: no chocan con códigos reales de México (750). */
val DemoProducts = listOf(
    Triple("Refresco de cola 600 ml", "Bebidas", 1850), Triple("Agua natural 1 L", "Bebidas", 1200),
    Triple("Jugo de naranja 1 L", "Bebidas", 3200), Triple("Café soluble 120 g", "Abarrotes", 7990),
    Triple("Arroz 1 kg", "Abarrotes", 2950), Triple("Frijol negro 1 kg", "Abarrotes", 3800),
    Triple("Aceite vegetal 900 ml", "Abarrotes", 4500), Triple("Atún en agua 140 g", "Enlatados", 2150),
    Triple("Leche entera 1 L", "Lácteos", 2700), Triple("Papas fritas 45 g", "Botanas", 1700),
    Triple("Galletas de chocolate 300 g", "Botanas", 3450), Triple("Jabón de barra 200 g", "Limpieza", 1600),
    Triple("Papel higiénico 4 rollos", "Limpieza", 3900),
).mapIndexed { i, (title, category, cents) ->
    LocalProduct(barcode = "99000000%04d".format(i + 1), title = title, category = category, priceCents = cents.toLong(), stock = 20.0)
} + listOf(
    LocalProduct(barcode = "9900000001001", title = "Queso Oaxaca", category = "Salchichonería", priceCents = 16500, byWeight = true, stock = 4.5),
    LocalProduct(barcode = "9900000001002", title = "Jitomate", category = "Frutas y verduras", priceCents = 3200, byWeight = true, stock = 8.0),
)
