package com.josyrus.openpos.data.hub

import java.io.BufferedInputStream
import java.io.InputStream
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.URLDecoder
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext

/** Respuesta del teléfono central: igual que ScannerServer::Reply del POS. [msg]: cabecera X-Msg (avisos con clave). */
class HubReply(val status: Int, val body: String, val json: Boolean = false, val msg: String? = null,
               val bytes: ByteArray? = null, val type: String? = null) // archivo o foto: va en vez de [body]

/**
 * Servidor mínimo del teléfono central (HTTP/1.1, una petición por conexión, como el POS). [ssl] null = HTTP sin cifrar, solo
 * para el menú de clientes: su navegador no conoce nuestro certificado. [headers]: cabeceras fijas de cada respuesta.
 * [handle] recibe método, ruta, parámetros ya decodificados y cuerpo.
 */
class HubServer(private val ssl: SSLContext?, val port: Int, private val headers: String = "",
                private val handle: (String, String, Map<String, String>, String) -> HubReply) {
    private var server: ServerSocket? = null
    private val pool = ThreadPoolExecutor(4, 4, 0, TimeUnit.SECONDS, LinkedBlockingQueue(64)) // pocos teléfonos; un lento no frena a los demás
    private val timer = Executors.newSingleThreadScheduledExecutor()

    fun start() {
        val s = ssl?.serverSocketFactory?.createServerSocket(port) ?: ServerSocket(port)
        server = s
        Thread({
            while (!s.isClosed) {
                val client = try { s.accept() } catch (e: SocketException) { break }
                try { pool.execute { serve(client) } } catch (e: RejectedExecutionException) { runCatching { client.close() } } // demasiados a la vez
            }
        }, "openpos-central").apply { isDaemon = true }.start()
    }

    fun stop() {
        server?.close()
        pool.shutdownNow()
        timer.shutdownNow()
    }

    private fun serve(socket: Socket) = socket.use {
        it.soTimeout = 10_000
        // soTimeout cuenta por lectura: quien manda un byte cada rato ocuparía el hilo para siempre.
        val slow = timer.schedule({ runCatching { it.close() } }, REQUEST_SECONDS, TimeUnit.SECONDS)
        val reply = try {
            val input = BufferedInputStream(it.getInputStream())
            val request = readLine(input) ?: return@use
            val headers = generateSequence { readLine(input)?.takeIf { l -> l.isNotEmpty() } }
                .onEachIndexed { i, _ -> check(i < 100) { "demasiadas cabeceras" } } // si no, llenan la memoria
                .associate { l -> l.substringBefore(':').trim().lowercase() to l.substringAfter(':').trim() }
            val length = headers["content-length"]?.toIntOrNull() ?: 0
            if (length !in 0..MAX_BODY) HubApi.message(413, "REQUEST_TOO_LARGE", "Lo enviado es demasiado grande")
            else {
                val body = ByteArray(length).also { b -> var read = 0; while (read < length) { val n = input.read(b, read, length - read); if (n < 0) break; read += n } }
                slow.cancel(false) // ya llegó completa
                val (method, target) = request.split(' ').let { p -> p.getOrElse(0) { "" } to p.getOrElse(1) { "/" } }
                handle(method, target.substringBefore('?'), query(target.substringAfter('?', "")), String(body, Charsets.UTF_8))
            }
        } catch (e: Exception) {
            return@use // conexión cortada o TLS fallido (p. ej. un teléfono con la huella de otro equipo)
        } finally {
            slow.cancel(false)
        }
        val bytes = reply.bytes ?: reply.body.toByteArray(Charsets.UTF_8)
        val head = buildString {
            append("HTTP/1.1 ${reply.status} ${REASONS[reply.status] ?: "Error"}\r\n")
            append("Content-Type: ${reply.type ?: if (reply.json) "application/json" else "text/plain; charset=utf-8"}\r\n").append(headers)
            reply.msg?.let { m -> append("X-Msg: $m\r\n") }
            append("Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n")
        }
        runCatching { it.getOutputStream().apply { write(head.toByteArray(Charsets.UTF_8) + bytes); flush() } }
    }

    companion object {
        const val PORT = 8443
        private const val REQUEST_SECONDS = 15L
        private const val MAX_BODY = 64 * 1024 // un pedido de 50 líneas cabe de sobra
        private val REASONS = mapOf(200 to "OK", 400 to "Bad Request", 401 to "Unauthorized", 403 to "Forbidden", 404 to "Not Found",
            405 to "Method Not Allowed", 409 to "Conflict", 413 to "Payload Too Large", 429 to "Too Many Requests", 500 to "Internal Server Error")

        /** "a=1&b=x%20y" → mapa; el teléfono manda los espacios como %20 y el formulario de login como "+". */
        fun query(raw: String): Map<String, String> = raw.split('&').filter { it.isNotEmpty() }.associate {
            URLDecoder.decode(it.substringBefore('='), "UTF-8") to URLDecoder.decode(it.substringAfter('=', ""), "UTF-8")
        }

        private fun readLine(input: InputStream): String? {
            val sb = StringBuilder()
            while (true) {
                val c = input.read()
                if (c < 0) return if (sb.isEmpty()) null else sb.toString()
                if (c == '\n'.code) return sb.toString().trimEnd('\r')
                if (sb.length > 8192) throw IllegalStateException("línea muy larga")
                sb.append(c.toChar())
            }
        }
    }
}
