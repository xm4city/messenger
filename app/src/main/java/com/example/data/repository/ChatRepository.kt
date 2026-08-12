package com.example.data.repository

import com.example.data.local.dao.ChatDao
import com.example.data.local.dao.ContactDao
import com.example.data.local.dao.MessageDao
import com.example.data.local.entity.ChatEntity
import com.example.data.local.entity.ContactEntity
import com.example.data.local.entity.MessageEntity
import com.example.security.CryptoEngine
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class ChatRepository(
    private val messageDao: MessageDao,
    private val chatDao: ChatDao,
    private val contactDao: ContactDao
) {
    val allChats: Flow<List<ChatEntity>> = chatDao.getAllChats()
    val allContacts: Flow<List<ContactEntity>> = contactDao.getAllContacts()

    fun getMessagesForChat(chatId: String): Flow<List<MessageEntity>> {
        return messageDao.getMessagesForChat(chatId)
    }

    suspend fun sendMessageWithId(
        chatId: String,
        plainText: String,
        selfDestructSec: Int = 0,
        mediaType: String = "TEXT",
        mediaUri: String? = null,
        serverMsgId: String,
        initialStatus: String = "SENDING"
    ): Long {
        val encryptedPayload = CryptoEngine.encryptMessage(plainText)
        val now = System.currentTimeMillis()
        val expiryTime = if (selfDestructSec > 0) now + (selfDestructSec * 1000L) else 0L

        val message = MessageEntity(
            chatId = chatId,
            senderId = "me_local",
            senderName = "من",
            encryptedContent = encryptedPayload,
            decryptedText = plainText,
            timestamp = now,
            isMe = true,
            isEncrypted = true,
            status = initialStatus,
            selfDestructSeconds = selfDestructSec,
            expiryTimestamp = expiryTime,
            mediaType = mediaType,
            mediaUri = mediaUri,
            serverMsgId = serverMsgId
        )

        val id = messageDao.insertMessage(message)
        chatDao.updateLastMessage(chatId, plainText, now)
        return id
    }

    suspend fun updateMessageStatus(serverMsgId: String, status: String) {
        messageDao.updateMessageStatus(serverMsgId, status)
    }

    suspend fun markMessageAsDelivered(serverMsgId: String, status: String) {
        messageDao.updateMessageStatus(serverMsgId, status)
    }

    suspend fun receiveIncomingMessage(
        senderId: String,
        senderName: String,
        encryptedPayload: String,
        selfDestructSec: Int = 0,
        peerIp: String = "127.0.0.1",
        senderTimestamp: Long = System.currentTimeMillis()
    ) {
        if (encryptedPayload.isBlank()) return

        val decryptedText = CryptoEngine.decryptMessage(encryptedPayload)
        val msgTime = senderTimestamp
        val expiryTime = if (selfDestructSec > 0) msgTime + (selfDestructSec * 1000L) else 0L

        val existingChat = chatDao.getChatById(senderId)
        if (existingChat == null) {
            val newChat = ChatEntity(
                chatId = senderId,
                peerName = senderName,
                peerIp = senderId,
                publicKeyFingerprint = CryptoEngine.getFingerprint(senderId),
                lastMessage = decryptedText,
                lastTimestamp = msgTime,
                unreadCount = 1
            )
            chatDao.insertOrUpdateChat(newChat)
        } else {
            chatDao.updateLastMessage(senderId, decryptedText, msgTime)
        }

        val message = MessageEntity(
            chatId = senderId,
            senderId = senderId,
            senderName = senderName,
            encryptedContent = encryptedPayload,
            decryptedText = decryptedText,
            timestamp = msgTime,
            isMe = false,
            isEncrypted = true,
            status = "READ",
            selfDestructSeconds = selfDestructSec,
            expiryTimestamp = expiryTime
        )

        messageDao.insertMessage(message)
    }

    suspend fun createNewChatWithUserId(
        peerName: String,
        recipientUserId: String
    ): String {
        val chatId = recipientUserId
        val fingerprint = CryptoEngine.getFingerprint(recipientUserId)
        val newChat = ChatEntity(
            chatId = chatId,
            peerName = peerName,
            peerIp = recipientUserId,
            peerPort = 443,
            publicKeyFingerprint = fingerprint,
            lastMessage = "چت امن E2EE فعال شد",
            lastTimestamp = System.currentTimeMillis(),
            isVerified = true
        )
        chatDao.insertOrUpdateChat(newChat)
        sendMessageWithId(
            chatId = chatId,
            plainText = "سلام! چت امن ما فعال شد.",
            serverMsgId = UUID.randomUUID().toString(),
            initialStatus = "SENT"
        )
        return chatId
    }

    suspend fun purgeExpiredMessages() {
        messageDao.deleteExpiredMessages()
    }

    suspend fun panicEmergencyDataWipe() {
        messageDao.deleteAllMessages()
        chatDao.deleteAllChats()
        contactDao.deleteAllContacts()
    }

    suspend fun deleteMessage(id: Long) {
        messageDao.deleteMessage(id)
    }

    suspend fun deleteChat(chatId: String) {
        messageDao.deleteMessagesForChat(chatId)
        chatDao.deleteChat(chatId)
    }
}
