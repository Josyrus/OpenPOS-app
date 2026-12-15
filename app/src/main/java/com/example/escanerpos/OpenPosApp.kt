package com.example.escanerpos

import android.app.Application
import com.example.escanerpos.di.AppContainer

/** La aplicación: dueña del [AppContainer] que comparten todas las pantallas. */
class OpenPosApp : Application() {
    val container by lazy { AppContainer(this) }
}
