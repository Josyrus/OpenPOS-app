package com.josyrus.openpos.store

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import com.josyrus.openpos.ui.scanner.BarcodeScan
import com.journeyapps.barcodescanner.ScanContract

/** Lo que cambia según la tienda de apps. F-Droid: solo software libre, nada de Google (su gemelo está en src/play). */

/** Regresa la función que abre el escáner de códigos de barras de productos, con ZXing. */
@Composable
fun rememberProductScanner(prompt: String, beep: Boolean, onCode: (String) -> Unit): () -> Unit {
    val zxing = rememberLauncherForActivityResult(ScanContract()) { r -> r.contents?.let(onCode) }
    return { zxing.launch(BarcodeScan.product(beep, prompt)) }
}

/** F-Droid actualiza sus apps: aquí no hay nada que buscar. */
@Suppress("UNUSED_PARAMETER")
fun checkForUpdate(activity: Activity) = Unit
