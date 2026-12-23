package com.josyrus.openpos.store

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailabilityLight
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability
import com.josyrus.openpos.ui.common.appContainer
import com.josyrus.openpos.ui.scanner.BarcodeScan
import com.journeyapps.barcodescanner.ScanContract

/** Lo que cambia según la tienda de apps. Google Play: escáner y actualizaciones de Google (su gemelo libre está en src/fdroid). */

/**
 * Regresa la función que abre el escáner: el de Google (enfoca y acerca solo, y no necesita permiso de cámara). Sin servicios
 * de Google, o si aún no baja su módulo, se usa ZXing como en la versión de F-Droid.
 */
@Composable
fun rememberProductScanner(prompt: String, beep: Boolean, onCode: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val beeper = appContainer().beeper
    val zxing = rememberLauncherForActivityResult(ScanContract()) { r -> r.contents?.let(onCode) }
    fun fallback() = zxing.launch(BarcodeScan.product(beep, prompt))
    return scan@{
        if (GoogleApiAvailabilityLight.getInstance().isGooglePlayServicesAvailable(context) != ConnectionResult.SUCCESS) return@scan fallback()
        val scanner = GmsBarcodeScanning.getClient(context, GmsBarcodeScannerOptions.Builder().enableAutoZoom().build())
        ModuleInstall.getClient(context).areModulesAvailable(scanner).addOnSuccessListener { modules ->
            if (modules.areModulesAvailable()) scanner.startScan()
                .addOnSuccessListener { code -> code.rawValue?.let { if (beep) beeper.ok(); onCode(it) } }
                .addOnFailureListener { fallback() }
            else {
                ModuleInstall.getClient(context).installModules(ModuleInstallRequest.newBuilder().addApi(scanner).build()) // para la próxima
                fallback()
            }
        }.addOnFailureListener { fallback() }
    }
}

/** Si hay versión nueva en Google Play, ofrece bajarla mientras se sigue vendiendo; se instala al volver a abrir la app. */
fun checkForUpdate(activity: Activity) {
    val manager = AppUpdateManagerFactory.create(activity)
    manager.appUpdateInfo.addOnSuccessListener { info ->
        if (info.installStatus() == com.google.android.play.core.install.model.InstallStatus.DOWNLOADED) manager.completeUpdate()
        else if (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE && info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE))
            manager.startUpdateFlow(info, activity, AppUpdateOptions.defaultOptions(AppUpdateType.FLEXIBLE))
    } // sin Play Store o sin internet: no pasa nada
}
