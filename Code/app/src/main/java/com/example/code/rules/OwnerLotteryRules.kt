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
 * the very end of its last day. Booking opens for the winners as soon as they are drawn, so the
 * owner only picks when it closes. The deadline is optional: without one the offer never expires.
 * Registration's start and end and the deadline can be given an exact time of day instead, which
 * replaces the start or end of that day
 *
 * @param campsiteIds ids of the campsites in the lottery. Every one shares the same dates
 * @param numWinners how many winners to draw, as typed
 * @param capacity most entrants allowed on the waitlist as typed, blank for no limit
 * @param registrationStart first day of registration from the date picker, or null
 * @param registrationEnd last day of registration from the date picker, or null
 * @param bookingEnd last day winners can reserve from the date picker, or null for no deadline
 * @param now the current time
 * @param zone the device's time zone, replaceable in tests
 * @param registrationStartTime minutes since midnight registration opens, or null for start of day
 * @param registrationEndTime minutes since midnight registration closes, or null for end of day
 * @param bookingEndTime minutes since midnight booking closes, or null for end of day
 * @param stayStart first night of the stay the winners get, from the date picker, or null
 * @param stayEnd last night of the stay the winners get, from the date picker, or null
 * @return the lottery to save, or what is wrong with the form
 */
fun newLottery(
    campsiteIds: List<String>,
    numWinners: String,
    capacity: String,
    registrationStart: Long?,
    registrationEnd: Long?,
    bookingEnd: Long?,
    now: Long,
    zone: TimeZone = TimeZone.getDefault(),
    registrationStartTime: Int? = null,
    registrationEndTime: Int? = null,
    bookingEndTime: Int? = null,
    stayStart: Long? = null,
    stayEnd: Long? = null
): NewLotteryCheck {
    val campsites = campsiteIds.filter { it.isNotEmpty() }.distinct()
    if (campsites.isEmpty()) return NewLotteryCheck.Problem("Pick at least one campsite")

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

    // booking opens when the winners are drawn, so only its deadline is picked
    val bookingClosesAt = bookingDeadline(bookingEnd, bookingEndTime, zone)
    validateBookingDeadline(closesAt, bookingClosesAt, now)?.let { return NewLotteryCheck.Problem(it) }

    validateStayDates(registrationEnd, stayStart, stayEnd)
        ?.let { return NewLotteryCheck.Problem(it) }

    return NewLotteryCheck.Ok(
        Lottery(
            campsites = campsites,
            numWinners = winners,
            openDate = opensAt,
            closeDate = closesAt,
            bookingOpenDate = 0L,
            bookingCloseDate = bookingClosesAt,
            capacity = limit,
            stayStartDate = stayStart ?: 0L,
            stayEndDate = stayEnd ?: stayStart ?: 0L
        )
    )
}

/**
 * The moment booking closes for a picked deadline day and time
 *
 * @param day the last day winners can reserve from the date picker, or null for no deadline
 * @param minuteOfDay minutes since midnight it closes, or null for the end of that day
 * @param zone the device's time zone, replaceable in tests
 * @return the deadline in millis, or 0 for no deadline
 */
fun bookingDeadline(day: Long?, minuteOfDay: Int?, zone: TimeZone = TimeZone.getDefault()): Long {
    if (day == null) return 0L
    return if (minuteOfDay != null) localDayTime(day, minuteOfDay, zone) else localNextDayStart(day, zone)
}

/**
 * Checks a booking deadline, when the lottery is made and when the owner moves it after the draw.
 * Booking opens when the winners are drawn, which is when registration closes, so the deadline has
 * to come after that
 *
 * @param closesAt the time registration closes
 * @param deadline the new deadline, 0 for no deadline
 * @param now the current time
 * @return null if the deadline is fine, otherwise what is wrong
 */
fun validateBookingDeadline(closesAt: Long, deadline: Long, now: Long): String? {
    return when {
        deadline == 0L -> null
        deadline <= closesAt -> "Booking must close after registration closes"
        deadline <= now -> "The booking deadline has to be in the future"
        else -> null
    }
}

/**
 * Checks the stay a lottery gives away, i.e. the nights the winners can reserve. All days are
 * picker days (UTC midnight millis)
 *
 * @param registrationEnd last day of registration
 * @param stayStart first night of the stay, or null if not picked
 * @param stayEnd last night of the stay, or null if not picked
 * @return null if the stay is valid, otherwise what is wrong
 */
fun validateStayDates(registrationEnd: Long, stayStart: Long?, stayEnd: Long?): String? {
    if (stayStart == null) return "Pick the stay dates the winners get"
    val last = stayEnd ?: stayStart
    return when {
        last < stayStart -> "The stay must end after it starts"
        stayStart <= registrationEnd -> "The stay must start after registration ends"
        else -> null
    }
}

/**
 * Whether the owner can still edit a lottery. Editing stops once registration closes, after that
 * the lottery can only be viewed or stopped and drawn
 *
 * @param lottery the lottery
 * @param now the current time
 * @return true if it can be edited
 */
fun canEditLottery(lottery: Lottery, now: Long): Boolean {
    return !lottery.isDrawn && now < lottery.closeDate
}

/**
 * Turns the form's checked lottery into the edit to save over the original. Keeps the original's
 * id, and if registration has already opened keeps its open time too, since the form can only
 * give "now" for a day that has started
 *
 * @param original the lottery being edited
 * @param edited the lottery newLottery built from the form
 * @param now the current time
 * @return the lottery to save
 */
fun applyLotteryEdit(original: Lottery, edited: Lottery, now: Long): Lottery {
    val opensAt = if (original.openDate <= now && edited.openDate <= now) original.openDate else edited.openDate
    return edited.copy(id = original.id, openDate = opensAt)
}

