package com.josyrus.openpos.device.hub

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.SystemClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet4Address

/**
 * El teléfono central se anuncia en el wifi (mDNS/NSD de Android) con parte de su huella en el nombre; si le cambió
 * la IP, los otros teléfonos lo vuelven a encontrar. Es seguro: la conexión sigue fijada a la huella completa.
 */
object HubFinder {
    const val TYPE = "_openpos._tcp."
    fun serviceName(fingerprint: String) = "OpenPOS-" + fingerprint.take(16)

    private val mutex = Mutex()
    private var lastTry = 0L

    /** Anuncia este teléfono central; devuelve con qué quitar el anuncio. */
    fun announce(context: Context, fingerprint: String, port: Int): () -> Unit {
        val nsd = context.getSystemService(NsdManager::class.java)
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {}
            override fun onRegistrationFailed(info: NsdServiceInfo, code: Int) {} // sin anuncio: queda la IP del QR
            override fun onServiceUnregistered(info: NsdServiceInfo) {}
            override fun onUnregistrationFailed(info: NsdServiceInfo, code: Int) {}
        }
        val info = NsdServiceInfo().apply { serviceName = serviceName(fingerprint); serviceType = TYPE; setPort(port) }
        runCatching { nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener) }
        return { runCatching { nsd.unregisterService(listener) } }
    }

    /** IP y puerto del teléfono central con esa huella, o null si no aparece en unos segundos. */
    suspend fun find(context: Context, fingerprint: String): Pair<String, Int>? = mutex.withLock {
        // el cocinero consulta cada segundo: con el central apagado no se busca sin parar
        if (SystemClock.elapsedRealtime() - lastTry < 15_000) return null
        lastTry = SystemClock.elapsedRealtime()
        val nsd = context.getSystemService(NsdManager::class.java)
        val found = CompletableDeferred<Pair<String, Int>?>()
        val discovery = object : NsdManager.DiscoveryListener {
            override fun onServiceFound(info: NsdServiceInfo) {
                if (!info.serviceName.startsWith(serviceName(fingerprint))) return
                @Suppress("DEPRECATION") // la API nueva (registerServiceInfoCallback) es de Android 14+
                nsd.resolveService(info, object : NsdManager.ResolveListener {
                    override fun onServiceResolved(r: NsdServiceInfo) {
                        @Suppress("DEPRECATION") val host = r.host
                        if (host is Inet4Address) found.complete(host.hostAddress!! to r.port)
                    }
                    override fun onResolveFailed(r: NsdServiceInfo, code: Int) {}
                })
            }
            override fun onStartDiscoveryFailed(type: String, code: Int) { found.complete(null) }
            override fun onStopDiscoveryFailed(type: String, code: Int) {}
            override fun onDiscoveryStarted(type: String) {}
            override fun onDiscoveryStopped(type: String) {}
            override fun onServiceLost(info: NsdServiceInfo) {}
        }
        nsd.discoverServices(TYPE, NsdManager.PROTOCOL_DNS_SD, discovery)
        try { withTimeoutOrNull(6000) { found.await() } } finally { runCatching { nsd.stopServiceDiscovery(discovery) } }
    }
}
