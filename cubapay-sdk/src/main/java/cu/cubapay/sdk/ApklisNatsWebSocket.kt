package cu.cubapay.sdk

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONObject
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit

/**
 * NATS-over-WebSocket subscriber used by the UUID payment flow in the reference project.
 *
 * Cambios 1.0.2:
 * - Procesa tramos BINARIOS además de los de texto (el servidor NATS puede enviar INFO/MSG/PING en binario;
 *   antes se descartaban en silencio y el evento payment-license nunca llegaba).
 * - El parser trabaja en bytes: el tamaño del MSG de NATS es en bytes, no en caracteres.
 * - Reintentos sin límite con backoff (máx. 15 s) y [ensureConnected] para reconectar al volver a primer plano.
 */
internal class ApklisNatsWebSocket(
    private val context: Context,
    private val code: String,
    private val deviceId: String,
    private val onPayment: (String?) -> Unit,
    private val failureListener: (String) -> Unit
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(30, TimeUnit.SECONDS)
        .build()
    private val scheduler = Executors.newSingleThreadScheduledExecutor()
    @Volatile private var socket: WebSocket? = null
    @Volatile private var closed = false
    @Volatile private var opened = false
    @Volatile private var connecting = false
    @Volatile private var generation = 0
    @Volatile private var retries = 0
    @Volatile private var pingStarted = false
    private var buf = ByteArray(0)

    fun connect() = connectInternal()

    /** Reconecta ya (sin esperar backoff) si el canal no está abierto. Seguro de llamar varias veces. */
    fun ensureConnected() {
        if (closed || opened || connecting) return
        logDebug("Reconexión inmediata solicitada (la app volvió a primer plano)")
        retries = 0
        connectInternal()
    }

    private fun connectInternal() {
        if (closed || connecting) return
        connecting = true
        val gen = ++generation
        val request = Request.Builder().url("wss://pubsub.mprc.cu").build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (gen != generation) return
                synchronized(this@ApklisNatsWebSocket) { buf = ByteArray(0) }
                connecting = false
                opened = true
                retries = 0
                logDebug("WebSocket conectado al servidor pub/sub")
                webSocket.send("CONNECT {\"verbose\":false,\"pedantic\":false,\"tls_required\":false}\r\n")
                webSocket.send("SUB APKLIS_DEVICES.$code.$deviceId 1\r\n")
                logDebug("Suscripción NATS enviada para el dispositivo autenticado")
                if (!pingStarted) {
                    pingStarted = true
                    try {
                        scheduler.scheduleAtFixedRate({ if (!closed && opened) socket?.send("PING\r\n") }, 30, 30, TimeUnit.SECONDS)
                    } catch (_: RejectedExecutionException) { }
                }
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                if (gen != generation) return
                logDebug("Tramo de texto recibido (${text.length} caracteres)")
                consume(text.toByteArray(Charsets.UTF_8))
            }
            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                if (gen != generation) return
                logDebug("Tramo binario recibido (${bytes.size} bytes)")
                consume(bytes.toByteArray())
            }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { webSocket.close(code, reason) }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (gen != generation) return
                opened = false
                connecting = false
                logWarn("WebSocket cerrado: código $code")
                if (!closed) scheduleReconnect("Conexión pub/sub cerrada")
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (gen != generation) return
                opened = false
                connecting = false
                if (!closed) {
                    logWarn("Fallo en WebSocket de confirmación", t)
                    failureListener("Conexión de confirmación Apklis: ${t.localizedMessage ?: "fallo"}")
                    scheduleReconnect("Fallo WebSocket")
                }
            }
        })
    }

    private fun scheduleReconnect(reason: String) {
        if (closed) return
        retries++
        val delay = (1L shl (minOf(retries, 5) - 1)).coerceAtMost(15L)
        if (retries == 6) failureListener("Sin conexión de confirmación; se sigue reintentando. $reason")
        logWarn("Reintento de conexión NATS $retries en $delay s")
        try {
            scheduler.schedule({ if (!closed && !opened) connectInternal() }, delay, TimeUnit.SECONDS)
        } catch (_: RejectedExecutionException) { }
    }

    /** Parser NATS en bytes. El tamaño de MSG está en bytes UTF-8, no en caracteres. */
    @Synchronized
    private fun consume(chunk: ByteArray) {
        buf += chunk
        if (buf.size > 1_000_000) { buf = ByteArray(0); failureListener("Mensaje pub/sub excede el límite"); return }
        while (true) {
            val lineEnd = indexOfCrlf(buf)
            if (lineEnd < 0) return
            val line = String(buf, 0, lineEnd, Charsets.UTF_8)
            if (line.startsWith("MSG ")) {
                val parts = line.trim().split(Regex("\\s+"))
                val size = parts.lastOrNull()?.toIntOrNull()
                if (parts.size < 4 || size == null || size < 0) { drop(lineEnd + 2); continue }
                val start = lineEnd + 2
                val end = start + size
                if (buf.size < end + 2) return // el payload aún no llegó completo
                val payload = String(buf, start, size, Charsets.UTF_8)
                drop(end + 2)
                logDebug("MSG recibido ($size bytes)")
                handlePayload(payload)
            } else {
                drop(lineEnd + 2)
                val kind = line.substringBefore(' ').take(8)
                when {
                    line.startsWith("PING") -> socket?.send("PONG\r\n")
                    line.startsWith("-ERR") -> { logWarn("Servidor pub/sub devolvió -ERR"); failureListener("Apklis pub/sub rechazó el canal") }
                    else -> logDebug("Línea de control NATS: $kind") // INFO, +OK, PONG
                }
            }
        }
    }

    private fun drop(n: Int) { buf = if (n >= buf.size) ByteArray(0) else buf.copyOfRange(n, buf.size) }

    private fun indexOfCrlf(a: ByteArray): Int {
        var i = 0
        while (i < a.size - 1) { if (a[i] == '\r'.code.toByte() && a[i + 1] == '\n'.code.toByte()) return i; i++ }
        return -1
    }

    private fun handlePayload(payload: String) {
        try {
            val json = JSONObject(payload)
            val type = json.optString("type")
            if (type == "payment-license") {
                val message = json.optJSONObject("message")
                logDebug("Notificación payment-license recibida")
                onPayment(message?.optString("name")?.takeIf { it.isNotBlank() })
            } else {
                logDebug("Evento ignorado, type=$type")
            }
        } catch (e: Exception) {
            logDebug("Payload no JSON ignorado (${e.javaClass.simpleName}); contenido no se registra")
        }
    }

    private fun debugEnabled() = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    private fun logDebug(message: String) { if (debugEnabled()) Log.d("CubaPay", message) }
    private fun logWarn(message: String, error: Throwable? = null) { if (debugEnabled()) Log.w("CubaPay", message, error) }

    fun close() {
        closed = true
        opened = false
        connecting = false
        scheduler.shutdownNow()
        socket?.close(1000, "CubaPay payment finished")
        socket = null
        client.dispatcher.cancelAll()
        client.connectionPool.evictAll()
    }
}
