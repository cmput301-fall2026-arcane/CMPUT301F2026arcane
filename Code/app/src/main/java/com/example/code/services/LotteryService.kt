package com.example.code.services

import com.example.code.model.Lottery
import com.example.code.model.WaitlistEntry
import com.example.code.rules.drawWinners
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

/*


Role: Service

Current Issues:
- Notification cannot be sent out to lottery winners, unless owner looks at the lottery
(server itself cannot do anything unless prompted)
*/

/**
 * Lottery class to manage lottery runs.
 *
 * @param db the Firestore instance to use
 */
class LotteryService(
    val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
) {
    private val waitlistRef = db.collection("waitlist")
    private val lotteriesRef = db.collection("lotteries")

    /**
     * Loads the lottery's waitlist, draws the winners and saves the result
     * Fetches waitlist using lottery id
     * If the lottery has already been drawn, throws an exception
     *
     * @param lottery the lottery to run
     *
     * @throws IllegalStateException if the lottery has already been drawn
     *
     * @return list of winner user ids
     */
    suspend fun runLottery(
        lottery: Lottery,
    ) : List<String> {
        val waitlist = waitlistRef.whereEqualTo("lotteryId", lottery.id).get().await()
        val entries = waitlist.documents.mapNotNull { it.toObject(WaitlistEntry::class.java) }
        val winners = drawWinners(lottery, entries).map { it.deviceId }

        db.runTransaction { transaction ->
            val current = transaction.get(lotteriesRef.document(lottery.id))
            if (current.getLong("drawnAt") != null) {
                throw IllegalStateException("Lottery has already been drawn")
            }
            transaction.update(
                lotteriesRef.document(lottery.id),
                mapOf(
                    "winners" to winners,
                    "drawnAt" to System.currentTimeMillis()
                )
            )
        }.await()

        return winners
    }

    /**
     * Saves a new lottery. The lottery should already have passed newLottery's checks
     *
     * @param lottery the lottery to save, its id is filled in
     * @return the new lottery's id
     */
    suspend fun createLottery(lottery: Lottery): String {
        val doc = lotteriesRef.document()
        doc.set(lottery.copy(id = doc.id)).await()
        return doc.id
    }

    /**
     * Saves an owner's edits over a lottery. Only the settings on the lottery form change, so the
     * waitlist, winners and draw time are kept
     *
     * @param lottery the edited lottery, with the id of the one to update
     */
    suspend fun updateLottery(lottery: Lottery) {
        lotteriesRef.document(lottery.id).update(
            mapOf(
                "campsites" to lottery.campsites,
                "numWinners" to lottery.numWinners,
                "capacity" to lottery.capacity,
                "openDate" to lottery.openDate,
                "closeDate" to lottery.closeDate,
                // booking now opens at the draw, so older lotteries lose their own open time
                "bookingOpenDate" to lottery.bookingOpenDate,
                "bookingCloseDate" to lottery.bookingCloseDate,
                "stayStartDate" to lottery.stayStartDate,
                "stayEndDate" to lottery.stayEndDate
            )
        ).await()
    }

    /**
     * Moves when booking closes, which the owner can do after the draw to give winners more or
     * less time. Should already have passed validateBookingDeadline
     *
     * @param lotteryId id of the lottery
     * @param deadline the new deadline, 0 for no deadline
     */
    suspend fun updateBookingDeadline(lotteryId: String, deadline: Long) {
        lotteriesRef.document(lotteryId).update("bookingCloseDate", deadline).await()
    }

    /**
     * Ends a lottery's registration now so its winners can be drawn straight away. Does nothing to
     * a lottery whose registration has already closed
     *
     * @param lottery the lottery to stop
     * @param now the current time
     * @return the lottery with its new close date
     */
    suspend fun closeRegistration(lottery: Lottery, now: Long = System.currentTimeMillis()): Lottery {
        if (lottery.closeDate <= now) return lottery
        lotteriesRef.document(lottery.id).update("closeDate", now).await()
        return lottery.copy(closeDate = now)
    }
}
