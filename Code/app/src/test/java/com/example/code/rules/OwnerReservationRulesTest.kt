package com.example.code.rules

import com.example.code.model.Reservation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class OwnerReservationRulesTest {

    /** a day as UTC midnight, the way the date picker gives it */
    private fun day(year: Int, month: Int, date: Int): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.clear()
        cal.set(year, month, date)
        return cal.timeInMillis
    }

    private val today = day(2026, Calendar.DECEMBER, 10)

    private fun stay(id: String, start: Long, end: Long, cancelled: Boolean = false) =
        Reservation(id = id, campsiteId = "c1", campsiteName = "Pine Ridge", deviceId = "dev-$id",
            startDate = start, endDate = end, cancelled = cancelled)

    private val upcoming = stay("up", day(2026, Calendar.DECEMBER, 20), day(2026, Calendar.DECEMBER, 22))
    private val ongoing = stay("on", day(2026, Calendar.DECEMBER, 9), day(2026, Calendar.DECEMBER, 11))
    private val finished = stay("past", day(2026, Calendar.NOVEMBER, 1), day(2026, Calendar.NOVEMBER, 3))
    private val older = stay("old", day(2026, Calendar.OCTOBER, 1), day(2026, Calendar.OCTOBER, 2))
    private val cancelled = stay("gone", day(2026, Calendar.DECEMBER, 15), day(2026, Calendar.DECEMBER, 16), true)
    private val all = listOf(upcoming, older, cancelled, ongoing, finished)

    // US 02.12.01
    @Test
    fun currentHasStaysThatHaveNotEndedSoonestFirst() {
        assertEquals(listOf("on", "up"), reservationsForTab(all, ReservationTab.CURRENT, today).map { it.id })
    }

    @Test
    fun stayEndingTodayIsStillCurrent() {
        val endsToday = stay("today", day(2026, Calendar.DECEMBER, 8), today)
        assertEquals(listOf("today"), reservationsForTab(listOf(endsToday), ReservationTab.CURRENT, today).map { it.id })
    }

    @Test
    fun pastHasFinishedStaysNewestFirst() {
        assertEquals(listOf("past", "old"), reservationsForTab(all, ReservationTab.PAST, today).map { it.id })
    }

    // US 02.12.02
    @Test
    fun cancelledStaysOnlyShowUnderCancelled() {
        assertEquals(listOf("gone"), reservationsForTab(all, ReservationTab.CANCELLED, today).map { it.id })
        assertFalse(reservationsForTab(all, ReservationTab.CURRENT, today).any { it.cancelled })
        assertFalse(reservationsForTab(all, ReservationTab.PAST, today).any { it.cancelled })
    }

    @Test
    fun everyReservationIsInExactlyOneList() {
        val listed = ReservationTab.entries.flatMap { reservationsForTab(all, it, today) }.map { it.id }
        assertEquals(all.map { it.id }.sorted(), listed.sorted())
    }

    @Test
    fun cancellationMessageNamesTheCampsiteAndDates() {
        assertEquals(
            "The owner of Pine Ridge cancelled your reservation for Dec 20 – Dec 22.",
            ownerCancellationMessage(upcoming, "  ")
        )
    }

    @Test
    fun cancellationMessageIncludesTheReason() {
        assertEquals(
            "The owner of Pine Ridge cancelled your reservation for Dec 20 – Dec 22. Reason: Flooding",
            ownerCancellationMessage(upcoming, " Flooding ")
        )
    }

    // US 02.12.03
    @Test
    fun everyNightOfAStayIsBooked() {
        val nights = bookedNightsByReservation(listOf(upcoming))
        assertEquals(3, nights.size)
        assertEquals("up", nights[day(2026, Calendar.DECEMBER, 21)]?.id)
        assertNull(nights[day(2026, Calendar.DECEMBER, 23)])
    }

    @Test
    fun cancelledStaysDontBookNights() {
        assertTrue(bookedNightsByReservation(listOf(cancelled)).isEmpty())
    }
}
