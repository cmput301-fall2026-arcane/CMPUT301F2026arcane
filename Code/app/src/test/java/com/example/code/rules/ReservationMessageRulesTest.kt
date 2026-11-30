package com.example.code.rules

import com.example.code.model.Notification
import com.example.code.model.NotificationType
import com.example.code.model.Reservation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReservationMessageRulesTest {
    private val reservation = Reservation(id = "r1", deviceId = "entrant", endDate = 500L)

    private fun message(
        id: String,
        time: Long,
        reservationId: String = "r1",
        type: NotificationType = NotificationType.MESSAGE,
        title: String = RESERVATION_MESSAGE_TITLE,
    ) = Notification(id = id, timestamp = time, reservationId = reservationId, type = type, title = title)

    @Test
    fun conversationFor_keepsOnlyThisReservationsMessages() {
        val all = listOf(
            message("a", 1),
            message("b", 2, reservationId = "r2"),
            message("c", 3, type = NotificationType.RESERVATION_CONFIRMED),
            message("d", 4, title = "Waitlist Notification"),
        )
        assertEquals(listOf("a"), conversationFor(all, "r1").map { it.id })
    }

    @Test
    fun conversationFor_putsOldestFirst() {
        val all = listOf(message("late", 30), message("early", 10), message("mid", 20))
        assertEquals(listOf("early", "mid", "late"), conversationFor(all, "r1").map { it.id })
    }

    @Test
    fun messageBody_dropsTheCampsiteAndDatesLine() {
        val sent = message("a", 1).copy(content = "Pine Hollow, Jan 1 - Jan 3:\nSee you soon")
        assertEquals("See you soon", messageBody(sent))
    }

    @Test
    fun messageBody_keepsOtherNotificationsAsTheyAre() {
        val other = message("a", 1, title = "Waitlist Notification").copy(content = "Hello: \nthere")
        assertEquals("Hello: \nthere", messageBody(other))
    }

    @Test
    fun validateMessage_rejectsBlankAndTooLong() {
        assertNotNull(validateMessage(""))
        assertNotNull(validateMessage("   "))
        assertNotNull(validateMessage("a".repeat(MAX_MESSAGE_LENGTH + 1)))
        assertNull(validateMessage("a".repeat(MAX_MESSAGE_LENGTH)))
        assertNull(validateMessage("hello"))
    }

    @Test
    fun threadRole_entrantOwnerOrViewer() {
        assertEquals(ThreadRole.ENTRANT, threadRole(reservation, "owner", "entrant"))
        assertEquals(ThreadRole.OWNER, threadRole(reservation, "owner", "owner"))
        assertEquals(ThreadRole.VIEWER, threadRole(reservation, "owner", "admin"))
        assertEquals(ThreadRole.VIEWER, threadRole(reservation, "owner", ""))
    }

    @Test
    fun threadRole_unknownOwnerIsNeverMatched() {
        assertEquals(ThreadRole.VIEWER, threadRole(reservation, "", ""))
        assertEquals(ThreadRole.VIEWER, threadRole(reservation, "", "someone"))
    }

    @Test
    fun messageRecipient_isTheOtherSide() {
        assertEquals("owner", messageRecipient(ThreadRole.ENTRANT, reservation, "owner"))
        assertEquals("entrant", messageRecipient(ThreadRole.OWNER, reservation, "owner"))
        assertEquals("", messageRecipient(ThreadRole.VIEWER, reservation, "owner"))
    }

    @Test
    fun canReplyInThread_needsAPartyARecipientAndAnActiveReservation() {
        assertTrue(canReplyInThread(ThreadRole.ENTRANT, reservation, "owner", today = 100L))
        assertFalse(canReplyInThread(ThreadRole.VIEWER, reservation, "owner", today = 100L))
        assertFalse(canReplyInThread(ThreadRole.ENTRANT, reservation, "", today = 100L))
        assertFalse(canReplyInThread(ThreadRole.ENTRANT, reservation, "owner", today = 900L))
        assertFalse(
            canReplyInThread(ThreadRole.ENTRANT, reservation.copy(cancelled = true), "owner", today = 100L)
        )
    }
}