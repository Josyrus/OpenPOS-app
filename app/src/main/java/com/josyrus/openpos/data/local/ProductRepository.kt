package com.josyrus.openpos.data.local

import android.database.Cursor
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import com.josyrus.openpos.R
import com.josyrus.openpos.domain.ProductCsv
import com.josyrus.openpos.domain.model.LocalProduct
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.i18n.AppStrings
import org.json.JSONObject

/** Productos de la tienda del teléfono, con su foto. */
class ProductRepository(private val db: PosDatabase, private val settings: SettingsRepository, private val strings: AppStrings) {
    private val cols = "id, barcode, title, category, price_cents, by_weight, stock, track_stock, active, image IS NOT NULL, description, emoji, " +
        "min_stock, warranty_days, extra_cents, custom"
    private fun product(c: Cursor) = LocalProduct(c.getLong(0), c.getString(1), c.getString(2), c.getString(3),
        c.getLong(4), c.getInt(5) == 1, c.getDouble(6), c.getInt(7) == 1, c.getInt(8) == 1, c.getInt(9) == 1, c.getString(10), c.getString(11),
        c.getDouble(12), c.getInt(13), c.getLong(14), textMap(c.getString(15)))

    /** Búsqueda por nombre, código o categoría; [onlyActive] para vender; [category] "" = todas. */
    fun search(query: String = "", onlyActive: Boolean = false, limit: Int = 1000, category: String = ""): List<LocalProduct> {
        val like = "%${query.trim().lowercase()}%"
        return db.query("SELECT $cols FROM products WHERE (lower(title) LIKE ? OR barcode LIKE ? OR lower(category) LIKE ?) AND (? = '' OR lower(category) = lower(?))" +
            (if (onlyActive) " AND active = 1" else "") + " ORDER BY title LIMIT $limit", like, like, like, category, category, row = ::product)
    }

    fun byBarcode(code: String): LocalProduct? = db.query("SELECT $cols FROM products WHERE barcode = ?", code.trim(), row = ::product).firstOrNull()
    fun find(id: Long): LocalProduct? = db.query("SELECT $cols FROM products WHERE id = ?", id, row = ::product).firstOrNull()

    // --- Categorías
    fun categories(): List<String> =
        db.query("SELECT category FROM products WHERE category <> '' GROUP BY lower(category) ORDER BY lower(category)") { it.getString(0) }
    /** Vacío = borrarla: sus productos quedan sin categoría. */
    fun renameCategory(from: String, to: String) = db.transaction { w ->
        w.execSQL("UPDATE products SET category = ? WHERE lower(category) = lower(?)", arrayOf(to.trim(), from))
        if (to.isNotBlank()) w.execSQL("UPDATE promotions SET category = ? WHERE lower(category) = lower(?)", arrayOf(to.trim(), from))
    }

    /** Sube al cambiar una foto: quien guarde copias las vuelve a leer. */
    @Volatile var photosVersion = 0
        private set

    fun image(productId: Long): ByteArray? =
        db.query("SELECT image FROM products WHERE id = ?", productId) { if (it.isNull(0)) null else it.getBlob(0) }.firstOrNull()

    /** null si salió bien; si no, el mensaje para mostrar. [image]: null = dejar la que tenga. [parts]: componentes; null = dejarlos. */
    fun save(p: LocalProduct, image: ByteArray?, parts: Map<Long, Double>? = null): String? {
        val v = values("barcode" to p.barcode.trim(), "title" to p.title.trim(), "category" to p.category.trim(), "price_cents" to p.priceCents,
            "by_weight" to p.byWeight, "stock" to p.stock, "track_stock" to p.trackStock, "active" to p.active, "description" to p.description.trim(),
            "emoji" to p.emoji.trim(), "min_stock" to p.minStock, "warranty_days" to p.warrantyDays, "extra_cents" to p.extraCents,
            "custom" to JSONObject(p.custom.filterValues { it.isNotEmpty() }).toString())
        if (image != null) v.put("image", image)
        return try {
            db.transaction { w ->
                val id = if (p.id == 0L) w.insertOrThrow("products", null, v) else p.id.also { w.update("products", v, "id = ?", arrayOf(it.toString())) }
                if (parts != null) setComponents(w, id, parts)
                recalcComposites(w)
            }
            if (image != null) photosVersion++
            null
        } catch (e: SQLiteConstraintException) { strings(R.string.products_code_exists, p.barcode.trim()) }
        catch (e: IllegalArgumentException) { strings(R.string.products_bad_component) }
    }

    // --- Compuestos: su precio es la suma de sus componentes más el extra, y al venderlo descuenta las existencias de cada uno.
    fun components(id: Long): Map<Long, Double> =
        db.query("SELECT component_id, qty FROM product_components WHERE product_id = ?", id) { it.getLong(0) to it.getDouble(1) }.toMap()

