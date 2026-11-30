package com.example.code.rules

import com.example.code.model.Reservation
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import java.util.TimeZone

// US 01.05.02 - As an entrant, I want to receive reservation by notification or downloadable CSV.
// US 01.07.02 - As an entrant, I want to receive confirmation of my campsite cancellation by notification or downloadable CSV.
class ReservationCsvTest {

    private val originalZone = TimeZone.getDefault()
    private val originalLocale = Locale.getDefault()

    private val reservation = Reservation(
        id = "lot1_a91f3c2e7b4d",
        campsiteName = "Two Jack Lakeside",
        startDate = 1796083200000L, // Dec 1, 2026, UTC midnight
        endDate = 1796256000000L    // Dec 3, 2026, UTC midnight
    )

    @After
    fun restoreDefaults() {
        TimeZone.setDefault(originalZone)
        Locale.setDefault(originalLocale)
    }

    private fun row(reservation: Reservation) =
        reservationCsv(reservation).substringAfter("\r\n").removeSuffix("\r\n")

    @Test
    fun firstRowIsTheHeader() {
        assertEquals(
            "Reservation ID,Campsite,First night,Last night,Status",
            reservationCsv(reservation).substringBefore("\r\n")
        )
    }

    // US 01.05.02
    @Test
    fun confirmedReservationRow() {
        assertEquals(
            "\"lot1_a91f3c2e7b4d\",\"Two Jack Lakeside\",\"2026-12-01\",\"2026-12-03\",\"Confirmed\"",
            row(reservation)
        )
    }

    // US 01.07.02
    @Test
    fun cancelledReservationRow() {
        assertEquals(
            "\"lot1_a91f3c2e7b4d\",\"Two Jack Lakeside\",\"2026-12-01\",\"2026-12-03\",\"Cancelled\"",
            row(reservation.copy(cancelled = true))
        )
    }

    @Test
    fun lastRowEndsWithALineBreak() {
        assertTrue(reservationCsv(reservation).endsWith("\r\n"))
    }

    @Test
    fun commaInTheNameStaysInOneColumn() {
        assertTrue(row(reservation.copy(campsiteName = "Two Jack, Banff")).contains("\"Two Jack, Banff\""))
    }

    @Test
    fun quotesInTheNameAreEscaped() {
        assertTrue(row(reservation.copy(campsiteName = "The \"Jack\"")).contains("\"The \"\"Jack\"\"\""))
    }

    @Test
    fun datesDoNotShiftWithTheTimeZone() {
        listOf("America/Edmonton", "Pacific/Kiritimati").forEach {
            TimeZone.setDefault(TimeZone.getTimeZone(it))
            assertTrue(row(reservation).contains("\"2026-12-01\",\"2026-12-03\""))
        }
    }

    @Test
    fun datesDoNotChangeWithTheLanguage() {
        Locale.setDefault(Locale.forLanguageTag("ar-EG-u-nu-arab"))
        assertTrue(row(reservation).contains("\"2026-12-01\",\"2026-12-03\""))
    }
}
