package com.josyrus.openpos.device.hub

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.josyrus.openpos.OpenPosApp
import com.josyrus.openpos.R
import com.josyrus.openpos.data.hub.CustomerApi
import com.josyrus.openpos.data.hub.HubApi
import com.josyrus.openpos.data.hub.HubServer
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * Teléfono central: atiende a los teléfonos de meseros y cocina mientras esté encendido. Servicio en primer plano
 * (con aviso fijo) para que Android no lo cierre con la pantalla apagada; con cargador no entra en ahorro (Doze).
 */
class HubService : Service() {
    private var server: HubServer? = null
    private var menu: HubServer? = null // el menú web de los clientes
    private var wake: PowerManager.WakeLock? = null
    private var wifi: WifiManager.WifiLock? = null
    private var unannounce: (() -> Unit)? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, notification())
        if (server == null) {
            val c = (application as OpenPosApp).container
            val s = HubServer(c.hubIdentity.sslContext(), HubServer.PORT, handle = HubApi(c.hubStore, c.hubIdentity.key)::handle)
            try { s.start() } catch (e: Exception) { error = e.message ?: e.toString(); stopSelf(); return START_NOT_STICKY }
            server = s
            // Aparte del de meseros: un cliente lento no los frena. Si el puerto está ocupado, lo demás sigue funcionando.
            val m = HubServer(null, CustomerApi.PORT, CustomerApi.HEADERS, c.customerApi::handle)
            menu = m.takeIf { runCatching { it.start() }.isSuccess }
            unannounce = HubFinder.announce(this, c.hubIdentity.fingerprint, HubServer.PORT)
            wake = (getSystemService(POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "openpos:central").apply { acquire() }
            @Suppress("DEPRECATION") // el modo nuevo (LOW_LATENCY) no existe antes de Android 10
            wifi = (applicationContext.getSystemService(WIFI_SERVICE) as WifiManager)
                .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "openpos:central").apply { acquire() }
            running = true
            error = null
        }
        return START_STICKY
    }

    override fun onDestroy() {
        unannounce?.invoke()
        server?.stop()
        server = null
        menu?.stop()
        menu = null
        wake?.takeIf { it.isHeld }?.release()
        wifi?.takeIf { it.isHeld }?.release()
        running = false
        super.onDestroy()
    }

    private fun notification(): Notification {
        val channel = "central"
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(channel, getString(R.string.hub_title), NotificationManager.IMPORTANCE_LOW))
        return NotificationCompat.Builder(this, channel).setSmallIcon(R.drawable.ic_receipt).setOngoing(true)
            .setContentTitle(getString(R.string.hub_title)).setContentText(getString(R.string.hub_notification, address() ?: "-")).build()
    }

    companion object {
        var running by mutableStateOf(false)
            private set
        var error by mutableStateOf<String?>(null)
            private set

        fun start(context: Context) = ContextCompat.startForegroundService(context, Intent(context, HubService::class.java))
        fun stop(context: Context) = context.stopService(Intent(context, HubService::class.java))

        /** IP de este teléfono en el wifi (la que va en el QR); null sin red. */
        fun address(): String? = runCatching {
            NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback }
                .sortedByDescending { it.name.startsWith("wlan") } // wifi primero; también sirve como punto de acceso
                .flatMap { it.inetAddresses.toList() }.firstOrNull { it is Inet4Address && it.isSiteLocalAddress }?.hostAddress
        }.getOrNull()
    }
}
