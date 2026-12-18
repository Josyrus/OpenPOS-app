package com.josyrus.openpos.ui.local.products

import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.josyrus.openpos.data.local.ProductRepository
import com.josyrus.openpos.device.photo.PhotoProcessor
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.formatQty
import com.josyrus.openpos.domain.model.LocalProduct
import java.io.File

/** Alta o edición de un producto: el formulario, la foto nueva y guardar. */
class ProductEditorViewModel(val initial: LocalProduct, private val products: ProductRepository, private val strings: AppStrings) : ViewModel() {
    var barcode by mutableStateOf(initial.barcode)
    var title by mutableStateOf(initial.title)
    var category by mutableStateOf(initial.category)
    var description by mutableStateOf(initial.description)
    var emoji by mutableStateOf(initial.emoji)
    var price by mutableStateOf(if (initial.id == 0L) "" else Money.format(initial.priceCents).removePrefix("$"))
    var byWeight by mutableStateOf(initial.byWeight)
    var stock by mutableStateOf(if (initial.id == 0L) "0" else formatQty(initial.stock))
    var trackStock by mutableStateOf(initial.trackStock)
    var active by mutableStateOf(initial.active)
    var error by mutableStateOf<String?>(null)
    private var newImage by mutableStateOf<ByteArray?>(null)
    private val savedImage = if (initial.hasImage) products.image(initial.id) else null
    val shownImage get() = newImage ?: savedImage
    val categories = products.categories()

    val priceCents get() = Money.parse(price)
    private val stockValue get() = stock.replace(',', '.').toDoubleOrNull()
    val valid get() = barcode.isNotBlank() && title.isNotBlank() && priceCents != null && stockValue != null
    /** Lo que sale en la etiqueta con lo que hay en pantalla, aunque aún no se guarde. */
    val labelPrice get() = priceCents?.let { Money.format(it) + if (byWeight) "/kg" else "" } ?: ""

    fun onPhoto(file: File) { newImage = PhotoProcessor.productPhoto(file) ?: run { error = strings(R.string.common_could_not_read_photo); null } }

    /** true si se guardó. */
    fun save(): Boolean {
        error = products.save(initial.copy(barcode = barcode, title = title, category = category, description = description, emoji = emoji,
            priceCents = priceCents!!, byWeight = byWeight, stock = stockValue!!, trackStock = trackStock, active = active), newImage)
        return error == null
    }
}
