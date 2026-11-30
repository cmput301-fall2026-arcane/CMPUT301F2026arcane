package com.example.code.services

import com.example.code.model.Lottery
import com.example.code.model.LotteryRequest
import com.example.code.model.LotteryResult
import com.example.code.model.Notification
import com.example.code.model.NotificationType
import com.example.code.model.Reservation
import com.example.code.model.WaitlistEntry
import com.example.code.rules.formatDateRange
import com.example.code.rules.ownerCancellationMessage
import com.example.code.rules.lotteryRequestMessage
import com.example.code.rules.lotteryWonMessage
import com.example.code.rules.resultId
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await
import kotlin.jvm.java
import com.example.code.rules.conversationFor

/*
US 01.03.01 As an entrant, I want to receive a notification when I win the campsite lottery
US 01.03.02 As an entrant, I want to receive a notification when I lose the campsite lottery
US 01.05.02 As an entrant, I want to receive reservation by notification or downloadable CSV
US 02.10.01 As a campsite owner, I want to send notifications to entrants on my waitlist
US 02.10.02 As a campsite owner, I want to view a list of all notifications I have sent
US 03.08.01 As an admin, I want to review logs of all notifications
 */

const val BATCH_WRITES = 500
const val SYSTEM_SENDER = "system"

/**
 * Sends notifications and loads them for entrants, owners and admins
 *
 * @param db the Firestore instance to use
 */
