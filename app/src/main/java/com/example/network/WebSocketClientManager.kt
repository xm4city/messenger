package com.example.network

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

data class ServerMessage(
    val type: String,
    val senderId: String = "",
    val payload: String = "",
    val timestamp: Long = 0,
    val selfDestructSec: Int = 0,
    val msgId: String = "",
    val status: String = ""
)

class WebSocketClientManager {
    private var webSocket: WebSocket? = null
    @Volatile
    private var isConnected = false
    @Volatile
    private var shouldReconnect = true
    private var currentUserId: String = ""
    private var serverUrl: String = ""
    private val scope = CoroutineScope(Dispatchers.IO + Job())

    // Trust all certificates for Tailscale Funnel compatibility
    private val trustAllCerts = arrayOf<TrustManager>(object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {}
        override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
    })

    private val sslContext = SSLContext.getInstance("TLS").apply {
        init(null, trustAllCerts, SecureRandom())
    }

    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .writeTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(15, TimeUnit.SECONDS)
        .sslSocketFactory(sslContext.socketFactory, trustAllCerts[0] as X509TrustManager)
        .hostnameVerifier { _, _ -> true }
        .build()

    private val _incomingMessages = MutableSharedFlow<ServerMessage>()
    val incomingMessages: SharedFlow<ServerMessage> = _incomingMessages.asSharedFlow()

    private val _connectionState = MutableSharedFlow<Boolean>()
    val connectionState: SharedFlow<Boolean> = _connectionState.asSharedFlow()

    fun connect(userId: String, url: String) {
        currentUserId = userId
        serverUrl = url
        shouldReconnect = true
        doConnect()
    }

    private fun doConnect() {
        if (isConnected) return

        val wsUrl = serverUrl.replace("http://", "ws://").replace("https://", "wss://")
        val request = Request.Builder()
            .url(wsUrl)
            .header("Connection", "Upgrade")
            .header("Upgrade", "websocket")
            .build()

        Log.d("WebSocketClient", "Connecting to $wsUrl ...")

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.d("WebSocketClient", "Connected to $wsUrl")
                Log.d("WebSocketClient", "Protocol: ${response.protocol}")
                isConnected = true
                scope.launch { _connectionState.emit(true) }

                val registerPacket = JSONObject().apply {
                    put("type", "REGISTER")
                    put("senderId", currentUserId)
                    put("deviceId", UUID.randomUUID().toString())
                }
                webSocket.send(registerPacket.toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val json = JSONObject(text)
                    val type = json.optString("type", "")

                    when (type) {
                        "INCOMING_MESSAGE" -> {
                            val msg = ServerMessage(
                                type = type,
                                senderId = json.optString("senderId", ""),
                                payload = json.optString("payload", ""),
                                timestamp = json.optLong("timestamp", System.currentTimeMillis()),
                                selfDestructSec = json.optInt("selfDestructSec", 0),
                                msgId = json.optString("msgId", "")
                            )
                            scope.launch { _incomingMessages.emit(msg) }
                        }
                        "ACK" -> Log.d("WebSocketClient", "ACK: ${json.optString("status")}")
                        "STATUS" -> {
                            val status = json.optString("status", "")
                            val msgId = json.optString("messageId", "")
                            Log.d("WebSocketClient", "Status: $status for $msgId")
                            if (status == "DELIVERED" || status == "READ") {
                                val receipt = ServerMessage(
                                    type = if (status == "READ") "READ_RECEIPT" else "DELIVERED_RECEIPT",
                                    msgId = msgId,
                                    status = status
                                )
                                scope.launch { _incomingMessages.emit(receipt) }
                            }
                        }
                        "PONG" -> Log.d("WebSocketClient", "Pong")
                        "WELCOME" -> Log.d("WebSocketClient", "Welcome: ${json.optString("message")}")
                        "READ_RECEIPT", "DELIVERED_RECEIPT" -> {
                            val receipt = ServerMessage(
                                type = type,
                                senderId = json.optString("senderId", ""),
                                msgId = json.optString("msgId", ""),
                                status = json.optString("status", "")
                            )
                            scope.launch { _incomingMessages.emit(receipt) }
                        }
                        "FORCE_DISCONNECT" -> {
                            Log.w("WebSocketClient", "Force disconnected")
                            shouldReconnect = false
                            disconnect()
                        }
                        "SERVER_SHUTDOWN" -> {
                            Log.w("WebSocketClient", "Server shutting down")
                            shouldReconnect = false
                            disconnect()
                        }
                    }
                } catch (e: Exception) {
                    Log.e("WebSocketClient", "Parse error: ${e.message}")
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                Log.d("WebSocketClient", "Closing: $code $reason")
                webSocket.close(1000, null)
                handleDisconnect()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                Log.d("WebSocketClient", "Closed: $code $reason")
                handleDisconnect()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.e("WebSocketClient", "Failed: ${t.javaClass.simpleName}: ${t.message}")
                if (response != null) {
                    Log.e("WebSocketClient", "Response code: ${response.code}, message: ${response.message}")
                    response.headers.forEach { (k, v) -> Log.e("WebSocketClient", "Header: $k=$v") }
                }
                handleDisconnect()
            }
        })
    }

    private fun handleDisconnect() {
        val wasConnected = isConnected
        isConnected = false
        webSocket = null
        scope.launch { _connectionState.emit(false) }

        // Auto-reconnect
        if (shouldReconnect && wasConnected) {
            Log.d("WebSocketClient", "Reconnecting in 3 seconds...")
            scope.launch {
                delay(3000)
                doConnect()
            }
        }
    }

    fun sendMessage(
        recipientId: String,
        encryptedPayload: String,
        selfDestructSec: Int = 0,
        msgId: String = UUID.randomUUID().toString(),
        msgType: String = "CHAT_MESSAGE"
    ): Boolean {
        if (!isConnected || webSocket == null) return false

        val packet = JSONObject().apply {
            put("type", msgType)
            put("senderId", currentUserId)
            put("recipientId", recipientId)
            put("payload", encryptedPayload)
            put("selfDestructSec", selfDestructSec)
            put("msgId", msgId)
            put("timestamp", System.currentTimeMillis())
        }

        return try {
            webSocket?.send(packet.toString()) ?: false
        } catch (e: Exception) {
            Log.e("WebSocketClient", "Send error: ${e.message}")
            false
        }
    }

    fun sendPing() {
        if (!isConnected || webSocket == null) return
        try {
            val packet = JSONObject().apply {
                put("type", "PING")
                put("senderId", currentUserId)
                put("timestamp", System.currentTimeMillis())
            }
            webSocket?.send(packet.toString())
        } catch (e: Exception) {
            Log.e("WebSocketClient", "Ping error: ${e.message}")
        }
    }

    fun disconnect() {
        shouldReconnect = false
        isConnected = false
        try {
            webSocket?.close(1000, "Client disconnect")
        } catch (e: Exception) {
            Log.e("WebSocketClient", "Disconnect error: ${e.message}")
        }
        webSocket = null
        scope.launch { _connectionState.emit(false) }
    }

    fun isClientConnected(): Boolean = isConnected
}
