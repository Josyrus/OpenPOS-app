import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.josyrus.openpos"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.josyrus.openpos"
        minSdk = 24
        targetSdk = 37
        versionCode = 2 // sube en cada versión publicada
        versionName = rootProject.file("VERSION").readText().trim()
    }

    // Llave de firma: keystore.properties no está en git; sin él, release sale sin firmar
    val keystoreFile = rootProject.file("keystore.properties")
    if (keystoreFile.exists()) {
        val props = Properties().apply { keystoreFile.inputStream().use { load(it) } }
        signingConfigs {
            create("release") {
                storeFile = file(props.getProperty("storeFile"))
                storePassword = props.getProperty("storePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
            }
        }
    }

    // Dos versiones de la misma app: "play" usa servicios de Google (src/play); "fdroid" es toda software libre (src/fdroid).
    flavorDimensions += "tienda"
    productFlavors {
        create("play") { dimension = "tienda" }
        create("fdroid") { dimension = "tienda" }
    }
    // Bloque cifrado que solo lee Google: F-Droid lo rechaza y a Play le basta con lo que hay en el bundle.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    // El idioma se elige en la app: todos deben venir instalados, no solo el del teléfono.
    bundle { language { enableSplit = false } }

    buildTypes {
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    "playImplementation"(libs.play.code.scanner)
    "playImplementation"(libs.play.app.update)
    implementation(libs.zxing.android.embedded) // escáner sin Google Play services
    testImplementation(libs.junit)
    testImplementation(libs.robolectric) // SQLite de verdad en la PC, sin teléfono
    testImplementation(libs.org.json) // en pruebas JVM, org.json de Android es solo un esqueleto
}