class NotificationService(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
) {
    private val notificationsRef = db.collection("notifications")
    private val usersRef = db.collection("users")
    private val waitlistRef = db.collection("waitlist")
    private val resultsRef = db.collection("results")

    /**
     * Gets all recipients who opted out of notifications
     */
    private suspend fun getOptedOut(): Set<String> {
        return usersRef.whereEqualTo("notificationPreference", false).get().await()
            .documents.map {it.id }.toSet()
    }
    /**
     * Writes one notification per recipient, notifications for the same lottery are grouped by
     * batch id and recipients who opted out of notifications get no system notification but can still view
     * Batches Firestore writes so notifications are sent if all succeeds or none at all
     *
     * @param senderId id of user sending the notification
     * @param senderName name of user sending the notification
     * @param recipientIds ids of recipients to send notifications to
     * @param type type of notification
     * @param title notification title
     * @param content notification content
     * @param campsiteId id of applicable campsite
     * @param lotteryId id of applicable lottery
     * @param reservationId id of applicable reservation
     *
     * @return how many recipients were notified
     */
    private suspend fun send(
        senderId: String,
        senderName: String = "",
        recipientIds: List<String>,
        type: NotificationType,
        title: String,
        content: String,
        campsiteId: String = "",
        lotteryId: String = "",
        reservationId: String = "",
        requestId: String = "",
    ): Int {
        val ids = recipientIds.filter{ it.isNotEmpty() }.distinct()
        if (ids.isEmpty()) return 0
        val batchId = notificationsRef.document().id
        val optedOut = getOptedOut()
        val now = System.currentTimeMillis()

        for (chunk in ids.chunked(BATCH_WRITES)) {
            val batch = db.batch()
            for (recipientId in chunk) {
                batch.set(
                    notificationsRef.document(),
                    Notification(
                        senderId = senderId,
                        senderName = senderName,
                        recipientId = recipientId,
                        type = type,
                        title = title,
                        content = content,
                        timestamp = now,
                        batchId = batchId,
                        campsiteId = campsiteId,
                        lotteryId = lotteryId,
                        reservationId = reservationId,
                        requestId = requestId,
                        suppressed = recipientId in optedOut,
                    )
                )
            }
            batch.commit().await()
        }
        return ids.size
    }

    /**
     * Notifies every entrant in a drawn lottery whether they won. Results already notified are
     * skipped, so calling this twice does not send duplicates
     *
     * @param lottery the lottery that was drawn
     * @param results the lottery results for each entrant
     *
     * @return how many entrants were notified
     */
    suspend fun sendLotteryResults(lottery: Lottery, results: List<LotteryResult>): Int {
        val pending = results.filter { !it.notified }
        if (pending.isEmpty()) return 0

        val campsiteId = lottery.campsites.firstOrNull() ?: ""
        val (winners, losers) = pending.partition { it.won }
        // each winner is told the one campsite they can reserve at, and tapping the notification
        // opens that campsite
        var sentToWinners = 0
        for ((wonId, group) in winners.groupBy { it.campsiteId.ifEmpty { campsiteId } }) {
            val name = campsiteName(wonId)
            sentToWinners += send(
                senderId = SYSTEM_SENDER,
                recipientIds = group.map { it.deviceId },
                type = NotificationType.LOTTERY_WON,
                title = "Lottery Results",
                content = lotteryWonMessage(name),
                campsiteId = wonId,
                lotteryId = lottery.id,
            )
        }
        val sent = sentToWinners + send(
            senderId = SYSTEM_SENDER,
            recipientIds = losers.map{ it.deviceId },
            type = NotificationType.LOTTERY_LOST,
            title = "Lottery Results",
            content = "Unfortunately, you were not selected for this lottery. Try again next time.",
            campsiteId = campsiteId,
            lotteryId = lottery.id,
        )

        val batch = db.batch()
        for (result in pending) {
            batch.update(
                resultsRef.document(resultId(lottery.id, result.deviceId)),
                "notified",
                true,
            )
        }
        batch.commit().await()
        return sent
    }

    /**
     * Looks up a campsite's name for a notification, empty if it can't be found
     */
    private suspend fun campsiteName(campsiteId: String): String {
        if (campsiteId.isEmpty()) return ""
        return runCatching {
            db.collection("campsites").document(campsiteId).get().await().getString("name")
        }.getOrNull() ?: ""
    }

    /**
     * Asks each other owner in a shared lottery request to accept or decline. Each one is told
     * which of their own campsites it would include
     *
     * @param request the saved request
     * @return how many owners were notified
     */
    suspend fun sendLotteryRequest(request: LotteryRequest): Int {
        var sent = 0
        for (ownerId in request.ownersToAsk) {
            sent += send(
                senderId = request.requesterId,
                senderName = request.requesterName,
                recipientIds = listOf(ownerId),
                type = NotificationType.LOTTERY_REQUEST,
                title = "Shared lottery request",
                content = lotteryRequestMessage(request, ownerId),
                campsiteId = request.campsites.firstOrNull { request.campsiteOwners[it] == ownerId } ?: "",
                requestId = request.id,
            )
        }
        return sent
    }

    /**
     * Tells owners in a shared lottery request that someone answered it
     *
     * @param request the request after the answer
     * @param senderId the owner who answered
     * @param senderName their name
     * @param recipientIds who to tell
     * @param content what happened
     * @return how many were notified
     */
    suspend fun sendLotteryRequestUpdate(
        request: LotteryRequest,
        senderId: String,
        senderName: String,
        recipientIds: List<String>,
        content: String
    ): Int {
        return send(
            senderId = senderId,
            senderName = senderName,
            recipientIds = recipientIds,
            type = NotificationType.LOTTERY_REQUEST_UPDATE,
            title = "Shared lottery update",
            content = content,
            lotteryId = request.lotteryId,
            requestId = request.id,
        )
    }

    /**
     * Notifies the entrant that their reservation has been confirmed
     *
     * @param reservation the reservation to confirm
     *
     * @return true if the notification was delivered
     */
    suspend fun sendReservationConfirmation(
        reservation: Reservation,
    ): Boolean {
        return send(
            senderId = SYSTEM_SENDER,
            recipientIds = listOf(reservation.deviceId),
            type = NotificationType.RESERVATION_CONFIRMED,
            title = "Reservation Confirmation",
            content = "Your reservation for ${reservation.campsiteName} has been confirmed!",
            campsiteId = reservation.campsiteId,
            lotteryId = reservation.lotteryId,
            reservationId = reservation.id,
        ) == 1
    }

    /**
     * Notifies the entrant that their reservation has been cancelled
     *
     * @param reservation the reservation to cancel
     *
     * @return true if the notification was delivered
     */
    suspend fun sendReservationCancellation(
        reservation: Reservation,
    ): Boolean {
        return send(
            senderId = SYSTEM_SENDER,
            recipientIds = listOf(reservation.deviceId),
            type = NotificationType.RESERVATION_CANCELLED,
            title = "Reservation Cancellation",
            content = "Your reservation for ${reservation.campsiteName} has been cancelled.",
            campsiteId = reservation.campsiteId,
            lotteryId = reservation.lotteryId,
            reservationId = reservation.id,
        ) == 1
    }

    /**
     * Notifies the entrant that the campsite owner cancelled their reservation
     *
     * @param reservation the cancelled reservation
     * @param ownerId device id of the owner who cancelled it
     * @param ownerName name of the owner
     * @param reason why it was cancelled, may be blank
     *
     * @return true if the notification was sent
     */
    suspend fun sendOwnerCancellation(
        reservation: Reservation,
        ownerId: String,
        ownerName: String,
        reason: String,
    ): Boolean {
        return send(
            senderId = ownerId,
            senderName = ownerName,
            recipientIds = listOf(reservation.deviceId),
            type = NotificationType.RESERVATION_CANCELLED,
            title = "Reservation Cancelled",
            content = ownerCancellationMessage(reservation, reason),
            campsiteId = reservation.campsiteId,
            lotteryId = reservation.lotteryId,
            reservationId = reservation.id,
        ) == 1
    }

    /**
     * Sends a notification to all entrants in a waitlist
     *
     * @param ownerId id of the campsite owner
     * @param ownerName name of the campsite owner
     * @param lotteryId id of the lottery
     * @param content notification content
     *
     * @return how many entrants were notified
     */
    suspend fun sendToWaitlist(
        ownerId: String,
        ownerName: String,
        lotteryId: String,
        content: String
    ): Int {
        val recipients = waitlistRef.whereEqualTo("lotteryId", lotteryId).get().await()
            .toObjects(WaitlistEntry::class.java)
            .map { it.deviceId }
        return send(
            senderId = ownerId,
            senderName = ownerName,
            recipientIds = recipients,
            type = NotificationType.MESSAGE,
            title = "Waitlist Notification",
            content = content,
            lotteryId = lotteryId,
        )
    }

    /**
     * Sends a message about a reservation, between the entrant and the campsite owner
     *
     * @param reservation the reservation the message is about
     * @param senderId device id of the sender
     * @param senderName name of the sender
     * @param recipientId device id of the recipient
     * @param content the message
     *
     * @return true if the message was sent
     */
    suspend fun sendMessage(
        reservation: Reservation,
        senderId: String,
        senderName: String,
        recipientId: String,
        content: String,
    ): Boolean {
        val dates = formatDateRange(reservation.startDate, reservation.endDate)
        return send(
            senderId = senderId,
            senderName = senderName,
            recipientIds = listOf(recipientId),
            type = NotificationType.MESSAGE,
            title = "Reservation Message",
            content = "${reservation.campsiteName}, $dates:\n$content",
            campsiteId = reservation.campsiteId,
            lotteryId = reservation.lotteryId,
            reservationId = reservation.id,
        ) == 1
    }

    /**
     * Loads everything an owner has sent, newest first. One send to a waitlist is several
     * documents sharing a batchId, so the screen should group by batchId
     *
     * @param ownerId device id of the owner
     * @return the owner's sent notifications
     */
    suspend fun getSentBy(ownerId: String): List<Notification> {
        return notificationsRef
            .whereEqualTo("senderId", ownerId)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .get().await()
            .toObjects(Notification::class.java)
    }

    /**
     * Loads everything an entrant has received, newest first
     *
     * @param recipientId device id of the recipient
     *
     * @return the recipient's received notifications
     */
    suspend fun getSentTo(recipientId: String): List<Notification> {
        return notificationsRef
            .whereEqualTo("recipientId", recipientId)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .get().await()
            .toObjects(Notification::class.java)
    }

    /**
     * Loads every notification for the admin log, including suppressed ones, newest first
     *
     * @return all notifications
     */
    suspend fun getAllNotifications(): List<Notification> {
        return notificationsRef
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .get()
            .await()
            .toObjects(Notification::class.java)
    }

    /**
     * Live update of a user's inbox, newest first. Call remove() on the result when the screen closes
     *
     * @param deviceId id of the user
     * @param onChange called with the inbox every time it changes
     * @param onError called if the query fails, for example when the Firestore index is missing
     */
    fun listenToNotifications(
        deviceId: String,
        onChange: (List<Notification>) -> Unit,
        onError: (String) -> Unit,
    ): ListenerRegistration {
        return notificationsRef
            .whereEqualTo("recipientId", deviceId)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError(error.message ?: "Could not load notifications")
                    return@addSnapshotListener
                }
                if (snapshot != null) onChange(snapshot.toObjects(Notification::class.java))
            }
    }

    /**
     * Listens for the messages about one reservation, oldest first. Call remove() on the result to stop
     *
     * @param reservationId id of the reservation
     * @param onChange called with the full message list whenever it changes
     * @param onError called with a message if the listener fails
     * @return the listener, call remove() to stop it
     */
    fun listenToConversation(
        reservationId: String,
        onChange: (List<Notification>) -> Unit,
        onError: (String) -> Unit,
    ): ListenerRegistration {
        return notificationsRef
            .whereEqualTo("reservationId", reservationId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError(error.message ?: "Could not load messages")
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    onChange(conversationFor(snapshot.toObjects(Notification::class.java), reservationId))
                }
            }
    }

    /**
     * Listens for notifications that still need a system notification. Each is passed on once,
     * and ones suppressed by opting out are skipped. Call remove() on the result to stop
     *
     * @param deviceId id of the user
     * @param onAlert called with each new notification
     */
    fun listenForAlerts(deviceId: String, onAlert: (Notification) -> Unit): ListenerRegistration {
        return notificationsRef
            .whereEqualTo("recipientId", deviceId)
            .whereEqualTo("suppressed", false)
            .whereEqualTo("alerted", false)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                for (change in snapshot.documentChanges) {
                    if (change.type != DocumentChange.Type.ADDED) continue
                    onAlert(change.document.toObject(Notification::class.java))
                    change.document.reference.update("alerted", true)
                }
            }
    }

    /**
     * Marks a notification as read
     *
     * @param notificationId Firestore id of the notification
     */
    suspend fun markRead(notificationId: String) {
        notificationsRef.document(notificationId).update("read", true).await()
    }
}
