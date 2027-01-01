package com.pulse.locator

data class Friend(
    val name: String,
    val username: String
)

data class LiveLocation(
    val userId: String,
    val username: String,
    val displayName: String,
    val lat: Double,
    val lng: Double,
    val status: String
)

data class ChatMessage(
    val id: String,
    val senderName: String,
    val senderUsername: String,
    val body: String,
    val createdAt: String
)

data class WalkieEvent(
    val id: String,
    val senderName: String,
    val recipientUsername: String,
    val audioBase64: String?
)

data class AuthResult(
    val success: Boolean,
    val error: String? = null
)
