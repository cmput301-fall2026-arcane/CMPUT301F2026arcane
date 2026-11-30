package com.example.code.rules

import com.example.code.model.Reservation

/* US 02.12.01 As a campsite owner, I want to see the reservations for my campsite
US 02.12.02 As a campsite owner, I want to cancel a reservation and notify the entrant
US 02.12.03 As a campsite owner, I want to see on a calendar when my campsite is booked

Sorts a campsite's reservations into current, past and cancelled, and finds which nights are
booked for the calendar. No Firestore calls so they can be unit tested
*/

/**
 * The three reservation lists an owner can switch between
 *
 * @property label text on the button for this list
 */
enum class ReservationTab(val label: String) {
    CURRENT("Current"),
    PAST("Past"),
    CANCELLED("Cancelled")
}

/**
 * The reservations that belong in one of the owner's lists
 *
 * Current is every stay that isn't cancelled and hasn't ended, soonest first. Past is every stay
 * that ended before today, newest first. Cancelled is every cancelled stay, newest first, whether
 * or not its dates have passed
 *
 * @param reservations every reservation at the campsite
 * @param tab which list to build
 * @param today today as UTC midnight millis (see todayUtcMillis)
 * @return the reservations for that list, in display order
 */
fun reservationsForTab(
    reservations: List<Reservation>,
    tab: ReservationTab,
    today: Long
): List<Reservation> {
    return when (tab) {
        ReservationTab.CURRENT -> reservations
            .filter { isReservationActive(it, today) }
            .sortedBy { it.startDate }
        ReservationTab.PAST -> reservations
            .filter { !it.cancelled && it.endDate < today }
            .sortedByDescending { it.startDate }
        ReservationTab.CANCELLED -> reservations
            .filter { it.cancelled }
            .sortedByDescending { it.startDate }
    }
}

/**
 * Which reservation holds each booked night. Cancelled reservations have given their nights up,
 * so they are left out
 *
 * @param reservations every reservation at the campsite
 * @return each booked night (UTC midnight millis) with the reservation that holds it
 */
fun bookedNightsByReservation(reservations: List<Reservation>): Map<Long, Reservation> {
    val nights = mutableMapOf<Long, Reservation>()
    reservations.filter { !it.cancelled }
        .sortedBy { it.startDate }
        .forEach { reservation ->
            nightsOf(reservation.startDate, reservation.endDate).forEach { night ->
                nights.putIfAbsent(night, reservation)
            }
        }
    return nights
}

/**
 * The text sent to an entrant when the owner cancels their reservation
 *
 * @param reservation the cancelled reservation
 * @param reason why the owner cancelled it, may be blank
 * @return the notification text
 */
fun ownerCancellationMessage(reservation: Reservation, reason: String): String {
    val dates = formatDateRange(reservation.startDate, reservation.endDate)
    val base = "The owner of ${reservation.campsiteName} cancelled your reservation for $dates."
    return if (reason.isBlank()) base else "$base Reason: ${reason.trim()}"
}
