# OpenPOS-App

App Android (Kotlin + Jetpack Compose, minSdk 24) de OpenPOS. Paquete `com.josyrus.openpos`, un solo módulo `:app`.
Dos modos: **con PC** (cliente HTTPS del POS de escritorio, repo hermano `../OpenPOS`) y **solo en el teléfono** (SQLite propio).
El README explica la arquitectura y las reglas: léelo solo si la tarea toca algo que este archivo no cubre.

## Mapa rápido (`app/src/main/java/com/josyrus/openpos/`)
- `domain/` lógica pura (sin Android), probada en `app/src/test/` (la base, con SQLite de Robolectric en `DatabaseTest`). `data/` local (SQLite), prefs, remote (PosApi, PosJson, PosHttpClient).
- `device/` Bluetooth, impresión, foto. `ui/` pantallas + ViewModels; `di/AppContainer.kt` arma las dependencias.
- `app/src/play` y `app/src/fdroid`: lo único que cambia entre las dos versiones (`store/StoreServices.kt`, mismas funciones en ambas).
- `assets/CREDITOS.txt`: copia de `../OpenPOS/CREDITOS.txt` (Ajustes → Acerca de); al cambiar uno, copiar al otro.
- `assets/web/`: copia de `../OpenPOS/resources/web` (menú de clientes, sin `vendor/`); la sirve `data/hub/CustomerApi.kt`.
- Rutas del POS: `data/remote/PosApi.kt`. Su lado servidor: `../OpenPOS/src/services/PhoneApi.cpp`.

## Comandos
- Compilar: `./gradlew assembleFdroidDebug` (o `assemblePlayDebug`) · Pruebas: `./gradlew testFdroidDebugUnitTest` (tardan minutos: corre solo las pruebas
  que tocan el cambio con `--tests 'com.josyrus.openpos.I18nTest'`, y avisa antes de correr todo).

## Convenciones
- Versión en `VERSION` (la lee Gradle); al publicar, subir también `versionCode` en `app/build.gradle.kts` y agregar `fastlane/metadata/android/*/changelogs/<versionCode>.txt`.
- Nada de Google fuera de `src/play`: la versión de F-Droid debe ser toda software libre.
- El modo solo-teléfono sigue las reglas del escritorio: si cambia una (permisos, ofertas, devoluciones, CSV), cambia en los dos.
- Lo que cambie en la base local: subir la versión en `PosDatabase` y agregar su paso en `onUpgrade` (hay tiendas con datos).
- Textos de UI y comentarios en español. Vistas solo pintan; lógica en ViewModel; reglas en `domain/`.
- Textos en `res/values/strings.xml` + `values-en|pt|fr|zh`: misma clave y mismos `%1$s` en los cinco (`I18nTest`).
  No leas esos archivos completos: `grep -n 'clave' app/src/main/res/values*/strings.xml` y edita por clave.
- Avisos del POS (cabecera `X-Msg`): clave nueva en PhoneApi.cpp → `pos_…` en los cinco strings.xml + `PosMessageTexts.kt`.
- Dependencias nuevas: en `gradle/libs.versions.toml` y en `../OpenPOS/CREDITOS.txt` (sección OpenPOS-App).

## No leer (generado o binario)
`build/`, `app/build/`, `.gradle/`, `.kotlin/`, `.idea/`, `gradle/wrapper/`, `app/src/main/res/mipmap-*/`.
