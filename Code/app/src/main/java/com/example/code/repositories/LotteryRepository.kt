package com.example.code.repositories

import android.util.Log
import com.example.code.model.Lottery
import com.example.code.model.LotteryResult
import com.example.code.model.WaitlistEntry
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/*
US 01.01.06 As an entrant, I want to join an active lottery from the campsite details screen
US 01.02.01 As an entrant, I want to join the waiting list for a campsite lottery

A repository of lottery that screens use to look up lottery information that is stored in Firestore.
It looks up all lotteries that are associated to a campsite, lotteries by id, the lottery draw
results, and every lottery an entrant has entered.

Role: Repository Pattern

Current Issues:
- None known
*/

private const val TAG = "LotteryRepository"

/**
 * Looks up lotteries and an entrant's place in them
 *
 * @param db the Firestore instance to use
 */
class LotteryRepository(db: FirebaseFirestore = FirebaseFirestore.getInstance()) {
    private val lotteriesRef = db.collection("lotteries")
    private val waitlistRef = db.collection("waitlist")
    private val resultsRef = db.collection("results")

    /**
     * Loads every lottery that includes a campsite
     *
     * @param campsiteId id of the campsite
     * @return the lotteries, empty if the campsite isn't in any
     */
    suspend fun lotteriesForCampsite(campsiteId: String): List<Lottery> {
        if (campsiteId.isEmpty()) return emptyList()
        return lotteriesRef.whereArrayContains("campsites", campsiteId).get().await()
            .documents
            .mapNotNull { toLottery(it) }
    }

    /**
     * Loads lotteries by id. Missing ids are skipped
     *
     * @param ids ids of the lotteries to load
     * @return the lotteries that exist
     */
    suspend fun loadLotteries(ids: Collection<String>): List<Lottery> {
        val wanted = ids.filter { it.isNotEmpty() }.distinct()
        // Firestore limits how many ids one "whereIn" query can take, so ask in groups of 10
        return wanted.chunked(10).flatMap { chunk ->
            lotteriesRef.whereIn(FieldPath.documentId(), chunk).get().await()
                .documents
                .mapNotNull { toLottery(it) }
        }
    }

    /**
     * Loads every waitlist entry the entrant has, i.e. every lottery they've entered
     *
     * @param deviceId device id of the entrant
     * @return their entries, empty if the device id is empty
     */
    suspend fun myEntries(deviceId: String): List<WaitlistEntry> {
        if (deviceId.isEmpty()) return emptyList()
        return waitlistRef.whereEqualTo("deviceId", deviceId).get().await()
            .documents
            .mapNotNull { runCatching { it.toObject(WaitlistEntry::class.java) }.getOrNull() }
    }

    /**
     * Loads every draw result the entrant has
     *
     * @param deviceId device id of the entrant
     * @return their results, empty if the device id is empty
     */
    suspend fun myResults(deviceId: String): List<LotteryResult> {
        if (deviceId.isEmpty()) return emptyList()
        return resultsRef.whereEqualTo("deviceId", deviceId).get().await()
            .documents
            .mapNotNull { runCatching { it.toObject(LotteryResult::class.java) }.getOrNull() }
    }

    /**
     * Converts a Firestore document into a lottery. If the lottery cannot be converted it is
     * skipped and logged.
     *
     * @param doc snapshot of the Firestore document
     * @return the lottery or null (if document could not be converted)
     */
    private fun toLottery(doc: DocumentSnapshot): Lottery? {
        return runCatching { doc.toObject(Lottery::class.java) }
            .onFailure { Log.e(TAG, "Skipped lottery ${doc.id}", it) }
            .getOrNull()
    }
}