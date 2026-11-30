package com.example.code

import com.example.code.model.Notification
import com.example.code.model.Reservation
import com.example.code.repositories.UserRepository
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.rules.ExternalResource

/**
 * Gives each test an empty Firestore that is offline and only in memory, so tests never read or
 * change the real database. Offline writes show up locally but are never confirmed, so code after
 * a write's await() does not run
 */
class OfflineFirestore : ExternalResource() {
    lateinit var db: FirebaseFirestore
    private lateinit var scope: CoroutineScope

    override fun before() {
        Tasks.await(FirebaseFirestore.getInstance().terminate())
        db = FirebaseFirestore.getInstance()
        db.firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
            .build()
        Tasks.await(db.disableNetwork())
        users = UserRepository(db)
        logged_in_device = ENTRANT
        logged_in_name = "Priya Sharma"
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }

    override fun after() {
        scope.cancel()
        Tasks.await(db.terminate())
        logged_in_device = ""
        logged_in_name = ""
    }

    /** Saves a document locally */
    fun seed(collection: String, id: String, data: Any) {
        db.collection(collection).document(id).set(data)
    }

    /** Starts a send without waiting for the server to confirm it */
    fun start(block: suspend () -> Unit) {
        scope.launch { block() }
    }

    /** Waits for something to show up in the local database */
    fun eventually(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (!condition()) {
            check(System.currentTimeMillis() < deadline) { "Timed out waiting for Firestore" }
            Thread.sleep(50)
        }
    }

    fun notifications(): List<Notification> =
        Tasks.await(db.collection("notifications").get(Source.CACHE))
            .toObjects(Notification::class.java)

    /** Waits until this many notifications have been written, then returns them */
    fun sent(count: Int): List<Notification> {
        eventually { notifications().size >= count }
        return notifications()
    }

    companion object {
        const val ENTRANT = "a91f3c2e7b4d"
        const val OWNER = "owner-device-42"
        const val LOTTERY = "lot1"
        const val CAMPSITE = "c3"
        private const val DAY = 24 * 60 * 60 * 1000L

        // Dec 1 to Dec 3, 2099, UTC midnight
        val activeReservation = Reservation(
            id = "${LOTTERY}_$ENTRANT",
            lotteryId = LOTTERY,
            campsiteId = CAMPSITE,
            campsiteName = "Two Jack Lakeside",
            deviceId = ENTRANT,
            startDate = 47451 * DAY,
            endDate = 47453 * DAY
        )

        // Jan 1 to Jan 2, 2026, UTC midnight
        val pastReservation = activeReservation.copy(startDate = 20454 * DAY, endDate = 20455 * DAY)
    }
}
