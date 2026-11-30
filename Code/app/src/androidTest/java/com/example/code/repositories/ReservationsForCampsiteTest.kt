package com.example.code.repositories

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.code.OfflineFirestore
import com.example.code.OfflineFirestore.Companion.CAMPSITE
import com.example.code.OfflineFirestore.Companion.activeReservation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// US 02.12.01 - As a campsite owner, I want to message a user who is reserving my campsite.
@RunWith(AndroidJUnit4::class)
class ReservationsForCampsiteTest {

    @get:Rule
    val firestore = OfflineFirestore()

    private fun load(campsiteId: String) =
        runBlocking { ReservationRepository(firestore.db).reservationsForCampsite(campsiteId) }

    @Test
    fun loadsOnlyThatCampsitesReservations() {
        firestore.seed("reservations", "r1", activeReservation)
        firestore.seed("reservations", "r2", activeReservation.copy(campsiteId = "c9"))
        assertEquals(listOf("r1"), load(CAMPSITE).map { it.id })
    }

    @Test
    fun includesCancelledReservations() {
        firestore.seed("reservations", "r1", activeReservation.copy(cancelled = true))
        assertTrue(load(CAMPSITE).single().cancelled)
    }

    @Test
    fun skipsReservationsItCannotRead() {
        firestore.seed("reservations", "bad", mapOf("campsiteId" to CAMPSITE, "startDate" to "soon"))
        firestore.seed("reservations", "r1", activeReservation)
        assertEquals(listOf("r1"), load(CAMPSITE).map { it.id })
    }

    @Test
    fun emptyWhenTheCampsiteHasNone() {
        assertTrue(load(CAMPSITE).isEmpty())
    }

    @Test
    fun emptyCampsiteIdLoadsNothing() {
        firestore.seed("reservations", "r1", activeReservation.copy(campsiteId = ""))
        assertTrue(load("").isEmpty())
    }
}
