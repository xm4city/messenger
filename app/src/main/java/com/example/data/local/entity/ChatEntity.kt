package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chats")
data class ChatEntity(
    @PrimaryKey
    val chatId: String,
    val peerName: String,
    val peerIp: String = "127.0.0.1",
    val peerPort: Int = 8080,
    val publicKeyFingerprint: String = "",
    val lastMessage: String = "",
    val lastTimestamp: Long = System.currentTimeMillis(),
    val unreadCount: Int = 0,
    val isOnline: Boolean = true,
    val isVerified: Boolean = true,
    val isGroup: Boolean = false,
    val avatarColorHex: String = "#10B981"
)
