package com.example.escanerpos.data.local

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
class PosDatabase(context: Context) : SQLiteOpenHelper(context, "tienda.db", null, 3) {

    override fun onConfigure(db: SQLiteDatabase) = db.setForeignKeyConstraintsEnabled(true)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE users (id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT NOT NULL UNIQUE COLLATE NOCASE,
            full_name TEXT NOT NULL, role TEXT NOT NULL, password TEXT NOT NULL, active INTEGER NOT NULL DEFAULT 1)""")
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
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL("ALTER TABLE products ADD COLUMN description TEXT NOT NULL DEFAULT ''") // v2: descripción
        if (oldVersion < 3) db.execSQL("ALTER TABLE products ADD COLUMN emoji TEXT NOT NULL DEFAULT ''")       // v3: emoji
    }

    /** Fecha y hora con que se guardan ventas y cortes. */
    fun now(): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
}
