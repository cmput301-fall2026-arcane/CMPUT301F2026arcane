package com.example.code.model

import com.google.firebase.firestore.DocumentId

/**
 * The type of notification
 */
enum class NotificationType {
    LOTTERY_WON,
    LOTTERY_LOST,
    RESERVATION_CONFIRMED,
    RESERVATION_CANCELLED,
    MESSAGE,
    /** another owner wants to include the recipient's campsite in a shared lottery */
    LOTTERY_REQUEST,
    /** someone answered a shared lottery request the recipient is part of */
    LOTTERY_REQUEST_UPDATE
}

/**
 * A notification sent to a user
 *
 * @property id Firestore doc id
 * @property senderId user id of the sender
 * @property senderName name of the sender when it was sent, empty for system notifications
 * @property recipientId user id of the recipient
 * @property type type of notification
 * @property content text of the notification
 * @property timestamp time the notification was sent
 * @property campsiteId id of the campsite the notification is for
 * @property lotteryId id of the lottery the notification is for
 * @property reservationId id of the reservation the notification is for
 * @property requestId id of the shared lottery request the notification is for
 * @property batchId shared by every notification from the same send
 * @property suppressed true if the recipient had opted out, so they get no system notification
 * @property alerted true once the recipient's device has handled its system notification
 * @property read true if the notification has been read
 */
data class Notification(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val recipientId: String = "",
    val type: NotificationType = NotificationType.MESSAGE,
    val title: String = "",
    val content: String = "",
    val timestamp: Long = 0L,
    val batchId: String = "",
    val campsiteId: String = "",
    val lotteryId: String = "",
    val reservationId: String = "",
    val requestId: String = "",
    val suppressed: Boolean = false,
    val alerted: Boolean = false,
    val read: Boolean = false,
)
