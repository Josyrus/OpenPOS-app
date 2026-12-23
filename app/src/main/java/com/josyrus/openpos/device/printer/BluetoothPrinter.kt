package com.josyrus.openpos.device.printer

import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.R
import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import com.josyrus.openpos.domain.print.PrinterModels
import java.util.UUID

/** Impresora térmica Bluetooth "clásica" (perfil serie SPP), ya emparejada en Ajustes del teléfono. */
class BluetoothPrinter(private val context: Context, private val strings: AppStrings) {
    private val SPP = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    private val turn = Mutex() // una conexión a la vez: dos comandas juntas se estorban

    /** Android 12+ pide permiso para ver y usar dispositivos emparejados; antes basta el del manifiesto. */
    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Manifest.permission.BLUETOOTH_CONNECT else null

    fun hasPermission() =
        permission == null || ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /** Dispositivos emparejados, las impresoras primero. Vacío si no hay Bluetooth o falta el permiso. */
    @SuppressLint("MissingPermission")
    fun paired(): List<Device> {
        if (!hasPermission()) return emptyList()
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return emptyList()
        return runCatching {
            adapter.bondedDevices.map { Device(it.name ?: it.address, it.address, PrinterModels.isPrinterClass(it.bluetoothClass?.deviceClass ?: 0)) }
                .sortedByDescending { it.isPrinter }
        }.getOrDefault(emptyList())
    }

    /** null si imprimió; si no, el motivo para mostrar. Fuera del hilo de la UI: conectar tarda unos segundos. */
    @SuppressLint("MissingPermission")
    suspend fun print(address: String, bytes: ByteArray): String? = withContext(Dispatchers.IO) {
        if (address.isEmpty()) return@withContext strings(R.string.printer_none_chosen)
        if (!hasPermission()) return@withContext strings(R.string.printer_bluetooth_permission_is_missing)
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
            ?: return@withContext strings(R.string.printer_no_bluetooth)
        if (!adapter.isEnabled) return@withContext strings(R.string.printer_turn_on_bluetooth)
        turn.withLock { try {
            adapter.cancelDiscovery() // buscar dispositivos alenta la conexión
            val device = adapter.getRemoteDevice(address)
            val socket = try {
                device.createRfcommSocketToServiceRecord(SPP).also { it.connect() }
            } catch (e: Exception) {
                // Algunas (Phomemo) no anuncian el servicio serie: se entra directo al canal 1, como hace phomemo-tools.
                // shortcut: método oculto de Android por reflexión; si una versión futura lo bloquea, queda el error de abajo.
                (device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType).invoke(device, 1) as BluetoothSocket)
                    .also { it.connect() }
            }
            socket.use {
                it.outputStream.write(bytes)
                it.outputStream.flush()
                Thread.sleep(300) // algunas impresoras pierden el final si se cierra de inmediato
            }
            null
        } catch (e: Exception) {
            strings(R.string.printer_print_failed)
        } }
    }
}

/** Un dispositivo emparejado; [isPrinter]: se anuncia como impresora (clase Bluetooth estándar). */
data class Device(val name: String, val address: String, val isPrinter: Boolean)