/**
 * Campsites that are already in a lottery that hasn't been drawn, so they can't be put in another
 *
 * @param lotteries the owner's lotteries
 * @param editingId id of the lottery being edited, whose campsites stay available, or null
 * @param drawnIds ids of lotteries known to be drawn even if the loaded copy doesn't say so yet
 * @return ids of the campsites that can't be picked
 */
fun campsitesInRunningLotteries(
    lotteries: List<Lottery>,
    editingId: String? = null,
    drawnIds: Set<String> = emptySet()
): Set<String> {
    return lotteries.filter { !it.isDrawn && it.id != editingId && it.id !in drawnIds }
        .flatMap { it.campsites }
        .toSet()
}

/**
 * What the lottery form shows. Days are picker days (UTC midnight), times are minutes since
 * midnight, and null means not picked or the start/end of the day
 */
data class LotteryForm(
    val campsiteIds: Set<String> = emptySet(),
    val numWinners: String = "1",
    val capacity: String = "",
    val registrationStart: Long? = null,
    val registrationEnd: Long? = null,
    val registrationStartTime: Int? = null,
    val registrationEndTime: Int? = null,
    val bookingEnd: Long? = null,
    val bookingEndTime: Int? = null,
    val stayStart: Long? = null,
    val stayEnd: Long? = null
)

/**
 * Checks a filled in form with newLottery
 */
fun LotteryForm.check(now: Long, zone: TimeZone = TimeZone.getDefault()): NewLotteryCheck {
    return newLottery(
        campsiteIds.toList(), numWinners, capacity,
        registrationStart, registrationEnd, bookingEnd, now, zone,
        registrationStartTime, registrationEndTime, bookingEndTime,
        stayStart, stayEnd
    )
}

/**
 * The picker day (UTC midnight) of a moment's calendar day in the given zone. The reverse of
 * localDayStart
 */
fun pickerDayOf(millis: Long, zone: TimeZone = TimeZone.getDefault()): Long {
    val local = Calendar.getInstance(zone)
    local.timeInMillis = millis
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    utc.clear()
    utc.set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    return utc.timeInMillis
}

/**
 * Minutes since local midnight of a moment, e.g. 2:30 PM is 870
 */
fun minuteOfDay(millis: Long, zone: TimeZone = TimeZone.getDefault()): Int {
    val local = Calendar.getInstance(zone)
    local.timeInMillis = millis
    return local.get(Calendar.HOUR_OF_DAY) * 60 + local.get(Calendar.MINUTE)
}

/**
 * Splits a saved booking deadline back into the day and time the owner would pick. The reverse of
 * bookingDeadline
 *
 * @param deadline the deadline in millis, 0 for none
 * @param zone the device's time zone, replaceable in tests
 * @return the picker day and minutes since midnight, null time meaning the end of that day, or
 * two nulls for no deadline
 */
fun deadlineDayAndTime(deadline: Long, zone: TimeZone = TimeZone.getDefault()): Pair<Long?, Int?> {
    if (deadline <= 0L) return null to null
    // with no time picked the deadline is the next midnight, i.e. the end of the day before
    return if (minuteOfDay(deadline, zone) == 0) (pickerDayOf(deadline, zone) - DAY_MILLIS) to null
    else pickerDayOf(deadline, zone) to minuteOfDay(deadline, zone)
}

/**
 * Fills the form from a saved lottery so it can be edited. Checking the result with newLottery
 * gives back the same dates
 *
 * @param lottery the saved lottery
 * @param zone the device's time zone, replaceable in tests
 * @return the form values
 */
fun lotteryFormFrom(lottery: Lottery, zone: TimeZone = TimeZone.getDefault()): LotteryForm {
    // registration closes one millisecond before midnight when no time was picked
    val closesAtEndOfDay = minuteOfDay(lottery.closeDate + 1, zone) == 0 &&
            pickerDayOf(lottery.closeDate + 1, zone) != pickerDayOf(lottery.closeDate, zone)
    val (bookingEnd, bookingEndTime) = deadlineDayAndTime(lottery.bookingCloseDate, zone)
    return LotteryForm(
        campsiteIds = lottery.campsites.toSet(),
        numWinners = lottery.numWinners.toString(),
        capacity = if (lottery.capacity > 0) lottery.capacity.toString() else "",
        registrationStart = pickerDayOf(lottery.openDate, zone),
        registrationStartTime = minuteOfDay(lottery.openDate, zone).takeIf { it != 0 },
        registrationEnd = pickerDayOf(lottery.closeDate, zone),
        registrationEndTime = if (closesAtEndOfDay) null else minuteOfDay(lottery.closeDate, zone),
        bookingEnd = bookingEnd,
        bookingEndTime = bookingEndTime,
        stayStart = lottery.stayStartDate.takeIf { it > 0L },
        stayEnd = lottery.stayEndDate.takeIf { it > 0L }
    )
}

/**
 * Checks the stay is free at every campsite in the lottery, since all of them give away the same
 * nights
 *
 * @param stayStart first night of the stay
 * @param stayEnd last night of the stay
 * @param bookedByCampsite each picked campsite's already booked nights
 * @param names campsite names to use in the message
 * @return null if every campsite is free, otherwise which campsite is booked
 */
fun stayClash(
    stayStart: Long,
    stayEnd: Long,
    bookedByCampsite: Map<String, Set<Long>>,
    names: Map<String, String> = emptyMap()
): String? {
    val clashing = bookedByCampsite.entries.firstOrNull { (_, booked) -> booked.any { it in stayStart..stayEnd } }
        ?: return null
    return "${names[clashing.key] ?: "A campsite"} is already booked on some of the stay nights"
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
