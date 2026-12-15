# OpenPOS-app

App Android (Kotlin + Jetpack Compose) de OpenPOS. Funciona de dos maneras:

- **Con PC**: es una extensión del POS de escritorio por la red local (HTTPS con el certificado fijado por su huella).
  - **Comercio:** escanear para vender, inventario, devoluciones, fotos, edición de productos y etiquetas.
  - **Restaurante:** modo mesero con mesas, carta, pedidos a cocina y lo que piden los clientes.
- **Solo en este teléfono**: una tienda completa sin PC (ventas, corte de caja, productos, usuarios, ajustes). Los datos se guardan en SQLite en el teléfono.

Imprime recibos y etiquetas por Bluetooth: ESC/POS y Phomemo M110.

## Compilar y probar

```sh
./gradlew assembleDebug        # APK en app/build/outputs/apk/debug/
./gradlew testDebugUnitTest    # pruebas unitarias (lógica de dominio, enlace con el POS, pedidos, temas)
```

Requiere Android 7.0 o más nuevo (minSdk 24).

## Arquitectura

MVVM por capas. Cada clase hace una sola cosa. Si necesita otra cosa, la recibe ya hecha en su constructor; no la crea ella.

```
app/src/main/java/com/example/escanerpos/
├── OpenPosApp.kt        Application: crea el AppContainer una sola vez
├── MainActivity.kt      solo ventana, tema y AppRoot
├── di/                  AppContainer: arma todas las dependencias (inyección manual)
├── domain/              lógica pura de Kotlin, sin Android: se prueba con JUnit
│   ├── model/           Role, carrito (CartLine, Ticket), LocalUser, LocalProduct, cortes
│   ├── print/           formato de recibos, etiquetas, M110, raster
│   ├── pc/              modelos del POS de escritorio (ticket, producto, sugerencias)
│   └── waiter/          mesas, carta, OrderDraft (reglas del pedido por mesa)
├── data/
│   ├── local/           PosDatabase (SQLite) + un repositorio por tabla
│   ├── prefs/           PosPreferences (modo, sesión, configuración de la PC)
│   └── remote/          PosHttpClient (transporte), PosApi (rutas), PosJson (parseo), PosLink/PosConfig
├── device/              hardware: printer/ (Bluetooth, PrintService, ajustes), logo/, photo/, Beeper
└── ui/
    ├── common/          appViewModel, ScreenScope
    ├── components/      piezas reutilizables (Field, Panel, TopBar, Toast, DetailSheet…)
    ├── theme/           colores, OpenPOSTheme, ThemeManager
    ├── app/, chooser/   raíz y elección de modo
    ├── pc/              login/, settings/, scan/, waiter/ y PcSessionViewModel
    ├── local/           onboarding/, login/, sell/, cut/, products/, users/, settings/
    ├── printers/        pestañas de impresoras y botón de imprimir etiqueta
    ├── scanner/         ScanActivity (ZXing) y opciones de escaneo
    └── camera/          tomar foto con permiso de cámara
```

### Reglas

- **Dependencias en un solo sentido:** `ui → (data, device) → domain`. `domain` no importa nada de Android, de `data` ni de `ui`.
- **Vistas (`*Screen.kt`, diálogos):** solo pintan el estado y avisan al ViewModel. No tocan SQLite, HTTP ni Bluetooth.
- **ViewModels (`*ViewModel.kt`):** uno por pantalla.
  - Guardan el estado en `mutableStateOf` con `private set`.
  - Exponen acciones (`pay()`, `sendOrder()`…).
  - El polling y las esperas corren en `viewModelScope`.
- **Repositorios y servicios:** uno por responsabilidad. Ejemplos:
  - `ProductRepository` solo maneja la tabla de productos.
  - `PrintService` solo arma y manda impresiones.
  - `PosApi` solo conoce las rutas del POS; `PosJson` solo interpreta sus respuestas.
- **Textos de la interfaz y comentarios:** en español.

### Ciclo de vida de los ViewModels

- `appViewModel { c -> MiViewModel(c.repo, …) }` crea el ViewModel con las piezas del `AppContainer`.
- `ScreenScope("clave") { … }` hace que los ViewModels de adentro vivan mientras esa pantalla se muestre:
  - Siguen al girar el teléfono.
  - Se borran al salir, junto con sus corrutinas.
  - Si la clave cambia (por ejemplo, `"scan-$token"`), la pantalla empieza de cero.

### Agregar una pantalla

1. Si hace falta, agrega el acceso a datos en `data/` o el hardware en `device/`, y regístralo en `di/AppContainer.kt`.
2. Crea `ui/<sección>/MiViewModel.kt`. Recibe en el constructor solo lo que usa.
3. Crea `ui/<sección>/MiScreen.kt`. Obtiene el ViewModel con `appViewModel { MiViewModel(it.…) }` y solo pinta.
4. Muéstrala desde quien navega (`LocalApp`, `PcApp`…) dentro de un `ScreenScope`.
5. Si tiene reglas de negocio, ponlas en `domain/` y pruébalas en `app/src/test/`.
