package com.josyrus.openpos.ui.local.products

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.josyrus.openpos.R
import com.josyrus.openpos.data.local.ProductRepository
import com.josyrus.openpos.domain.model.LocalProduct
import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.ui.components.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Lista de productos (todos, también los inactivos) con búsqueda; abre el editor. */
class ProductsViewModel(private val products: ProductRepository, private val strings: AppStrings,
                         private val read: (Uri, Int) -> String?, private val write: (Uri, String) -> Boolean) : ViewModel() {
    var category by mutableStateOf("") // "" = todas
    var message by mutableStateOf<Toast?>(null)
    /** Lo que pasó con el CSV importado. */
    var imported by mutableStateOf<String?>(null)
    var importing by mutableStateOf(false)
        private set
    var query by mutableStateOf("")
    var editing by mutableStateOf<LocalProduct?>(null)
    /** Sube al cerrar el editor: se relee la lista y sus fotos. */
    var refresh by mutableStateOf(0)
        private set

    val categories get() = products.categories()
    fun list() = products.search(query, limit = 2000, category = category)
    fun renameCategory(from: String, to: String) { products.renameCategory(from, to); category = ""; refresh++ }

    // --- CSV: el mismo archivo que exporta e importa el POS de escritorio
    fun export(uri: Uri) {
        val ok = write(uri, "\uFEFF" + products.exportCsv()) // con BOM: Excel lee bien los acentos
        message = Toast(strings(if (ok) R.string.csv_exported else R.string.csv_not_saved), !ok)
    }
    fun import(uri: Uri) {
        importing = true
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { read(uri, MAX_CSV)?.let(products::importCsv) } // miles de renglones: fuera de la pantalla
            importing = false
            imported = if (r == null) strings(R.string.csv_not_products) else strings(R.string.csv_imported, r.created, r.updated) +
                if (r.skipped.isEmpty()) "" else "\n\n" + strings(R.string.csv_skipped, r.skipped.size, r.skipped.take(20).joinToString())
            refresh++
        }
    }
    private companion object { const val MAX_CSV = 10 * 1024 * 1024 }
    fun photo(id: Long) = products.image(id)
    fun closeEditor() { editing = null; refresh++ }
}
