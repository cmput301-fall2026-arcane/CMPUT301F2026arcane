package com.example.code.rules

import com.example.code.model.Notification
import com.example.code.model.NotificationType

/***
 * Maps a notification type to a title
 *
 * @param type the notification type
 * @param name name of the sender, only used for messages
 *
 * @return title string
 */
fun notificationTitle(type: NotificationType, name: String = ""): String = when (type) {
    NotificationType.LOTTERY_WON -> "You won the lottery!"
    NotificationType.LOTTERY_LOST -> "Lottery result"
    NotificationType.RESERVATION_CONFIRMED -> "Reservation confirmed"
    NotificationType.RESERVATION_CANCELLED -> "Reservation cancelled"
    NotificationType.MESSAGE -> "Message from ${name.ifEmpty { "Arcane user" }}"
    NotificationType.LOTTERY_REQUEST -> "Shared lottery request"
    NotificationType.LOTTERY_REQUEST_UPDATE -> "Shared lottery update"
}

/** One owner "send", made from the per-recipient documents that share a batchId */
data class SentSummary(
    val batchId: String,
    val content: String,
    val timestamp: Long,
    val recipients: Int,
    val optedOut: Int,
)

/**
 * Summarize notifications for batch notifications
 *
 * @param sent the notifications to summarize
 *
 * @return the summarized notifications
 */
fun summarizeSent(sent: List<Notification>): List<SentSummary> =
    sent.groupBy { it.batchId }
        .map { (batchId, group) ->
            SentSummary(
                batchId = batchId,
                content = group.first().content,
                timestamp = group.first().timestamp,
                recipients = group.size,
                optedOut = group.count { it.suppressed },
            )
        }
        .sortedByDescending { it.timestamp }

/**
 * What a lottery winner is told. Lotteries can hold several campsites, so it names the one the
 * winner was given to reserve at
 *
 * @param campsiteName name of that campsite, empty if it couldn't be loaded
 * @return the notification text
 */
fun lotteryWonMessage(campsiteName: String): String {
    return if (campsiteName.isBlank()) "You won the campsite lottery!"
    else "You won the campsite lottery! Your stay is at $campsiteName. Tap to reserve your nights."
}
