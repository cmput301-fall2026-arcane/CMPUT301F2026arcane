package com.example.code.rules

import com.example.code.model.Lottery
import java.util.Calendar
import java.util.TimeZone

/* US 02.02.01 As a campsite owner, I want to create a lottery for my campsite
US 02.04.04 As a campsite owner, I want to set a booking period

Turns what an owner picks on the lottery form into a Lottery and checks it. Reuses the registration
and booking period checks so both sides agree on what a valid lottery is. No Firestore calls so they
can be unit tested
*/

/**
 * The outcome of checking the new lottery form
 */
sealed class NewLotteryCheck {
    /** the form is fine, this is the lottery to save */
    data class Ok(val lottery: Lottery) : NewLotteryCheck()

    /** the form is wrong, this says why */
    data class Problem(val message: String) : NewLotteryCheck()
}

/**
 * Converts a day from the date picker (UTC midnight) to midnight of the same calendar day in the
 * device's time zone
 *
 * @param utcDay the picked day, as UTC midnight millis
 * @param zone the device's time zone, replaceable in tests
 * @return local midnight of that day
 */
fun localDayStart(utcDay: Long, zone: TimeZone = TimeZone.getDefault()): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    utc.timeInMillis = utcDay
    val local = Calendar.getInstance(zone)
    local.clear()
    local.set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH))
    return local.timeInMillis
}

/**
 * Midnight of the day after a picked day in the device's time zone, so a period runs through the
 * whole of its last day
 *
 * @param utcDay the picked day, as UTC midnight millis
 * @param zone the device's time zone, replaceable in tests
 * @return local midnight of the next day
 */
fun localNextDayStart(utcDay: Long, zone: TimeZone = TimeZone.getDefault()): Long {
    val local = Calendar.getInstance(zone)
    local.timeInMillis = localDayStart(utcDay, zone)
    local.add(Calendar.DAY_OF_MONTH, 1)
    return local.timeInMillis
}

/**
 * A time of day on a picked day, in the device's time zone
 *
 * @param utcDay the picked day, as UTC midnight millis
 * @param minuteOfDay minutes since midnight, e.g. 14:30 is 870
 * @param zone the device's time zone, replaceable in tests
 * @return that moment in millis
 */
fun localDayTime(utcDay: Long, minuteOfDay: Int, zone: TimeZone = TimeZone.getDefault()): Long {
    val local = Calendar.getInstance(zone)
    local.timeInMillis = localDayStart(utcDay, zone)
    local.set(Calendar.HOUR_OF_DAY, minuteOfDay / 60)
    local.set(Calendar.MINUTE, minuteOfDay % 60)
    return local.timeInMillis
}

/**
 * Checks the new lottery form and builds the lottery to save
 *
 * Registration opens at the start of its first day, or right away if that is today, and closes at
 * the very end of its last day. The booking period is optional: without one, winners can reserve
 * as soon as they are drawn and the offer never expires. Any of the four boundaries can be given
 * an exact time of day instead, which replaces the start or end of that day
 *
 * @param campsiteId id of the campsite the lottery is for
 * @param numWinners how many winners to draw, as typed
 * @param capacity most entrants allowed on the waitlist as typed, blank for no limit
 * @param registrationStart first day of registration from the date picker, or null
 * @param registrationEnd last day of registration from the date picker, or null
 * @param bookingStart first day winners can reserve from the date picker, or null
 * @param bookingEnd last day winners can reserve from the date picker, or null
 * @param now the current time
 * @param zone the device's time zone, replaceable in tests
 * @param registrationStartTime minutes since midnight registration opens, or null for start of day
 * @param registrationEndTime minutes since midnight registration closes, or null for end of day
 * @param bookingStartTime minutes since midnight booking opens, or null for start of day
 * @param bookingEndTime minutes since midnight booking closes, or null for end of day
 * @param stayStart first night of the stay the winners get, from the date picker, or null
 * @param stayEnd last night of the stay the winners get, from the date picker, or null
 * @return the lottery to save, or what is wrong with the form
 */
