package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.database.CypherDatabase
import com.example.data.local.entity.ChatEntity
import com.example.data.local.entity.MessageEntity
import com.example.data.repository.ChatRepository
import com.example.network.LocalP2PServer
import com.example.network.WebSocketClientManager
import com.example.security.CryptoEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("cypher_prefs", Context.MODE_PRIVATE)
    private val database = CypherDatabase.getDatabase(application)
    val repository = ChatRepository(
        messageDao = database.messageDao(),
        chatDao = database.chatDao(),
        contactDao = database.contactDao()
    )

    val p2pServer = LocalP2PServer(application)
    private val wsClient = WebSocketClientManager()

    // Security Pin Lock State
    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _userPin = MutableStateFlow(prefs.getString("user_pin", "1234") ?: "1234")
    val userPin: StateFlow<String> = _userPin.asStateFlow()

    // User Dedicated Unique Code - persisted with commit() to ensure instant save
    private val _myUserCode = MutableStateFlow(loadOrCreateUserCode())
    val myUserCode: StateFlow<String> = _myUserCode.asStateFlow()

    private fun loadOrCreateUserCode(): String {
        val saved = prefs.getString("my_user_code", null)
        if (!saved.isNullOrBlank()) return saved
        val code = "CYPHER-${(1000..9999).random()}-${('A'..'Z').random()}"
        prefs.edit().putString("my_user_code", code).commit()
        return code
    }

    // Local P2P Server Status
    private val _p2pIpAddress = MutableStateFlow("192.168.1.105")
    val p2pIpAddress: StateFlow<String> = _p2pIpAddress.asStateFlow()

    // Central Server Connection
    private val _centralServerUrl = MutableStateFlow("https://ehsan.tail006d62.ts.net")
    val centralServerUrl: StateFlow<String> = _centralServerUrl.asStateFlow()

    private val _isConnectedToServer = MutableStateFlow(false)
    val isConnectedToServer: StateFlow<Boolean> = _isConnectedToServer.asStateFlow()

    private val _isServerRunning = MutableStateFlow(false)
    val isServerRunning: StateFlow<Boolean> = _isServerRunning.asStateFlow()

    // Selected Active Chat ID
    private val _selectedChatId = MutableStateFlow<String?>(null)
    val selectedChatId: StateFlow<String?> = _selectedChatId.asStateFlow()

    private val _currentChatMessages = MutableStateFlow<List<MessageEntity>>(emptyList())
    val currentChatMessages: StateFlow<List<MessageEntity>> = _currentChatMessages.asStateFlow()

    val allChats: StateFlow<List<ChatEntity>> = repository.allChats
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Self-Destruct timer
    private val _selectedSelfDestructSec = MutableStateFlow(0)
    val selectedSelfDestructSec: StateFlow<Int> = _selectedSelfDestructSec.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    init {
        // Clear demo chats
        viewModelScope.launch(Dispatchers.IO) {
            allChats.collectLatest { chats ->
                val defaultChats = chats.filter {
                    it.peerName.contains("رضا") ||
                    it.peerName.contains("سایبر امن") ||
                    it.peerName.contains("Alice") ||
                    it.peerName.contains("Local Mesh")
                }
                if (defaultChats.isNotEmpty()) {
                    defaultChats.forEach { chat ->
                        repository.deleteChat(chat.chatId)
                    }
                }
            }
        }

        // Start P2P server (local network fallback)
        startP2PServer()

        // Connect to central WebSocket server
        connectToCentralServer()

        // Listen for incoming WebSocket messages
        viewModelScope.launch(Dispatchers.IO) {
            wsClient.incomingMessages.collect { msg ->
                when (msg.type) {
                    "INCOMING_MESSAGE" -> {
                        val decryptedText = CryptoEngine.decryptMessage(msg.payload)
                        val senderName = msg.senderId

                        // Ensure chat exists for this sender
                        val existingChat = database.chatDao().getChatById(msg.senderId)
                        if (existingChat == null) {
                            val newChat = ChatEntity(
                                chatId = msg.senderId,
                                peerName = senderName,
                                peerIp = msg.senderId,
                                publicKeyFingerprint = CryptoEngine.getFingerprint(msg.senderId),
                                lastMessage = decryptedText,
                                lastTimestamp = msg.timestamp,
                                unreadCount = 1
                            )
                            database.chatDao().insertOrUpdateChat(newChat)
                        } else {
                            database.chatDao().updateLastMessage(msg.senderId, decryptedText, msg.timestamp)
                        }

                        repository.receiveIncomingMessage(
                            senderId = msg.senderId,
                            senderName = senderName,
                            encryptedPayload = msg.payload,
                            selfDestructSec = msg.selfDestructSec,
                            senderTimestamp = msg.timestamp
                        )

                        // Send READ receipt back to sender
                        wsClient.sendMessage(
                            recipientId = msg.senderId,
                            encryptedPayload = "",
                            selfDestructSec = 0,
                            msgId = msg.msgId,
                            msgType = "READ_RECEIPT"
                        )

                        showToast("پیام جدید از $senderName دریافت شد")
                    }
                    "READ_RECEIPT" -> {
                        // Mark message as read
                        repository.markMessageAsDelivered(msg.msgId, "READ")
                        showToast("پیام خوانده شد")
                    }
                    "DELIVERED_RECEIPT" -> {
                        repository.markMessageAsDelivered(msg.msgId, "DELIVERED")
                    }
                }
            }
        }

        // Listen for connection state changes
        viewModelScope.launch(Dispatchers.IO) {
            wsClient.connectionState.collect { connected ->
                _isConnectedToServer.value = connected
                if (connected) {
                    showToast("به سرور مرکزی متصل شد")
                }
            }
        }

        // Periodically purge expired self-destruct messages
        viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                delay(5000)
                repository.purgeExpiredMessages()
            }
        }

        // Keepalive: send PING every 10 seconds to prevent Tailscale Funnel timeout
        viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                delay(10000)
                if (_isConnectedToServer.value) {
                    wsClient.sendPing()
                }
            }
        }
    }

    fun connectToCentralServer() {
        val url = _centralServerUrl.value
        wsClient.connect(_myUserCode.value, url)
    }

    fun disconnectFromServer() {
        wsClient.disconnect()
    }

    fun updateCentralServerUrl(newUrl: String) {
        if (newUrl.isNotBlank()) {
            _centralServerUrl.value = newUrl
            wsClient.disconnect()
            viewModelScope.launch {
                delay(500)
                connectToCentralServer()
            }
            showToast("آدرس سرور به‌روزرسانی شد: $newUrl")
        }
    }

    fun startP2PServer() {
        p2pServer.startServer(8080) { ip ->
            _p2pIpAddress.value = ip
            _isServerRunning.value = true
        }

        viewModelScope.launch(Dispatchers.IO) {
            p2pServer.incomingMessages.collect { incoming ->
                repository.receiveIncomingMessage(
                    senderId = incoming.senderId,
                    senderName = incoming.senderName,
                    encryptedPayload = incoming.encryptedPayload,
                    selfDestructSec = incoming.selfDestructSec
                )
                showToast("پیام محلی جدید از ${incoming.senderName} دریافت شد")
            }
        }
    }

    fun selectChat(chatId: String?) {
        _selectedChatId.value = chatId
        if (chatId != null) {
            viewModelScope.launch {
                repository.getMessagesForChat(chatId).collect { msgs ->
                    _currentChatMessages.value = msgs
                }
            }
        } else {
            _currentChatMessages.value = emptyList()
        }
    }

    fun sendMessage(
        plainText: String,
        mediaType: String = "TEXT",
        mediaUri: String? = null
    ) {
        val chatId = _selectedChatId.value ?: return
        if (plainText.isBlank() && mediaUri == null) return

        viewModelScope.launch(Dispatchers.IO) {
            val selfDestruct = _selectedSelfDestructSec.value
            val serverMsgId = UUID.randomUUID().toString()

            // Save message locally with SENDING status
            val localMsgId = repository.sendMessageWithId(
                chatId, plainText, selfDestruct, mediaType, mediaUri, serverMsgId, "SENDING"
            )

            val chats = allChats.value
            val targetChat = chats.find { it.chatId == chatId }

            if (targetChat != null) {
                val encrypted = CryptoEngine.encryptMessage(plainText)

                // peerIp stores the recipient's userId for central server routing
                val recipientUserId = targetChat.peerIp

                // Try WebSocket first
                if (_isConnectedToServer.value && recipientUserId.isNotBlank()) {
                    val sent = wsClient.sendMessage(
                        recipientId = recipientUserId,
                        encryptedPayload = encrypted,
                        selfDestructSec = selfDestruct,
                        msgId = serverMsgId
                    )
                    if (sent) {
                        // Mark as SENT (one tick)
                        repository.updateMessageStatus(serverMsgId, "SENT")
                        return@launch
                    }
                }

                // Fallback to P2P direct
                if (targetChat.peerIp.isNotBlank() && targetChat.peerPort > 0) {
                    p2pServer.sendP2PMessage(
                        peerIp = targetChat.peerIp,
                        peerPort = targetChat.peerPort,
                        senderId = _myUserCode.value,
                        senderName = "من",
                        encryptedPayload = encrypted,
                        selfDestructSec = selfDestruct
                    )
                    repository.updateMessageStatus(serverMsgId, "SENT")
                }
            }
        }
    }

    fun createNewPeerChat(name: String, recipientUserId: String) {
        if (name.isBlank() || recipientUserId.isBlank()) {
            showToast("نام و کد مخاطب را وارد کنید")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val newChatId = repository.createNewChatWithUserId(name, recipientUserId)
            selectChat(newChatId)
            showToast("چت جدید با $name ایجاد شد")
        }
    }

    fun setSelfDestructTimer(seconds: Int) {
        _selectedSelfDestructSec.value = seconds
        val label = when (seconds) {
            10 -> "۱۰ ثانیه"
            60 -> "۱ دقیقه"
            3600 -> "۱ ساعت"
            else -> "غیرفعال"
        }
        showToast("تایمر تخریب: $label")
    }

    fun triggerPanicWipe() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.panicEmergencyDataWipe()
            _selectedChatId.value = null
            _currentChatMessages.value = emptyList()
            showToast("تمام اطلاعات پاکسازی شد!")
        }
    }

    fun updateLaptopServerUrl(newUrl: String) {
        if (newUrl.isNotBlank()) {
            _centralServerUrl.value = newUrl
            showToast("آدرس سرور به‌روزرسانی شد: $newUrl")
        }
    }

    fun setPinCode(newPin: String) {
        _userPin.value = newPin
        prefs.edit().putString("user_pin", newPin).commit()
        showToast("رمز عبور به‌روزرسانی شد")
    }

    fun toggleLock(locked: Boolean) {
        _isLocked.value = locked
    }

    fun verifyPin(pinInput: String): Boolean {
        return if (pinInput == _userPin.value) {
            _isLocked.value = false
            true
        } else {
            false
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    private fun showToast(msg: String) {
        _toastMessage.value = msg
    }
}
