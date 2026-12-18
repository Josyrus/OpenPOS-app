package com.josyrus.openpos

import android.app.Application
import com.josyrus.openpos.di.AppContainer

/** La aplicación: dueña del [AppContainer] que comparten todas las pantallas. */
class OpenPosApp : Application() {
    val container by lazy { AppContainer(this) }
}
