# OpenPOS-app

App Android (Kotlin + Jetpack Compose) de OpenPOS. Funciona de dos maneras:

- **Con PC**: es una extensión del POS de escritorio por la red local (HTTPS con el certificado fijado por su huella).
  - **Comercio:** escanear para vender, inventario, devoluciones, fotos, edición de productos y etiquetas.
  - **Restaurante:** modo mesero con mesas, carta, pedidos a cocina y lo que piden los clientes.
- **Solo en este teléfono**: el mismo punto de venta, sin PC. Los datos se guardan en SQLite en el teléfono.
  - **Venta:** clientes, descuentos, promociones (% y NxM), vales, pedidos y cotizaciones; efectivo, tarjeta, transferencia (CLABE y CoDi), vales de despensa o mixto.
  - **Caja:** apertura, entradas y salidas, corte (también a ciegas) y devoluciones por falla o política.
  - **Catálogo:** compuestos, existencias mínimas, garantía, datos propios, categorías y CSV compatible con el escritorio.
  - **Restaurante:** mesas, juntar y dividir cuentas, cocina, otros teléfonos como meseros y menú web para clientes con juegos.
  - **Administración:** roles con permisos y candados (autorización de otra persona), estadísticas, registros y avisos por Telegram.

No está lo que solo tiene sentido en la PC: base central PostgreSQL para varias cajas, impresión en hojas y atajos de teclado.
El menú web no muestra platillos en 3D.

Imprime recibos y etiquetas por Bluetooth: ESC/POS y Phomemo M110.

La primera vez pregunta en qué modo trabajar; se puede cambiar después sin perder los datos del teléfono.

## Conectar con la PC

1. En OpenPOS (escritorio), como administrador: **Configuración de tienda → Escáner de teléfono → Mostrar código QR**.
2. En la app: **Configuración → Escanear código QR del POS**, e inicia sesión con tu usuario y contraseña de OpenPOS.

Teléfono y computadora deben estar en el mismo wifi. El QR lleva la dirección, la llave de emparejamiento y la huella
del certificado: la app solo habla con esa PC, cifrado. El teléfono funciona mientras esa persona tenga la sesión
abierta en la computadora, y con los mismos permisos (un vendedor no suma inventario ni edita productos).

## Devoluciones

Se escanea el producto, se escribe la cantidad y el **número de venta** (obligatorio, viene en el ticket). La PC
revisa que el producto y la cantidad estén en esa venta y reembolsa lo que se pagó, con descuentos. Si el producto
entró en una promoción tipo 2x1, hay que devolver la promoción completa: la PC responde qué productos faltan.

## Impresoras

En **Impresoras** se emparejan por Bluetooth una impresora de recibos (ESC/POS, 58 u 80 mm) y una de etiquetas
(Phomemo M110). El logo del recibo se convierte a blanco y negro con tramado.

## Compilar y probar

Hay dos versiones de la misma app; solo cambia `store/StoreServices.kt`:

| Versión | Para | Escáner de productos | Actualizaciones |
|---|---|---|---|
| `play` | Google Play | El de Google (sin permiso de cámara); si no está disponible, ZXing | Aviso dentro de la app |
| `fdroid` | F-Droid | ZXing | Las da F-Droid |

```sh
./gradlew assembleFdroidDebug        # APK en app/build/outputs/apk/fdroid/debug/
./gradlew assemblePlayDebug          # APK en app/build/outputs/apk/play/debug/
./gradlew bundlePlayRelease          # AAB para subir a Google Play
./gradlew testFdroidDebugUnitTest    # pruebas unitarias
```

Requiere Android 7.0 o más nuevo (minSdk 24).

## Idiomas

Español, inglés, portugués, francés y chino. Sale en el idioma del teléfono (si no es uno de esos, en español) y se
cambia en Ajustes → Idioma o en Configuración (modo con PC); la elección se guarda en el teléfono.

Los textos están en `res/values/strings.xml` (español, el idioma por defecto) y en `values-en`, `-pt`, `-fr` y
`-zh`, con la misma clave en todos (`sell_charge_amount`, `waiter_menu_empty`…). En pantallas se usan con
`stringResource(R.string.…)`; en ViewModels, impresión y red, con `AppStrings` (`strings(R.string.…)`), que el
`AppContainer` da con el idioma elegido. `I18nTest` falla si un idioma no tiene alguna clave o cambia sus `%1$s`.

Los avisos del POS de escritorio traen su clave en la cabecera `X-Msg` (`key=TABLE_TAKEN&arg=Mesa%203&arg=Luis`);
`PosMessages` busca el texto `pos_…` en `PosMessageTexts.kt`. Si el POS manda una clave que esta versión no conoce,
se muestra el texto en español que trae la respuesta. Si agregas un aviso en el POS, agrega su `pos_…` en los cinco
`strings.xml` y en `PosMessageTexts.kt`: `I18nTest` lo revisa leyendo `../OpenPOS/src` cuando esa carpeta existe.

## Arquitectura

MVVM por capas. Cada clase hace una sola cosa. Si necesita otra cosa, la recibe ya hecha en su constructor; no la crea ella.

```
app/src/main/java/com/josyrus/openpos/
├── OpenPosApp.kt        Application: crea el AppContainer una sola vez
├── MainActivity.kt      solo ventana, tema y AppRoot
├── di/                  AppContainer: arma todas las dependencias (inyección manual)
├── domain/              lógica pura de Kotlin, sin Android: se prueba con JUnit
│   ├── model/           Role, carrito (CartLine, Ticket), LocalUser, LocalProduct, cortes
│   ├── print/           formato de recibos, etiquetas, M110, raster
│   ├── pc/              modelos del POS de escritorio (ticket, producto, sugerencias)
│   └── waiter/          mesas, carta, OrderDraft (reglas del pedido por mesa)
├── data/
│   ├── hub/             teléfono central: servidor HTTPS para meseros y cocina, y menú web de clientes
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
    ├── local/           onboarding/, login/, y una carpeta por sección (sell/, tables/, orders/, returns/, cut/…); Section.kt las lista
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

## Créditos y licencia

Copyright (C) 2026 josyrus

OpenPOS-App es software libre: puedes redistribuirlo y modificarlo bajo los términos de la
[Licencia Pública General de GNU](LICENSE), versión 3 o (a tu elección) cualquier versión posterior, publicada
por la Free Software Foundation (GPL-3.0-or-later). Quien distribuya la app o una versión modificada debe entregar
también su código fuente bajo la misma licencia. Se distribuye sin ninguna garantía.

Las tecnologías de terceros (Kotlin, Jetpack Compose, ZXing…) y sus licencias están en `CREDITOS.txt` del repo
de escritorio (`OpenPOS`), sección *OpenPOS-App*.
