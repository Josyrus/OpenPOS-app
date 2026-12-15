package com.example.escanerpos.local

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/** Impresora térmica Bluetooth "clásica" (perfil serie SPP), ya emparejada en Ajustes del teléfono. */
object Printer {
    private val SPP = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    /** Android 12+ pide permiso para ver y usar dispositivos emparejados; antes basta el del manifiesto. */
    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Manifest.permission.BLUETOOTH_CONNECT else null

    fun hasPermission(context: Context) =
        permission == null || ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /** Dispositivos emparejados: nombre → dirección. Vacío si no hay Bluetooth o falta el permiso. */
    @SuppressLint("MissingPermission")
    fun paired(context: Context): List<Pair<String, String>> {
        if (!hasPermission(context)) return emptyList()
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return emptyList()
        return runCatching { adapter.bondedDevices.map { (it.name ?: it.address) to it.address } }.getOrDefault(emptyList())
    }

    /** null si imprimió; si no, el motivo para mostrar. Fuera del hilo de la UI: conectar tarda unos segundos. */
    @SuppressLint("MissingPermission")
    suspend fun print(context: Context, address: String, bytes: ByteArray): String? = withContext(Dispatchers.IO) {
        if (address.isEmpty()) return@withContext "No hay impresora elegida: Configuración → Impresora"
        if (!hasPermission(context)) return@withContext "Falta el permiso de Bluetooth"
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
            ?: return@withContext "Este teléfono no tiene Bluetooth"
        if (!adapter.isEnabled) return@withContext "Enciende el Bluetooth"
        try {
            adapter.cancelDiscovery() // buscar dispositivos alenta la conexión
            adapter.getRemoteDevice(address).createRfcommSocketToServiceRecord(SPP).use { socket ->
                socket.connect()
                socket.outputStream.write(bytes)
                socket.outputStream.flush()
                Thread.sleep(300) // algunas impresoras pierden el final si se cierra de inmediato
            }
            null
        } catch (e: Exception) {
            "No se pudo imprimir: ¿la impresora está encendida y cerca?"
        }
    }
}
