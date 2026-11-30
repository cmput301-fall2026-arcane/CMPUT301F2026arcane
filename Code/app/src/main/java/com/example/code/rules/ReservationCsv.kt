package com.example.code.rules

import com.example.code.model.Reservation
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/* US 01.05.02 As an entrant, I want to receive reservation by notification or downloadable CSV
US 01.07.02 As an entrant, I want to receive confirmation of my campsite cancellation by
notification or downloadable CSV
*/

/**
 * Builds a CSV of one reservation, confirming either the booking or its cancellation
 *
 * @param reservation the reservation
 * @return a header row and one data row
 */
fun reservationCsv(reservation: Reservation): String {
    // the dates are UTC midnight, so format in UTC or the day can shift by one
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    val row = listOf(
        reservation.id,
        reservation.campsiteName,
        format.format(Date(reservation.startDate)),
        format.format(Date(reservation.endDate)),
        if (reservation.cancelled) "Cancelled" else "Confirmed",
    ).joinToString(",") { "\"" + it.replace("\"", "\"\"") + "\"" }
    return "Reservation ID,Campsite,First night,Last night,Status\r\n$row\r\n"
}