package com.example.escanerpos.ui.local.products

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.escanerpos.data.local.ProductRepository
import com.example.escanerpos.domain.model.LocalProduct

/** Lista de productos (todos, también los inactivos) con búsqueda; abre el editor. */
class ProductsViewModel(private val products: ProductRepository) : ViewModel() {
    var query by mutableStateOf("")
    var editing by mutableStateOf<LocalProduct?>(null)
    /** Sube al cerrar el editor: se relee la lista y sus fotos. */
    var refresh by mutableStateOf(0)
        private set

    fun list() = products.search(query)
    fun photo(id: Long) = products.image(id)
    fun closeEditor() { editing = null; refresh++ }
}
