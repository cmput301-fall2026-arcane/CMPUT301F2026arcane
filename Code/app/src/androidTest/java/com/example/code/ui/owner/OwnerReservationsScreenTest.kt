package com.example.code.ui.owner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.code.OfflineFirestore
import com.example.code.OfflineFirestore.Companion.CAMPSITE
import com.example.code.OfflineFirestore.Companion.LOTTERY
import com.example.code.OfflineFirestore.Companion.OWNER
import com.example.code.OfflineFirestore.Companion.activeReservation
import com.example.code.OfflineFirestore.Companion.pastReservation
import com.example.code.logged_in_device
import com.example.code.logged_in_name
import com.example.code.model.LotteryResult
import com.example.code.model.Reservation
import com.example.code.rules.formatDateRange
import com.example.code.ui.sendMessage
import com.example.code.ui.showScreen
import com.example.code.ui.tap
import com.example.code.ui.waitForText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

// US 02.12.01 - As a campsite owner, I want to message a user who is reserving my campsite.
@RunWith(AndroidJUnit4::class)
class OwnerReservationsScreenTest {

    private val firestore = OfflineFirestore()
    private val composeRule = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(firestore).around(composeRule)

    @Before
    fun signInAsOwner() {
        logged_in_device = OWNER
        logged_in_name = "Sam Lee"
    }

    private fun Reservation.by(device: String) = copy(id = "${LOTTERY}_$device", deviceId = device)

    private fun show(vararg reservations: Reservation) {
        reservations.forEach {
            firestore.seed("reservations", it.id, it)
            firestore.seed(
                "results", it.id,
                LotteryResult(lotteryId = LOTTERY, deviceId = it.deviceId, name = "Entrant ${it.deviceId}")
            )
        }
        composeRule.showScreen { OwnerReservationsScreen(it, CAMPSITE) }
    }

    @Test
    fun reservationShowsTheEntrantAndDates() {
        show(activeReservation.by("d1"))
        composeRule.waitForText("Entrant d1")
        composeRule.onNodeWithText(formatDateRange(activeReservation.startDate, activeReservation.endDate))
            .assertIsDisplayed()
        composeRule.onNodeWithText("Tap to message").assertIsDisplayed()
    }

    @Test
    fun cancelledAndPastReservationsAreLeftOut() {
        show(
            activeReservation.by("d1"),
            activeReservation.by("d2").copy(cancelled = true),
            pastReservation.by("d3")
        )
        composeRule.waitForText("Entrant d1")
        composeRule.onNodeWithText("Entrant d2").assertDoesNotExist()
        composeRule.onNodeWithText("Entrant d3").assertDoesNotExist()
    }

    @Test
    fun noReservationsSaysSo() {
        show()
        composeRule.waitForText("No current reservations")
    }

    @Test
    fun messageGoesToTheTappedEntrant() {
        show(activeReservation.by("d1"), activeReservation.by("d2"))
        composeRule.tap("Entrant d2")
        composeRule.onNodeWithText("Message entrant").assertIsDisplayed()
        val n = composeRule.sendMessage("Fire ban in effect", firestore)
        assertEquals("d2", n.recipientId)
        assertEquals(OWNER, n.senderId)
        assertEquals("Sam Lee", n.senderName)
        assertEquals("${LOTTERY}_d2", n.reservationId)
        assertTrue(n.content.endsWith("\nFire ban in effect"))
    }

    @Test
    fun cancelClosesTheMessageWithoutSending() {
        show(activeReservation.by("d1"))
        composeRule.tap("Entrant d1")
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Message entrant").assertDoesNotExist()
        assertTrue(firestore.notifications().isEmpty())
    }

    // US 02.12.01
    @Test
    fun pastTabShowsOnlyPastStays() {
        show(
            activeReservation.by("d1"),
            activeReservation.by("d2").copy(cancelled = true),
            pastReservation.by("d3")
        )
        composeRule.waitForText("Entrant d1")
        composeRule.tap("Past")
        composeRule.waitForText("Entrant d3")
        composeRule.onNodeWithText("Entrant d1").assertDoesNotExist()
        composeRule.onNodeWithText("Entrant d2").assertDoesNotExist()
        composeRule.onNodeWithText("Cancel reservation").assertDoesNotExist()
    }

    // US 02.12.02
    @Test
    fun cancelledTabShowsOnlyCancelledStays() {
        show(
            activeReservation.by("d1"),
            activeReservation.by("d2").copy(cancelled = true),
            pastReservation.by("d3")
        )
        composeRule.waitForText("Entrant d1")
        composeRule.tap("Cancelled")
        composeRule.waitForText("Entrant d2")
        composeRule.onNodeWithText("Entrant d1").assertDoesNotExist()
        composeRule.onNodeWithText("Entrant d3").assertDoesNotExist()
    }

    // US 02.12.02
    @Test
    fun cancellingAsksForConfirmationFirst() {
        show(activeReservation.by("d1"))
        composeRule.tap("Cancel reservation")
        composeRule.onNodeWithText("Cancel this reservation?").assertIsDisplayed()
        composeRule.onNodeWithText("Keep it").performClick()
        composeRule.onNodeWithText("Cancel this reservation?").assertDoesNotExist()
        assertTrue(firestore.notifications().isEmpty())
    }
}
