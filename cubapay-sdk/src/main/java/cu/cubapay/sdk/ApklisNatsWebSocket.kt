package cu.cubapay.sdk

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** NATS-over-WebSocket subscriber used by the UUID payment flow in the reference project. */
internal class ApklisNatsWebSocket(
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
    @Volatile private var retries = 0
    @Volatile private var pingStarted = false
    private val protocolBuffer = StringBuilder()

    fun connect() = connectInternal()

    private fun connectInternal() {
        if (closed) return
        val request = Request.Builder().url("wss://pubsub.mprc.cu").build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                protocolBuffer.setLength(0)
                opened = true
                retries = 0
                webSocket.send("CONNECT {\"verbose\":false,\"pedantic\":false,\"tls_required\":false}\r\n")
                webSocket.send("SUB APKLIS_DEVICES.$code.$deviceId 1\r\n")
                if (!pingStarted) {
                    pingStarted = true
                    scheduler.scheduleAtFixedRate({ if (!closed && opened) socket?.send("PING\r\n") }, 30, 30, TimeUnit.SECONDS)
                }
            }
            override fun onMessage(webSocket: WebSocket, text: String) { consume(text) }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { webSocket.close(code, reason) }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                opened = false
                if (!closed) scheduleReconnect("Conexión pub/sub cerrada")
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                opened = false
                if (!closed) {
                    failureListener("Conexión de confirmación Apklis: ${t.localizedMessage ?: "fallo"}")
                    scheduleReconnect("Fallo WebSocket")
                }
            }
        })
    }

    private fun scheduleReconnect(reason: String) {
        if (closed) return
        if (retries >= 5) { failureListener("No se pudo reconectar al canal de confirmación. $reason"); return }
        retries++
        val delay = (1L shl (retries - 1)).coerceAtMost(16L)
        scheduler.schedule({ if (!closed && !opened) connectInternal() }, delay, TimeUnit.SECONDS)
    }

    private fun consume(frame: String) {
        protocolBuffer.append(frame)
        if (protocolBuffer.length > 1_000_000) { protocolBuffer.setLength(0); failureListener("Mensaje pub/sub excede el límite"); return }
        while (true) {
            val full = protocolBuffer.toString()
            val msgIndex = full.indexOf("MSG ")
            if (msgIndex >= 0) {
                if (msgIndex > 0) protocolBuffer.delete(0, msgIndex)
                val headerEnd = protocolBuffer.indexOf("\r\n")
                if (headerEnd < 0) return
                val header = protocolBuffer.substring(0, headerEnd).trim().split(Regex("\\s+"))
                if (header.size < 4) { protocolBuffer.delete(0, headerEnd + 2); continue }
                val parsedSize = header.last().toIntOrNull()
                if (parsedSize == null || parsedSize < 0) { protocolBuffer.delete(0, headerEnd + 2); continue }
                val payloadStart = headerEnd + 2
                val payloadEnd = payloadStart + parsedSize
                if (protocolBuffer.length < payloadEnd + 2) return
                val payload = protocolBuffer.substring(payloadStart, payloadEnd)
                protocolBuffer.delete(0, payloadEnd + 2)
                handlePayload(payload)
                continue
            }
            val lineEnd = protocolBuffer.indexOf("\r\n")
            if (lineEnd < 0) return
            val line = protocolBuffer.substring(0, lineEnd)
            protocolBuffer.delete(0, lineEnd + 2)
            when {
                line.startsWith("PING") -> socket?.send("PONG\r\n")
                line.startsWith("-ERR") -> failureListener("Apklis pub/sub rechazó el canal")
                else -> Unit // INFO, +OK and PONG are control lines.
            }
        }
    }

    private fun handlePayload(payload: String) {
        try {
            val json = JSONObject(payload)
            if (json.optString("type") == "payment-license") {
                val message = json.optJSONObject("message")
                onPayment(message?.optString("name")?.takeIf { it.isNotBlank() })
            }
        } catch (_: Exception) {
            // Ignore unrelated payloads. Do not log contents that could contain private data.
        }
    }

    fun close() {
        closed = true
        opened = false
        scheduler.shutdownNow()
        socket?.close(1000, "CubaPay payment finished")
        socket = null
        client.dispatcher.cancelAll()
        client.connectionPool.evictAll()
    }
}
