package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "contacts")
data class ContactEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val ipAddress: String,
    val port: Int = 8080,
    val publicKeyFingerprint: String,
    val status: String = "آفلاین / Local Peer",
    val isVerified: Boolean = true
)
