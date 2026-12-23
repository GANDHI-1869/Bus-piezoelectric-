package com.example.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

/**
 * Local WebSocket client (OkHttp) with automatic exponential-backoff reconnect.
 * Streams raw JSON telemetry frames from a Node.js/FastAPI local hotspot server.
 */
class WebSocketTelemetryClient(
    private val scope: CoroutineScope,
    private val onMessage: (String) -> Unit,
    private val onStateChange: (connected: Boolean, reconnecting: Boolean, detail: String) -> Unit
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(15, TimeUnit.SECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var activeUrl: String = ""
    private var manuallyClosed = true
    private var attempt = 0

    fun connect(url: String) {
        val trimmed = url.trim()
        if (!trimmed.startsWith("ws://") && !trimmed.startsWith("wss://")) {
            onStateChange(false, false, "URL must start with ws:// or wss://")
            return
        }
        disconnect(silent = true)
        manuallyClosed = false
        activeUrl = trimmed
        attempt = 0
        openSocket()
    }

    private fun openSocket() {
        if (manuallyClosed || activeUrl.isBlank()) return
        onStateChange(false, true, "Connecting to $activeUrl")
        val request = try {
            Request.Builder().url(activeUrl).build()
        } catch (e: Exception) {
            onStateChange(false, false, "Invalid WS URL: ${e.message}")
            return
        }

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                attempt = 0
                onStateChange(true, false, "Connected to $activeUrl")
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                onMessage(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (!manuallyClosed) {
                    scheduleReconnect("Connection closed ($code)")
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!manuallyClosed) {
                    scheduleReconnect(t.message ?: "Host unreachable")
                }
            }
        })
    }

    private fun scheduleReconnect(reason: String) {
        reconnectJob?.cancel()
        attempt++
        val delayMs = (1500L * (1 shl minOf(attempt, 4))).coerceAtMost(15000L)
        onStateChange(false, true, "$reason • Retry in ${delayMs / 1000}s")
        reconnectJob = scope.launch {
            delay(delayMs)
            if (isActive && !manuallyClosed) {
                openSocket()
            }
        }
    }

    fun disconnect(silent: Boolean = false) {
        manuallyClosed = true
        reconnectJob?.cancel()
        reconnectJob = null
        webSocket?.close(1000, "Client closed")
        webSocket = null
        if (!silent) {
            onStateChange(false, false, "WebSocket disconnected")
        }
    }
}
