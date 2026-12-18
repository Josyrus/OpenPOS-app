# OpenPOS-App

App Android (Kotlin + Jetpack Compose, minSdk 24) de OpenPOS. Paquete `com.josyrus.openpos`, un solo módulo `:app`.
Dos modos: **con PC** (cliente HTTPS del POS de escritorio, repo hermano `../OpenPOS`) y **solo en el teléfono** (SQLite propio).
El README explica la arquitectura y las reglas: léelo solo si la tarea toca algo que este archivo no cubre.

## Mapa rápido (`app/src/main/java/com/josyrus/openpos/`)
- `domain/` lógica pura (sin Android), probada en `app/src/test/`. `data/` local (SQLite), prefs, remote (PosApi, PosJson, PosHttpClient).
- `device/` Bluetooth, impresión, foto. `ui/` pantallas + ViewModels; `di/AppContainer.kt` arma las dependencias.
- Rutas del POS: `data/remote/PosApi.kt`. Su lado servidor: `../OpenPOS/src/services/PhoneApi.cpp`.

## Comandos
- Compilar: `./gradlew assembleDebug` · Pruebas: `./gradlew testDebugUnitTest` (tardan minutos: corre solo las pruebas
  que tocan el cambio con `--tests 'com.josyrus.openpos.I18nTest'`, y avisa antes de correr todo).

## Convenciones
- Textos de UI y comentarios en español. Vistas solo pintan; lógica en ViewModel; reglas en `domain/`.
- Textos en `res/values/strings.xml` + `values-en|pt|fr|zh`: misma clave y mismos `%1$s` en los cinco (`I18nTest`).
  No leas esos archivos completos: `grep -n 'clave' app/src/main/res/values*/strings.xml` y edita por clave.
- Avisos del POS (cabecera `X-Msg`): clave nueva en PhoneApi.cpp → `pos_…` en los cinco strings.xml + `PosMessageTexts.kt`.
- Dependencias nuevas: en `gradle/libs.versions.toml` y en `../OpenPOS/CREDITOS.txt` (sección OpenPOS-App).

## No leer (generado o binario)
`build/`, `app/build/`, `.gradle/`, `.kotlin/`, `.idea/`, `gradle/wrapper/`, `app/src/main/res/mipmap-*/`.
