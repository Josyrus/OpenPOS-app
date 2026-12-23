package com.josyrus.openpos.ui.local.products

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.josyrus.openpos.R
import com.josyrus.openpos.data.local.ProductRepository
import com.josyrus.openpos.device.photo.PhotoProcessor
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.ProductCsv
import com.josyrus.openpos.domain.formatQty
import com.josyrus.openpos.domain.model.LocalProduct
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.MIN_WARRANTY_DAYS
import com.josyrus.openpos.domain.parseQuantity
import com.josyrus.openpos.i18n.AppStrings
import java.io.File
import kotlin.math.roundToLong

/** Alta o edición de un producto: el formulario, la foto nueva y guardar. */
class ProductEditorViewModel(val initial: LocalProduct, private val by: LocalUser, private val products: ProductRepository, private val strings: AppStrings) : ViewModel() {
    var barcode by mutableStateOf(initial.barcode)
    var title by mutableStateOf(initial.title)
    var category by mutableStateOf(initial.category)
    var description by mutableStateOf(initial.description)
    var emoji by mutableStateOf(initial.emoji)
    var price by mutableStateOf(if (initial.id == 0L) "" else Money.format(initial.priceCents).removePrefix("$"))
    var byWeight by mutableStateOf(initial.byWeight)
    var stock by mutableStateOf(if (initial.id == 0L) "0" else formatQty(initial.stock))
    var minStock by mutableStateOf(if (initial.minStock > 0) formatQty(initial.minStock) else "")
    var warranty by mutableStateOf(if (initial.warrantyDays > 0) initial.warrantyDays.toString() else "")
    /** Compuesto: sus componentes y cuánto lleva de cada uno; su precio es la suma más [extra]. */
    var parts by mutableStateOf(products.components(initial.id).mapNotNull { (id, q) -> products.find(id)?.let { it to q } })
    var composite by mutableStateOf(parts.isNotEmpty())
    var extra by mutableStateOf(if (initial.extraCents > 0) Money.format(initial.extraCents).removePrefix("$") else "")
    var types by mutableStateOf(products.customFields)
        private set
    var custom by mutableStateOf(initial.custom)
    var entry by mutableStateOf("") // existencias que llegan: se suman y quedan en Registros
    var trackStock by mutableStateOf(initial.trackStock)
    var active by mutableStateOf(initial.active)
    var error by mutableStateOf<String?>(null)
    private var newImage by mutableStateOf<ByteArray?>(null)
    private val savedImage = if (initial.hasImage) products.image(initial.id) else null
    val shownImage get() = newImage ?: savedImage
    val categories = products.categories()

    private val extraCents get() = if (extra.isBlank()) 0L else Money.parse(extra)
    val priceCents get() = if (composite) extraCents?.plus(parts.sumOf { (p, q) -> p.priceCents * q }.roundToLong())?.takeIf { parts.isNotEmpty() } else Money.parse(price)
    private val minValue get() = if (minStock.isBlank()) 0.0 else minStock.replace(',', '.').toDoubleOrNull()?.takeIf { it >= 0 }
    private val warrantyValue get() = if (warranty.isBlank()) 0 else warranty.toIntOrNull()?.takeIf { it >= MIN_WARRANTY_DAYS }

    /** Para armar el compuesto: activos que no son compuestos ni él mismo. */
    fun search(q: String) = if (q.isBlank()) emptyList() else products.search(q, onlyActive = true, limit = 6).filter { it.id != initial.id && products.components(it.id).isEmpty() }
    fun setPart(p: LocalProduct, qty: Double) { parts = if (qty <= 0) parts.filter { it.first.id != p.id } else if (parts.any { it.first.id == p.id }) parts.map { if (it.first.id == p.id) p to qty else it } else parts + (p to qty) }
    fun addField(name: String, type: String) { if (products.addCustomField(name, type)) types = products.customFields else error = strings(R.string.products_field_exists) }
    fun removeField(name: String) { products.removeCustomField(name); types = products.customFields; custom = custom - name }
    private val stockValue get() = stock.replace(',', '.').toDoubleOrNull()
    val valid get() = title.isNotBlank() && (priceCents ?: 0) > 0 && stockValue != null && minValue != null && warrantyValue != null &&
        types.all { (n, t) -> ProductCsv.normalize(t, custom[n].orEmpty()) != null }
    /** Lo que sale en la etiqueta con lo que hay en pantalla, aunque aún no se guarde. */
    val labelPrice get() = priceCents?.let { Money.format(it) + if (byWeight) "/kg" else "" } ?: ""

    fun onPhoto(file: File) { newImage = PhotoProcessor.productPhoto(file) ?: run { error = strings(R.string.common_could_not_read_photo); null } }

    /** Llegó mercancía: se suma a lo que hay ahora en la base (pudo venderse algo mientras tanto). */
    fun addStock() {
        val q = parseQuantity(entry, initial.byWeight) ?: return
        products.addStock(initial, q, by)
        products.find(initial.id)?.let { stock = formatQty(it.stock) }
        entry = ""
    }

    /** true si se guardó. [onlyActive]: quien solo puede dar de baja no cambia nada más. */
    fun save(onlyActive: Boolean = false): Boolean {
        if (onlyActive) { error = products.save(initial.copy(active = active), null); return error == null }
        if (barcode.isBlank()) barcode = products.newBarcode() // no trae: uno de la tienda, para su etiqueta
        error = products.save(initial.copy(barcode = barcode, title = title, category = category, description = description, emoji = emoji,
            priceCents = priceCents!!, byWeight = byWeight, stock = stockValue!!, trackStock = trackStock, active = active,
            minStock = minValue!!, warrantyDays = warrantyValue!!, extraCents = if (composite) extraCents ?: 0 else 0,
            custom = types.mapValues { (n, t) -> ProductCsv.normalize(t, custom[n].orEmpty()).orEmpty() }), newImage,
            if (composite) parts.associate { it.first.id to it.second } else emptyMap())
        return error == null
    }
}
