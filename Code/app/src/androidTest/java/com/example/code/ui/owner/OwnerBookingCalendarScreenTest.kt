package com.example.code.ui.owner

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.code.OfflineFirestore
import com.example.code.OfflineFirestore.Companion.CAMPSITE
import com.example.code.OfflineFirestore.Companion.LOTTERY
import com.example.code.OfflineFirestore.Companion.activeReservation
import com.example.code.model.LotteryResult
import com.example.code.model.Reservation
import com.example.code.rules.formatDateRange
import com.example.code.ui.showScreen
import com.example.code.ui.tap
import com.example.code.ui.waitForText
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

// US 02.12.03 - As a campsite owner, I want to see on a calendar when my campsite is booked
@RunWith(AndroidJUnit4::class)
class OwnerBookingCalendarScreenTest {

    private val firestore = OfflineFirestore()
    private val composeRule = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(firestore).around(composeRule)

    private fun Reservation.by(device: String) = copy(id = "${LOTTERY}_$device", deviceId = device)

    private fun show(vararg reservations: Reservation) {
        reservations.forEach {
            firestore.seed("reservations", it.id, it)
            firestore.seed(
                "results", it.id,
                LotteryResult(lotteryId = LOTTERY, deviceId = it.deviceId, name = "Entrant ${it.deviceId}")
            )
        }
        composeRule.showScreen { OwnerBookingCalendarScreen(it, CAMPSITE) }
    }

    private val dates = formatDateRange(activeReservation.startDate, activeReservation.endDate)

    @Test
    fun bookingsAreListedUnderTheCalendar() {
        show(activeReservation.by("d1"))
        composeRule.waitForText("Entrant d1")
        composeRule.onNodeWithText("Greyed-out nights are booked").assertExists()
    }

    @Test
    fun tappingABookingHighlightsIt() {
        show(activeReservation.by("d1"))
        composeRule.tap("Entrant d1")
        composeRule.waitForText("Entrant d1: $dates")
    }

    @Test
    fun cancelledBookingsAreLeftOut() {
        show(activeReservation.by("d1"), activeReservation.by("d2").copy(cancelled = true))
        composeRule.waitForText("Entrant d1")
        composeRule.onNodeWithText("Entrant d2").assertDoesNotExist()
    }

    @Test
    fun noBookingsSaysSo() {
        show()
        composeRule.waitForText("No bookings yet")
    }
}
