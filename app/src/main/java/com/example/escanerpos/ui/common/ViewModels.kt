package com.example.escanerpos.ui.common

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.escanerpos.OpenPosApp
import com.example.escanerpos.di.AppContainer

/** El [AppContainer] de la app, para crear ViewModels. */
@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as OpenPosApp).container

/** ViewModel de la pantalla actual, creado con las piezas del [AppContainer]. Vive lo que dure su [ScreenScope]. */
@Composable
inline fun <reified VM : ViewModel> appViewModel(key: String? = null, crossinline create: (AppContainer) -> VM): VM {
    val container = appContainer()
    return viewModel(key = key, factory = viewModelFactory { initializer { create(container) } })
}

/** Guarda los ViewModels de cada [ScreenScope] hijo; sobrevive a la rotación porque es un ViewModel. */
class ScopedStores : ViewModel() {
    private val stores = mutableMapOf<String, ViewModelStore>()
    fun get(key: String) = stores.getOrPut(key) { ViewModelStore() }
    fun clear(key: String) = stores.remove(key)?.clear()
    override fun onCleared() { stores.values.forEach { it.clear() }; stores.clear() }
}

private tailrec fun Context.activity(): Activity? = this as? Activity ?: (this as? ContextWrapper)?.baseContext?.activity()

/**
 * Los ViewModels creados dentro viven mientras [key] se muestre (como un remember) y siguen al girar el teléfono.
 * Al salir de la pantalla se borran: su estado y sus corrutinas terminan.
 */
@Composable
fun ScreenScope(key: String, content: @Composable () -> Unit) {
    val holder: ScopedStores = viewModel()
    val activity = LocalContext.current.activity()
    val owner = remember(key) { object : ViewModelStoreOwner { override val viewModelStore = holder.get(key) } }
    DisposableEffect(key) { onDispose { if (activity?.isChangingConfigurations != true) holder.clear(key) } }
    CompositionLocalProvider(LocalViewModelStoreOwner provides owner, content = content)
}
