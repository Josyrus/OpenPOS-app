package com.josyrus.openpos.data.local

import com.josyrus.openpos.R
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.i18n.AppStrings
import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * La tienda guardada solo en este teléfono (SQLite de Android): solo el esquema y sus migraciones.
 * No se comparte con la PC: es una tienda aparte. Cada tabla tiene su repositorio.
 * Consultas cortas en el hilo de la UI: son unas cuantas filas.
 */
/** [strings]: nombres de los roles iniciales, en el idioma de la app. */
class PosDatabase(context: Context, private val strings: AppStrings) : SQLiteOpenHelper(context, NAME, null, 8) {

    init { setWriteAheadLoggingEnabled(true) } // leer no espera a quien escribe: importar un CSV grande no congela la pantalla

    override fun onConfigure(db: SQLiteDatabase) = db.setForeignKeyConstraintsEnabled(true)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE users (id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT NOT NULL UNIQUE COLLATE NOCASE,
            full_name TEXT NOT NULL, role TEXT NOT NULL, password TEXT NOT NULL, active INTEGER NOT NULL DEFAULT 1)""")
        createRoles(db)
        db.execSQL("""CREATE TABLE products (id INTEGER PRIMARY KEY AUTOINCREMENT, barcode TEXT NOT NULL UNIQUE,
            title TEXT NOT NULL, category TEXT NOT NULL DEFAULT '', price_cents INTEGER NOT NULL, by_weight INTEGER NOT NULL,
            stock REAL NOT NULL DEFAULT 0, track_stock INTEGER NOT NULL DEFAULT 1, active INTEGER NOT NULL DEFAULT 1, image BLOB,
            description TEXT NOT NULL DEFAULT '', emoji TEXT NOT NULL DEFAULT '')""")
        db.execSQL("""CREATE TABLE sales (id INTEGER PRIMARY KEY AUTOINCREMENT, ts TEXT NOT NULL,
            user_id INTEGER NOT NULL REFERENCES users(id), total_cents INTEGER NOT NULL, received_cents INTEGER NOT NULL)""")
        db.execSQL("""CREATE TABLE sale_items (id INTEGER PRIMARY KEY AUTOINCREMENT, sale_id INTEGER NOT NULL REFERENCES sales(id),
            product_id INTEGER NOT NULL REFERENCES products(id), title TEXT NOT NULL, qty REAL NOT NULL,
            price_cents INTEGER NOT NULL, by_weight INTEGER NOT NULL)""")
        db.execSQL("""CREATE TABLE cash_cuts (id INTEGER PRIMARY KEY AUTOINCREMENT, ts TEXT NOT NULL,
            user_id INTEGER NOT NULL REFERENCES users(id), last_sale_id INTEGER NOT NULL, sales_count INTEGER NOT NULL,
            expected_cents INTEGER NOT NULL, counted_cents INTEGER NOT NULL)""")
        db.execSQL("CREATE TABLE settings (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
        createRestaurant(db)
        addDesktopFeatures(db)
        V8.forEach(db::execSQL)
    }

    /** Modo restaurante (v4), como en el POS: mesas, la visita abierta de cada una y lo que se pidió (sale_id = ya cobrado). */
    private fun createRestaurant(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE dining_tables (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, seats INTEGER NOT NULL,
            removed INTEGER NOT NULL DEFAULT 0)""")
        db.execSQL("""CREATE TABLE table_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT, table_id INTEGER NOT NULL REFERENCES dining_tables(id),
            user_id INTEGER NOT NULL REFERENCES users(id), guests INTEGER NOT NULL, status TEXT NOT NULL DEFAULT 'ocupada',
            opened TEXT NOT NULL, closed TEXT)""")
        db.execSQL("CREATE UNIQUE INDEX one_open_session ON table_sessions(table_id) WHERE closed IS NULL")
        db.execSQL("""CREATE TABLE table_items (id INTEGER PRIMARY KEY AUTOINCREMENT, session_id INTEGER NOT NULL REFERENCES table_sessions(id),
            product_id INTEGER NOT NULL REFERENCES products(id), title TEXT NOT NULL, qty REAL NOT NULL, price_cents INTEGER NOT NULL,
            note TEXT NOT NULL DEFAULT '', sale_id INTEGER REFERENCES sales(id), done_at TEXT)""") // done_at: cocina lo terminó
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL("ALTER TABLE products ADD COLUMN description TEXT NOT NULL DEFAULT ''") // v2: descripción
        if (oldVersion < 3) db.execSQL("ALTER TABLE products ADD COLUMN emoji TEXT NOT NULL DEFAULT ''")       // v3: emoji
        if (oldVersion < 4) createRestaurant(db)                                                               // v4: restaurante
        else if (oldVersion < 5) db.execSQL("ALTER TABLE table_items ADD COLUMN done_at TEXT")                 // v5: pantalla de cocina
        if (oldVersion < 6) createRoles(db)                                                                    // v6: roles personalizados
        if (oldVersion < 7) addDesktopFeatures(db)                                                             // v7: lo demás del POS de escritorio
        if (oldVersion < 8) V8.forEach(db::execSQL)                                                            // v8: índices
    }

    /** v7: clientes, promociones, vales, caja, devoluciones, pedidos, registros y el menú web de clientes. Solo agrega: lo guardado se queda. */
    private fun addDesktopFeatures(db: SQLiteDatabase) = V7.forEach(db::execSQL)

    /**
     * Roles personalizados (v6). users.role queda en "Admin" para el administrador (no es un rol de la tabla); los demás
     * usan role_id. Los roles fijos de antes se vuelven roles editables y cada usuario recibe el suyo.
     */
    private fun createRoles(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE roles (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL UNIQUE COLLATE NOCASE, permissions TEXT NOT NULL)")
        db.execSQL("ALTER TABLE users ADD COLUMN role_id INTEGER REFERENCES roles(id)")
        // Con las claves de antes: Perm.fromText las expande a sus permisos y candados, como el POS.
        listOf(Triple("Gerente", R.string.role_manager, "ventas,mesas,productos,usuarios"), Triple("Vendedor", R.string.role_cashier, "ventas"),
            Triple("Mesero", R.string.role_waiter, "mesas"), Triple("Cocinero", R.string.role_cook, "cocina")).forEach { (old, name, perms) ->
            val id = db.insertOrThrow("roles", null, ContentValues().apply { put("name", strings(name)); put("permissions", perms) })
            db.execSQL("UPDATE users SET role_id = ? WHERE role = ?", arrayOf(id, old))
        }
    }

    /** Fecha y hora con que se guardan ventas y cortes. */
    fun now(): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

    /** Escribe todo o nada: si [block] falla, no queda nada a medias. */
    fun <T> transaction(block: (SQLiteDatabase) -> T): T {
        val w = writableDatabase
        w.beginTransaction()
        try { return block(w).also { w.setTransactionSuccessful() } } finally { w.endTransaction() }
    }

    /** Bitácora de borrados: qué se borró y quién. */
    fun logDeletion(w: SQLiteDatabase, what: String, detail: String, by: LocalUser) = w.execSQL(
        "INSERT INTO deletions (ts, what, detail, user_name) VALUES (?, ?, ?, ?)", arrayOf(now(), what, detail, by.fullName))

    companion object {
        const val NAME = "tienda.db"
        /** Las mesas se releen cada segundo por teléfono: sin esto se recorre todo lo pedido desde que abrió el restaurante. */
        private val V8 = listOf(
            "CREATE INDEX table_items_session ON table_items(session_id)",
            "CREATE INDEX table_requests_session ON table_requests(session_id)",
            "CREATE INDEX returns_sale ON returns(sale_id)",
        )
        private val V7 = listOf(
            "CREATE TABLE customers (id INTEGER PRIMARY KEY AUTOINCREMENT, number TEXT NOT NULL UNIQUE, name TEXT NOT NULL, phone TEXT NOT NULL, email TEXT NOT NULL DEFAULT '', rfc TEXT NOT NULL DEFAULT '', discount REAL NOT NULL DEFAULT 0)",
            "CREATE TABLE promotions (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, product_id INTEGER REFERENCES products(id), category TEXT NOT NULL DEFAULT '', kind TEXT NOT NULL, percent REAL NOT NULL, buy INTEGER NOT NULL, pay INTEGER NOT NULL, start_date TEXT NOT NULL, end_date TEXT NOT NULL)",
            "CREATE TABLE vouchers (id INTEGER PRIMARY KEY AUTOINCREMENT, code TEXT NOT NULL UNIQUE, percent INTEGER NOT NULL, value INTEGER NOT NULL, stackable INTEGER NOT NULL, created TEXT NOT NULL, used TEXT NOT NULL DEFAULT '', used_sale INTEGER REFERENCES sales(id))",
            "CREATE TABLE cash_movements (id INTEGER PRIMARY KEY AUTOINCREMENT, ts TEXT NOT NULL, user_id INTEGER NOT NULL REFERENCES users(id), kind TEXT NOT NULL, cents INTEGER NOT NULL, reason TEXT NOT NULL DEFAULT '')",
            "CREATE TABLE returns (id INTEGER PRIMARY KEY AUTOINCREMENT, ts TEXT NOT NULL, sale_id INTEGER NOT NULL REFERENCES sales(id), product_id INTEGER NOT NULL REFERENCES products(id), title TEXT NOT NULL, qty REAL NOT NULL, by_weight INTEGER NOT NULL, defect INTEGER NOT NULL, reason TEXT NOT NULL, refund_cents INTEGER NOT NULL, restock INTEGER NOT NULL, method TEXT NOT NULL, user_id INTEGER NOT NULL REFERENCES users(id))",
            "CREATE TABLE orders (id INTEGER PRIMARY KEY AUTOINCREMENT, ts TEXT NOT NULL, user_id INTEGER NOT NULL REFERENCES users(id), customer_id INTEGER, customer TEXT NOT NULL, phone TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'pendiente', sale_id INTEGER REFERENCES sales(id))",
            "CREATE TABLE order_items (id INTEGER PRIMARY KEY AUTOINCREMENT, order_id INTEGER NOT NULL REFERENCES orders(id), product_id INTEGER REFERENCES products(id), title TEXT NOT NULL, details TEXT NOT NULL DEFAULT '', qty REAL NOT NULL, price_cents INTEGER NOT NULL, discount_cents INTEGER NOT NULL DEFAULT 0, by_weight INTEGER NOT NULL)",
            "CREATE TABLE stock_entries (id INTEGER PRIMARY KEY AUTOINCREMENT, ts TEXT NOT NULL, title TEXT NOT NULL, qty REAL NOT NULL, by_weight INTEGER NOT NULL, user_name TEXT NOT NULL)",
            "CREATE TABLE deletions (id INTEGER PRIMARY KEY AUTOINCREMENT, ts TEXT NOT NULL, what TEXT NOT NULL, detail TEXT NOT NULL, user_name TEXT NOT NULL)",
            "CREATE TABLE authorizations (id INTEGER PRIMARY KEY AUTOINCREMENT, ts TEXT NOT NULL, action TEXT NOT NULL, user_name TEXT NOT NULL, authorizer TEXT NOT NULL)",
            // Ventas: cliente, medios de pago y vale; lo anterior fue todo en efectivo.
            "ALTER TABLE sales ADD COLUMN customer TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE sales ADD COLUMN payment TEXT NOT NULL DEFAULT 'efectivo'",
            "ALTER TABLE sales ADD COLUMN card_cents INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE sales ADD COLUMN transfer_cents INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE sales ADD COLUMN vale_cents INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE sales ADD COLUMN voucher TEXT NOT NULL DEFAULT ''",
            // product_id pasa a aceptar NULL (producto personalizado de un pedido): SQLite solo lo permite volviendo a crear la tabla.
            "CREATE TABLE sale_items_new (id INTEGER PRIMARY KEY AUTOINCREMENT, sale_id INTEGER NOT NULL REFERENCES sales(id), product_id INTEGER REFERENCES products(id), title TEXT NOT NULL, qty REAL NOT NULL, price_cents INTEGER NOT NULL, by_weight INTEGER NOT NULL, discount_cents INTEGER NOT NULL DEFAULT 0, promotion_id INTEGER NOT NULL DEFAULT 0)",
            "INSERT INTO sale_items_new (id, sale_id, product_id, title, qty, price_cents, by_weight) SELECT id, sale_id, product_id, title, qty, price_cents, by_weight FROM sale_items",
            "DROP TABLE sale_items",
            "ALTER TABLE sale_items_new RENAME TO sale_items",
            "CREATE INDEX sale_items_sale ON sale_items(sale_id)",
            // Cortes: ahora por usuario, con fondo y movimientos. Los de antes (all_users) cerraban lo vendido por todos.
            "ALTER TABLE cash_cuts ADD COLUMN last_movement_id INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE cash_cuts ADD COLUMN card_cents INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE cash_cuts ADD COLUMN transfer_cents INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE cash_cuts ADD COLUMN vale_cents INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE cash_cuts ADD COLUMN notes TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE cash_cuts ADD COLUMN all_users INTEGER NOT NULL DEFAULT 0",
            "UPDATE cash_cuts SET all_users = 1",
            "ALTER TABLE products ADD COLUMN min_stock REAL NOT NULL DEFAULT 0",
            "ALTER TABLE products ADD COLUMN warranty_days INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE products ADD COLUMN extra_cents INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE products ADD COLUMN custom TEXT NOT NULL DEFAULT '{}'",
            "CREATE TABLE product_components (product_id INTEGER NOT NULL REFERENCES products(id), component_id INTEGER NOT NULL REFERENCES products(id), qty REAL NOT NULL, PRIMARY KEY (product_id, component_id))",
            "ALTER TABLE users ADD COLUMN photo BLOB",
            // Menú web de clientes y mesas juntadas.
            "ALTER TABLE dining_tables ADD COLUMN qr_key TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE dining_tables ADD COLUMN waiting_order TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE dining_tables ADD COLUMN waiting_since TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE dining_tables ADD COLUMN waiting_customer TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE table_sessions ADD COLUMN merged_into INTEGER REFERENCES table_sessions(id)",
            "ALTER TABLE table_sessions ADD COLUMN customer_id INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE table_sessions ADD COLUMN customer_diner TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE table_sessions ADD COLUMN pending_customer TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE table_sessions ADD COLUMN bill_at TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE table_sessions ADD COLUMN rate_key TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE table_items ADD COLUMN diner TEXT NOT NULL DEFAULT ''",
            "CREATE TABLE table_requests (id INTEGER PRIMARY KEY AUTOINCREMENT, session_id INTEGER NOT NULL REFERENCES table_sessions(id), kind TEXT NOT NULL, payload TEXT NOT NULL, created TEXT NOT NULL, resolved TEXT NOT NULL DEFAULT '')",
            "CREATE TABLE waiter_ratings (id INTEGER PRIMARY KEY AUTOINCREMENT, session_id INTEGER NOT NULL UNIQUE REFERENCES table_sessions(id), waiter_id INTEGER NOT NULL REFERENCES users(id), stars INTEGER NOT NULL, comment TEXT NOT NULL DEFAULT '', created TEXT NOT NULL)",
            "CREATE TABLE game_characters (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, photo BLOB NOT NULL)",
            "CREATE TABLE game_prompts (id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, text TEXT NOT NULL)",
        )
    }
}
