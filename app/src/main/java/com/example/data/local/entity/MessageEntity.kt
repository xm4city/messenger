package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val chatId: String,
    val senderId: String,
    val senderName: String,
    val encryptedContent: String,
    val decryptedText: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isMe: Boolean,
    val isEncrypted: Boolean = true,
    val status: String = "SENDING", // "SENDING", "SENT", "DELIVERED", "READ"
    val selfDestructSeconds: Int = 0,
    val expiryTimestamp: Long = 0,
    val mediaType: String = "TEXT",
    val mediaUri: String? = null,
    val serverMsgId: String = ""
)
