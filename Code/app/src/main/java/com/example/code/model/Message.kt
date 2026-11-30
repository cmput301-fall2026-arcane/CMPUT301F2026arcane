package com.example.code.model

data class Message(
    val id: String = "",
    val reservationId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val sentAt: Long = 0L
)
