package com.josyrus.openpos.data.local

import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.R
import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteConstraintException
import com.josyrus.openpos.domain.model.LocalProduct

/** Productos de la tienda del teléfono, con su foto. */
class ProductRepository(private val db: PosDatabase, private val strings: AppStrings) {
    private val cols = "id, barcode, title, category, price_cents, by_weight, stock, track_stock, active, image IS NOT NULL, description, emoji"
    private fun product(c: Cursor) = LocalProduct(c.getLong(0), c.getString(1), c.getString(2), c.getString(3),
        c.getLong(4), c.getInt(5) == 1, c.getDouble(6), c.getInt(7) == 1, c.getInt(8) == 1, c.getInt(9) == 1, c.getString(10), c.getString(11))

    /** Búsqueda por nombre, código o categoría; [onlyActive] para vender. */
    fun search(query: String = "", onlyActive: Boolean = false): List<LocalProduct> {
        val like = "%${query.trim().lowercase()}%"
        return db.readableDatabase.rawQuery(
            "SELECT $cols FROM products WHERE (lower(title) LIKE ? OR barcode LIKE ? OR lower(category) LIKE ?)" +
                (if (onlyActive) " AND active = 1" else "") + " ORDER BY title LIMIT 200", arrayOf(like, like, like)).use {
            buildList { while (it.moveToNext()) add(product(it)) }
        }
    }

    fun byBarcode(code: String): LocalProduct? =
        db.readableDatabase.rawQuery("SELECT $cols FROM products WHERE barcode = ?", arrayOf(code.trim())).use {
            if (it.moveToFirst()) product(it) else null
        }

    fun categories(): List<String> = db.readableDatabase.rawQuery(
        "SELECT category FROM products WHERE category <> '' GROUP BY lower(category) ORDER BY lower(category)", null).use {
        buildList { while (it.moveToNext()) add(it.getString(0)) }
    }

    fun image(productId: Long): ByteArray? =
        db.readableDatabase.rawQuery("SELECT image FROM products WHERE id = ?", arrayOf(productId.toString())).use {
            if (it.moveToFirst() && !it.isNull(0)) it.getBlob(0) else null
        }

    /** null si salió bien; si no, el mensaje para mostrar. [image]: null = dejar la que tenga. */
    fun save(p: LocalProduct, image: ByteArray?): String? {
        val v = ContentValues().apply {
            put("barcode", p.barcode.trim()); put("title", p.title.trim()); put("category", p.category.trim())
            put("price_cents", p.priceCents); put("by_weight", if (p.byWeight) 1 else 0); put("stock", p.stock)
            put("track_stock", if (p.trackStock) 1 else 0); put("active", if (p.active) 1 else 0)
            put("description", p.description.trim())
            put("emoji", p.emoji.trim())
            if (image != null) put("image", image)
        }
        return try {
            if (p.id == 0L) db.writableDatabase.insertOrThrow("products", null, v)
            else db.writableDatabase.update("products", v, "id = ?", arrayOf(p.id.toString()))
            null
        } catch (e: SQLiteConstraintException) { strings(R.string.products_code_exists, p.barcode.trim()) }
    }

    /** Agrega los de [DemoProducts] que falten; regresa cuántos agregó. */
    fun addDemoProducts(): Int = DemoProducts.count { save(it, null) == null }
}