    private fun setComponents(w: SQLiteDatabase, id: Long, parts: Map<Long, Double>) {
        w.delete("product_components", "product_id = ?", arrayOf(id.toString()))
        if (parts.isEmpty()) return
        val composites = db.query("SELECT DISTINCT product_id FROM product_components") { it.getLong(0) }
        val isPart = db.query("SELECT 1 FROM product_components WHERE component_id = ?", id) { true }.isNotEmpty()
        require(!isPart && parts.all { (c, q) -> c != id && c !in composites && q > 0 }) // ni él mismo ni otro compuesto
        parts.forEach { (c, q) -> w.insertOrThrow("product_components", null, values("product_id" to id, "component_id" to c, "qty" to q)) }
    }

    /** También al cambiar el precio de un componente. */
    private fun recalcComposites(w: SQLiteDatabase) = w.execSQL("""UPDATE products SET price_cents = extra_cents +
        (SELECT CAST(ROUND(SUM(pc.qty * c.price_cents)) AS INTEGER) FROM product_components pc JOIN products c ON c.id = pc.component_id WHERE pc.product_id = products.id)
        WHERE id IN (SELECT product_id FROM product_components)""")

    /** Entrada de inventario: queda en Registros a nombre de quien la hizo. */
    fun addStock(p: LocalProduct, qty: Double, by: LocalUser) = db.transaction { w ->
        w.execSQL("UPDATE products SET stock = stock + ? WHERE id = ?", arrayOf<Any>(qty, p.id))
        w.insertOrThrow("stock_entries", null, values("ts" to db.now(), "title" to p.title, "qty" to qty, "by_weight" to p.byWeight, "user_name" to by.fullName))
    }

    // --- Campos personalizados: nombre → tipo (ProductCsv.TYPES), en Ajustes; cada producto guarda sus valores.
    val customFields: Map<String, String> get() = textMap(settings.get("custom_fields", "{}"))

    fun addCustomField(name: String, type: String): Boolean {
        val clean = name.trim()
        if (clean.isEmpty() || (customFields.keys + ProductCsv.FIELDS).any { it.equals(clean, true) }) return false
        settings.set("custom_fields", JSONObject(customFields + (clean to type)).toString())
        return true
    }

    /** Lo borra, con su valor en todos los productos. */
    fun removeCustomField(name: String) = db.transaction { w ->
        settings.set("custom_fields", JSONObject(customFields - name).toString())
        for (p in search(limit = Int.MAX_VALUE)) if (name in p.custom)
            w.update("products", values("custom" to JSONObject(p.custom - name).toString()), "id = ?", arrayOf(p.id.toString()))
    }

    // --- CSV
    fun exportCsv(): String {
        val fields = customFields.keys.toList()
        return ProductCsv.toCsv(listOf(ProductCsv.FIELDS + fields) + search(limit = Int.MAX_VALUE).map { ProductCsv.row(it, fields) })
    }

    data class ImportResult(val created: Int, val updated: Int, val skipped: List<Int>)
    /** Crea o actualiza por código de barras (o por título si no trae). Las filas que no sirven se omiten y se dicen por número. null: no es un CSV de productos. */
    fun importCsv(text: String): ImportResult? {
        val rows = ProductCsv.parse(text)
        val headers = rows.firstOrNull() ?: return null
        val names = headers.map { it.trim().lowercase() }
        if (names.none { it == ProductCsv.FIELDS[0].lowercase() || it == ProductCsv.FIELDS[1].lowercase() }) return null
        var created = 0; var updated = 0
        val skipped = mutableListOf<Int>()
        val types = customFields
        db.transaction {
            rows.drop(1).forEachIndexed { i, row ->
                if (row.all { it.isBlank() }) return@forEachIndexed
                val probe = ProductCsv.apply(LocalProduct(title = "-", priceCents = 1), headers, row, types)
                val old = probe?.let { p -> if (p.barcode.isNotEmpty()) byBarcode(p.barcode) else search(p.title).firstOrNull { it.title.equals(p.title, true) } }
                val p = ProductCsv.apply(old ?: LocalProduct(), headers, row, types)?.let { if (it.barcode.isEmpty()) it.copy(barcode = newBarcode()) else it }
                if (p == null || save(p, null) != null) skipped += i + 2 else if (old == null) created++ else updated++
            }
        }
        return ImportResult(created, updated, skipped)
    }

    /** Código interno EAN-13 (empieza con 2: reservado para uso de la tienda), para lo que no trae. */
    fun newBarcode(): String {
        while (true) {
            val base = "2" + List(11) { (0..9).random() }.joinToString("")
            val sum = base.mapIndexed { i, c -> c.digitToInt() * if (i % 2 == 0) 1 else 3 }.sum()
            val code = base + (10 - sum % 10) % 10
            if (byBarcode(code) == null) return code
        }
    }

    /** Agrega los de [DemoProducts] que falten; regresa cuántos agregó. */
    fun addDemoProducts(): Int = DemoProducts.count { save(it, null) == null }

    private fun textMap(json: String): Map<String, String> =
        runCatching { JSONObject(json).let { o -> o.keys().asSequence().associateWith { o.getString(it) } } }.getOrDefault(emptyMap())
}
