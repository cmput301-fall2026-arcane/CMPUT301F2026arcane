package com.example.code.rules

import com.example.code.model.Notification
import com.example.code.model.NotificationType
import com.example.code.model.Reservation

/* US 01.14.01 As an entrant, I want to message the campsite owner for a reservation that I have
US 02.12.01 As a campsite owner, I want to message a user who is reserving my campsite
US 03.12.01 As an admin, I want to review logs of all messages from campsite owners to entrants who
reserved their campsite

Works out the message log for one reservation from the notifications NotificationService saves, who
is looking at it, and who a reply goes to. No Firestore calls so they can be unit tested. A message
is a MESSAGE notification with the reservation id, so there is no separate messages collection
*/

/** The title NotificationService.sendMessage gives every reservation message */
const val RESERVATION_MESSAGE_TITLE = "Reservation Message"

/** The most characters one message can have */
const val MAX_MESSAGE_LENGTH = 500

/**
 * Who is looking at a message log
 */
enum class ThreadRole {
    ENTRANT, OWNER, VIEWER
}

/**
 * Picks out the messages about one reservation and puts them in the order they were sent
 *
 * @param notifications notifications to look through, any type
 * @param reservationId id of the reservation
 * @return the reservation's messages, oldest first
 */
fun conversationFor(notifications: List<Notification>, reservationId: String): List<Notification> {
    return notifications
        .filter {
            it.type == NotificationType.MESSAGE &&
                    it.title == RESERVATION_MESSAGE_TITLE &&
                    it.reservationId == reservationId
        }
        .sortedBy { it.timestamp }
}

/**
 * The text of a message without the campsite and dates line sendMessage puts in front of it
 *
 * @param notification the message
 * @return what the sender typed
 */
fun messageBody(notification: Notification): String {
    if (notification.title != RESERVATION_MESSAGE_TITLE) return notification.content
    return notification.content.substringAfter(":\n", notification.content)
}

/**
 * Checks a message before it is sent
 *
 * @param text the message as typed
 * @return the message to show the sender, null if it can be sent
 */
fun validateMessage(text: String): String? {
    if (text.isBlank()) return "Write a message first"
    if (text.trim().length > MAX_MESSAGE_LENGTH) return "Message must be $MAX_MESSAGE_LENGTH characters or fewer"
    return null
}

/**
 * Works out which side of the conversation the signed in user is on. Anyone who is neither the
 * entrant nor the owner, such as an admin, can read but not reply
 *
 * @param reservation the reservation the messages are about
 * @param ownerId device id of the campsite's owner, empty if it is not known
 * @param deviceId device id of the signed in user
 * @return the user's role in the conversation
 */
fun threadRole(reservation: Reservation, ownerId: String, deviceId: String): ThreadRole {
    return when {
        deviceId.isEmpty() -> ThreadRole.VIEWER
        deviceId == reservation.deviceId -> ThreadRole.ENTRANT
        ownerId.isNotEmpty() && deviceId == ownerId -> ThreadRole.OWNER
        else -> ThreadRole.VIEWER
    }
}

/**
 * Who a reply goes to
 *
 * @param role the signed in user's role in the conversation
 * @param reservation the reservation the messages are about
 * @param ownerId device id of the campsite's owner
 * @return the device id to send to, empty if the user cannot reply
 */
fun messageRecipient(role: ThreadRole, reservation: Reservation, ownerId: String): String {
    return when (role) {
        ThreadRole.ENTRANT -> ownerId
        ThreadRole.OWNER -> reservation.deviceId
        ThreadRole.VIEWER -> ""
    }
}

/**
 * Checks if the signed in user can send a message. Past and cancelled reservations can still be
 * read, matching the Message Owner button
 *
 * @param role the signed in user's role in the conversation
 * @param reservation the reservation the messages are about
 * @param recipient device id the reply would go to
 * @param today today as UTC midnight millis (see todayUtcMillis)
 * @return true if the reply box should show
 */
fun canReplyInThread(role: ThreadRole, reservation: Reservation, recipient: String, today: Long): Boolean {
    return role != ThreadRole.VIEWER && recipient.isNotEmpty() && isReservationActive(reservation, today)
}