fun newLottery(
    campsiteId: String,
    numWinners: String,
    capacity: String,
    registrationStart: Long?,
    registrationEnd: Long?,
    bookingStart: Long?,
    bookingEnd: Long?,
    now: Long,
    zone: TimeZone = TimeZone.getDefault(),
    registrationStartTime: Int? = null,
    registrationEndTime: Int? = null,
    bookingStartTime: Int? = null,
    bookingEndTime: Int? = null,
    stayStart: Long? = null,
    stayEnd: Long? = null
): NewLotteryCheck {
    if (campsiteId.isEmpty()) return NewLotteryCheck.Problem("Missing campsite")

    val winners = numWinners.trim().toIntOrNull()
    if (winners == null || winners < 1) {
        return NewLotteryCheck.Problem("Enter at least one winner")
    }

    val limit = if (capacity.isBlank()) 0 else capacity.trim().toIntOrNull()
    if (limit == null || limit < 0) {
        return NewLotteryCheck.Problem("Enter a whole number for the waitlist limit, or leave it blank")
    }
    if (limit in 1 until winners) {
        return NewLotteryCheck.Problem("The waitlist limit can't be smaller than the number of winners")
    }

    if (registrationStart == null || registrationEnd == null) {
        return NewLotteryCheck.Problem("Pick the registration dates")
    }
    val opensAt = maxOf(
        if (registrationStartTime != null) localDayTime(registrationStart, registrationStartTime, zone)
        else localDayStart(registrationStart, zone),
        now
    )
    // without a time, one millisecond before the next day so booking can start the day after
    val closesAt =
        if (registrationEndTime != null) localDayTime(registrationEnd, registrationEndTime, zone)
        else localNextDayStart(registrationEnd, zone) - 1
    validateRegistrationPeriod(opensAt, closesAt, now)?.let { return NewLotteryCheck.Problem(it) }

    var bookingOpensAt = 0L
    var bookingClosesAt = 0L
    if (bookingStart != null || bookingEnd != null) {
        if (bookingStart == null || bookingEnd == null) {
            return NewLotteryCheck.Problem("Pick both booking dates, or neither")
        }
        bookingOpensAt =
            if (bookingStartTime != null) localDayTime(bookingStart, bookingStartTime, zone)
            else localDayStart(bookingStart, zone)
        bookingClosesAt =
            if (bookingEndTime != null) localDayTime(bookingEnd, bookingEndTime, zone)
            else localNextDayStart(bookingEnd, zone)
        validateBookingPeriod(closesAt, bookingOpensAt, bookingClosesAt)
            ?.let { return NewLotteryCheck.Problem(it) }
    }

    validateStayDates(registrationEnd, bookingStart, stayStart, stayEnd)
        ?.let { return NewLotteryCheck.Problem(it) }

    return NewLotteryCheck.Ok(
        Lottery(
            campsites = listOf(campsiteId),
            numWinners = winners,
            openDate = opensAt,
            closeDate = closesAt,
            bookingOpenDate = bookingOpensAt,
            bookingCloseDate = bookingClosesAt,
            capacity = limit,
            stayStartDate = stayStart ?: 0L,
            stayEndDate = stayEnd ?: stayStart ?: 0L
        )
    )
}

/**
 * Checks the stay a lottery gives away, i.e. the nights the winners can reserve. All days are
 * picker days (UTC midnight millis)
 *
 * @param registrationEnd last day of registration
 * @param bookingStart first day winners can reserve, or null if there is no booking period
 * @param stayStart first night of the stay, or null if not picked
 * @param stayEnd last night of the stay, or null if not picked
 * @return null if the stay is valid, otherwise what is wrong
 */
fun validateStayDates(registrationEnd: Long, bookingStart: Long?, stayStart: Long?, stayEnd: Long?): String? {
    if (stayStart == null) return "Pick the stay dates the winners get"
    val last = stayEnd ?: stayStart
    return when {
        last < stayStart -> "The stay must end after it starts"
        stayStart <= registrationEnd -> "The stay must start after registration ends"
        bookingStart != null && last < bookingStart -> "The stay can't end before booking opens"
        else -> null
    }
}

/**
 * Whether an owner can start a new lottery for a campsite. Only one lottery runs at a time, so a
 * new one can start once the latest has been drawn
 *
 * @param latest the campsite's newest lottery, or null if it has none
 * @param drawn true if the latest lottery's winners have been drawn
 * @return true if a new lottery can be started
 */
fun canStartLottery(latest: Lottery?, drawn: Boolean): Boolean {
    return latest == null || drawn
}

/**
 * Whether the owner can stop a lottery now and draw its winners straight away
 *
 * @param lottery the lottery
 * @param drawn true if its winners have already been drawn
 * @return true if there is a lottery that hasn't been drawn yet
 */
fun canStopLottery(lottery: Lottery?, drawn: Boolean): Boolean {
    return lottery != null && !drawn
}
