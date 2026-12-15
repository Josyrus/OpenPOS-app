package com.example.escanerpos.ui.camera

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File

/**
 * Abre la app de cámara (pidiendo el permiso si falta) y deja la foto en la carpeta temporal "fotos/[fileName]".
 * Regresa la función que la abre. [onResult]: si se guardó la foto y dónde; [onDenied]: sin permiso de cámara.
 */
@Composable
fun rememberCameraCapture(fileName: String, onResult: (saved: Boolean, file: File) -> Unit, onDenied: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val file = remember { File(context.cacheDir, "fotos/$fileName").apply { parentFile?.mkdirs() } }
    val uri = remember { FileProvider.getUriForFile(context, "${context.packageName}.fotos", file) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved -> onResult(saved, file) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) camera.launch(uri) else onDenied()
    }
    return {
        // ZXing declara CAMERA: sin el permiso concedido, Android no deja abrir la app de cámara.
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) camera.launch(uri)
        else permission.launch(Manifest.permission.CAMERA)
    }
}
