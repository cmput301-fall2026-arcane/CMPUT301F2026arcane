package com.example.code.services

import com.example.code.model.LotteryRequest
import com.example.code.model.LotteryRequestStatus
import com.example.code.rules.answerRequest
import com.example.code.rules.cantAnswerRequest
import com.example.code.rules.lotteryFromRequest
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/* US 02.02.01 As a campsite owner, I want to create a lottery for my campsite

Sends, loads and answers shared lottery requests. The last owner to accept makes the lottery in the
same transaction that records their answer, so two owners accepting at once can't make it twice
*/

/**
 * Shared lottery requests between campsite owners
 *
 * @param db the Firestore instance to use
 * @param notifications used to tell owners about requests and answers
 */
class LotteryRequestService(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val notifications: NotificationService = NotificationService(db),
) {
    private val requestsRef = db.collection("lotteryRequests")
    private val lotteriesRef = db.collection("lotteries")

    /**
     * Saves a request and asks the other owners. A failed notification doesn't undo the save
     *
     * @param request the request from lotteryRequest
     * @return the saved request with its id
     */
    suspend fun send(request: LotteryRequest): LotteryRequest {
        val doc = requestsRef.document()
        val saved = request.copy(id = doc.id)
        doc.set(saved).await()
        runCatching { notifications.sendLotteryRequest(saved) }
        return saved
    }

    /**
     * Loads one request
     *
     * @param id the request's id
     * @return the request, or null if it doesn't exist
     */
    suspend fun load(id: String): LotteryRequest? {
        if (id.isEmpty()) return null
        return requestsRef.document(id).get().await().toObject(LotteryRequest::class.java)
    }

    /**
     * Every request still waiting on owners, used to stop their campsites going in another lottery
     *
     * @return the pending requests
     */
    suspend fun pending(): List<LotteryRequest> {
        return requestsRef.whereEqualTo("status", LotteryRequestStatus.PENDING).get().await()
            .documents
            .mapNotNull { runCatching { it.toObject(LotteryRequest::class.java) }.getOrNull() }
    }

    /**
     * Records an owner's answer. A decline cancels the request. When the last owner accepts the
     * lottery is made and runs like any other. Everyone involved is told what happened
     *
     * @param requestId id of the request
     * @param ownerId the owner answering
     * @param ownerName their name, for the notifications
     * @param accept true to accept, false to decline
     * @return the request after the answer
     * @throws IllegalStateException if the owner can't answer it, with the reason
     */
    suspend fun answer(requestId: String, ownerId: String, ownerName: String, accept: Boolean): LotteryRequest {
        val ref = requestsRef.document(requestId)
        val updated = db.runTransaction { transaction ->
            val current = transaction.get(ref).toObject(LotteryRequest::class.java)
                ?: throw IllegalStateException("This request no longer exists")
            val now = System.currentTimeMillis()
            cantAnswerRequest(current, ownerId, now)?.let { throw IllegalStateException(it) }

            var answered = answerRequest(current, ownerId, accept, now)
            if (answered.status == LotteryRequestStatus.ACCEPTED) {
                val lotteryDoc = lotteriesRef.document()
                transaction.set(lotteryDoc, lotteryFromRequest(answered, now).copy(id = lotteryDoc.id))
                answered = answered.copy(lotteryId = lotteryDoc.id)
            }
            transaction.set(ref, answered)
            answered
        }.await()

        runCatching { notifyAnswer(updated, ownerId, ownerName, accept) }
        return updated
    }

    private suspend fun notifyAnswer(request: LotteryRequest, ownerId: String, ownerName: String, accepted: Boolean) {
        val who = ownerName.ifBlank { "An owner" }
        val sites = request.campsites.joinToString { request.campsiteNames[it] ?: "a campsite" }
        val everyone = (listOf(request.requesterId) + request.ownersToAsk).filter { it != ownerId }.distinct()
        when {
            !accepted -> notifications.sendLotteryRequestUpdate(
                request, ownerId, ownerName, everyone,
                "$who declined the shared lottery for $sites, so it won't go ahead"
            )
            request.status == LotteryRequestStatus.ACCEPTED -> notifications.sendLotteryRequestUpdate(
                request, ownerId, ownerName, everyone,
                "Everyone accepted. The shared lottery for $sites has been set up"
            )
            else -> notifications.sendLotteryRequestUpdate(
                request, ownerId, ownerName, listOf(request.requesterId),
                "$who accepted the shared lottery for $sites " +
                        "(${request.accepted.size} of ${request.ownersToAsk.size} owners)"
            )
        }
    }
}
