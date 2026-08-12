package com.example.network

import android.content.Context
import android.net.wifi.WifiManager
import android.text.format.Formatter
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException

data class IncomingP2PPayload(
    val senderId: String,
    val senderName: String,
    val encryptedPayload: String,
    val timestamp: Long,
    val selfDestructSec: Int
)

class LocalP2PServer(private val context: Context) {
    private var serverSocket: ServerSocket? = null
    private var isRunning = false
    private val scope = CoroutineScope(Dispatchers.IO + Job())

    private val _incomingMessages = MutableSharedFlow<IncomingP2PPayload>()
    val incomingMessages: SharedFlow<IncomingP2PPayload> = _incomingMessages.asSharedFlow()

    fun startServer(port: Int = 8080, onStarted: (String) -> Unit) {
        if (isRunning) return
        isRunning = true

        scope.launch {
            try {
                serverSocket = ServerSocket(port)
                val ip = getLocalIpAddress()
                withContext(Dispatchers.Main) {
                    onStarted(ip)
                }

                while (isRunning) {
                    val clientSocket = serverSocket?.accept() ?: break
                    handleClientConnection(clientSocket)
                }
            } catch (e: Exception) {
                Log.e("LocalP2PServer", "Server socket closed/error: ${e.message}")
            }
        }
    }

    private fun handleClientConnection(socket: Socket) {
        scope.launch {
            try {
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                val rawJson = reader.readLine()
                if (!rawJson.isNullOrEmpty()) {
                    val json = JSONObject(rawJson)
                    val payload = IncomingP2PPayload(
                        senderId = json.optString("senderId", "unknown"),
                        senderName = json.optString("senderName", "Local Peer"),
                        encryptedPayload = json.optString("payload", ""),
                        timestamp = json.optLong("timestamp", System.currentTimeMillis()),
                        selfDestructSec = json.optInt("selfDestructSec", 0)
                    )
                    _incomingMessages.emit(payload)
                }
                socket.close()
            } catch (e: Exception) {
                Log.e("LocalP2PServer", "Error handling client: ${e.message}")
            }
        }
    }

    suspend fun sendP2PMessage(
        peerIp: String,
        peerPort: Int,
        senderId: String,
        senderName: String,
        encryptedPayload: String,
        selfDestructSec: Int
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val socket = Socket(peerIp, peerPort)
            val writer = PrintWriter(socket.getOutputStream(), true)

            val json = JSONObject().apply {
                put("type", "CHAT_MESSAGE")
                put("senderId", senderId)
                put("senderName", senderName)
                put("payload", encryptedPayload)
                put("timestamp", System.currentTimeMillis())
                put("selfDestructSec", selfDestructSec)
            }

            writer.println(json.toString())
            socket.close()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun stopServer() {
        isRunning = false
        try {
            serverSocket?.close()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun getLocalIpAddress(): String {
        try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val wifiInfo = wifiManager?.connectionInfo
            if (wifiInfo != null && wifiInfo.ipAddress != 0) {
                return Formatter.formatIpAddress(wifiInfo.ipAddress)
            }

            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val intf = interfaces.nextElement()
                val addrs = intf.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (!addr.isLoopbackAddress && addr.hostAddress.indexOf(':') < 0) {
                        return addr.hostAddress
                    }
                }
            }
        } catch (ex: SocketException) {
            ex.printStackTrace()
        }
        return "192.168.1.100"
    }
}
