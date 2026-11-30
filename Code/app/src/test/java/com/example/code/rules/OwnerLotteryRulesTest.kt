package com.example.code.rules

import com.example.code.model.Lottery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class OwnerLotteryRulesTest {

    private val zone = TimeZone.getTimeZone("America/Edmonton")

    /** a picked day from the date picker, i.e. UTC midnight */
    private fun pickerDay(year: Int, month: Int, day: Int): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        utc.clear()
        utc.set(year, month, day)
        return utc.timeInMillis
    }

    /** a local time in the test zone */
    private fun local(year: Int, month: Int, day: Int, hour: Int = 0): Long {
        val cal = Calendar.getInstance(zone)
        cal.clear()
        cal.set(year, month, day, hour, 0)
        return cal.timeInMillis
    }

    // Dec 1 2026, 10am local
    private val now = local(2026, Calendar.DECEMBER, 1, 10)

    private fun check(
        numWinners: String = "2",
        capacity: String = "",
        regStart: Long? = pickerDay(2026, Calendar.DECEMBER, 1),
        regEnd: Long? = pickerDay(2026, Calendar.DECEMBER, 3),
        bookStart: Long? = null,
        bookEnd: Long? = null,
        stayStart: Long? = pickerDay(2026, Calendar.DECEMBER, 20),
        stayEnd: Long? = pickerDay(2026, Calendar.DECEMBER, 22)
    ) = newLottery(listOf("site-1"), numWinners, capacity, regStart, regEnd, bookStart, bookEnd, now, zone,
        stayStart = stayStart, stayEnd = stayEnd)

    private fun ok(result: NewLotteryCheck): Lottery {
        assertTrue("expected Ok but was $result", result is NewLotteryCheck.Ok)
        return (result as NewLotteryCheck.Ok).lottery
    }

    private fun problem(result: NewLotteryCheck) {
        assertTrue("expected Problem but was $result", result is NewLotteryCheck.Problem)
    }

    @Test
    fun pickerDayBecomesLocalMidnightOfTheSameDay() {
        assertEquals(local(2026, Calendar.DECEMBER, 5), localDayStart(pickerDay(2026, Calendar.DECEMBER, 5), zone))
    }

    @Test
    fun registrationStartingTodayOpensRightAway() {
        assertEquals(now, ok(check()).openDate)
    }

    @Test
    fun registrationStartingLaterOpensAtThatMidnight() {
        val lottery = ok(check(regStart = pickerDay(2026, Calendar.DECEMBER, 2)))
        assertEquals(local(2026, Calendar.DECEMBER, 2), lottery.openDate)
    }

    @Test
    fun registrationRunsThroughItsLastDay() {
        val lottery = ok(check())
        assertEquals(local(2026, Calendar.DECEMBER, 4) - 1, lottery.closeDate)
    }

    @Test
    fun lotteryIsForTheCampsiteWithTheFormValues() {
        val lottery = ok(check(numWinners = "3", capacity = "10"))
        assertEquals(listOf("site-1"), lottery.campsites)
        assertEquals(3, lottery.numWinners)
        assertEquals(10, lottery.capacity)
    }

    @Test
    fun blankCapacityMeansNoLimit() {
        assertEquals(0, ok(check(capacity = "  ")).capacity)
    }

    @Test
    fun noBookingPeriodLetsWinnersReserveRightAway() {
        val lottery = ok(check())
        assertEquals(0L, lottery.bookingOpenDate)
        assertEquals(0L, lottery.bookingCloseDate)
    }

    @Test
    fun bookingCanStartTheDayAfterRegistrationEnds() {
        val lottery = ok(check(
            bookStart = pickerDay(2026, Calendar.DECEMBER, 4),
            bookEnd = pickerDay(2026, Calendar.DECEMBER, 6)
        ))
        assertEquals(local(2026, Calendar.DECEMBER, 4), lottery.bookingOpenDate)
        assertEquals(local(2026, Calendar.DECEMBER, 7), lottery.bookingCloseDate)
    }

    @Test
    fun bookingOverlappingRegistrationIsRejected() {
        problem(check(
            bookStart = pickerDay(2026, Calendar.DECEMBER, 3),
            bookEnd = pickerDay(2026, Calendar.DECEMBER, 6)
        ))
    }

    @Test
    fun onlyOneBookingDateIsRejected() {
        problem(check(bookStart = pickerDay(2026, Calendar.DECEMBER, 5)))
    }

    @Test
    fun zeroWinnersIsRejected() = problem(check(numWinners = "0"))

    @Test
    fun nonNumberWinnersIsRejected() = problem(check(numWinners = "two"))

    @Test
    fun capacitySmallerThanWinnersIsRejected() = problem(check(numWinners = "5", capacity = "3"))

    @Test
    fun missingRegistrationDatesAreRejected() = problem(check(regStart = null, regEnd = null))

    @Test
    fun missingCampsiteIsRejected() {
        problem(newLottery(emptyList(), "1", "", pickerDay(2026, Calendar.DECEMBER, 1),
            pickerDay(2026, Calendar.DECEMBER, 2), null, null, now, zone))
    }

    @Test
    fun ownerCanStartWhenThereIsNoLottery() = assertTrue(canStartLottery(null, false))

    @Test
    fun ownerCanStartOnceTheLatestIsDrawn() = assertTrue(canStartLottery(Lottery(), true))

    @Test
    fun ownerCannotStartWhileOneIsRunning() = assertFalse(canStartLottery(Lottery(), false))

    @Test
    fun runningLotteryCanBeStopped() = assertTrue(canStopLottery(Lottery(), false))

    @Test
    fun drawnLotteryCannotBeStopped() = assertFalse(canStopLottery(Lottery(), true))

    @Test
    fun missingLotteryCannotBeStopped() = assertFalse(canStopLottery(null, false))

    // exact times, for lotteries that run over minutes or hours

    private val today = pickerDay(2026, Calendar.DECEMBER, 1)
    private val stay = pickerDay(2026, Calendar.DECEMBER, 10)

    private fun minutes(hour: Int, minute: Int = 0) = hour * 60 + minute

    private fun localAt(hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance(zone)
        cal.clear()
        cal.set(2026, Calendar.DECEMBER, 1, hour, minute)
        return cal.timeInMillis
    }

    @Test
    fun registrationCanCloseAtAnExactTimeToday() {
        val lottery = ok(newLottery(listOf("site-1"), "1", "", today, today, null, null, now, zone,
            registrationEndTime = minutes(10, 15), stayStart = stay, stayEnd = stay))
        assertEquals(now, lottery.openDate)
        assertEquals(localAt(10, 15), lottery.closeDate)
    }

    @Test
    fun registrationCanOpenLaterToday() {
        val lottery = ok(newLottery(listOf("site-1"), "1", "", today, today, null, null, now, zone,
            registrationStartTime = minutes(11), registrationEndTime = minutes(12),
            stayStart = stay, stayEnd = stay))
        assertEquals(localAt(11, 0), lottery.openDate)
        assertEquals(localAt(12, 0), lottery.closeDate)
    }

    @Test
    fun registrationClosingTimeAlreadyPassedIsRejected() {
        problem(newLottery(listOf("site-1"), "1", "", today, today, null, null, now, zone,
            registrationEndTime = minutes(9, 30)))
    }

    @Test
    fun bookingCanRunMinutesAfterRegistration() {
        val lottery = ok(newLottery(listOf("site-1"), "1", "", today, today, today, today, now, zone,
            registrationEndTime = minutes(10, 15),
            bookingStartTime = minutes(10, 16), bookingEndTime = minutes(10, 45),
            stayStart = stay, stayEnd = stay))
        assertEquals(localAt(10, 16), lottery.bookingOpenDate)
        assertEquals(localAt(10, 45), lottery.bookingCloseDate)
    }

    @Test
    fun bookingOpeningBeforeRegistrationClosesIsRejected() {
        problem(newLottery(listOf("site-1"), "1", "", today, today, today, today, now, zone,
            registrationEndTime = minutes(11), bookingStartTime = minutes(10, 30),
            bookingEndTime = minutes(12)))
    }

    @Test
    fun stayDatesAreSavedOnTheLottery() {
        val lottery = ok(check())
        assertEquals(pickerDay(2026, Calendar.DECEMBER, 20), lottery.stayStartDate)
        assertEquals(pickerDay(2026, Calendar.DECEMBER, 22), lottery.stayEndDate)
    }

    @Test
    fun oneNightStayEndsTheNightItStarts() {
        val night = pickerDay(2026, Calendar.DECEMBER, 20)
        assertEquals(night, ok(check(stayStart = night, stayEnd = null)).stayEndDate)
    }

    @Test
    fun missingStayDatesAreRejected() = problem(check(stayStart = null, stayEnd = null))

    @Test
    fun stayDuringRegistrationIsRejected() =
        problem(check(stayStart = pickerDay(2026, Calendar.DECEMBER, 3)))

    @Test
    fun stayEndingBeforeBookingOpensIsRejected() {
        problem(check(
            bookStart = pickerDay(2026, Calendar.DECEMBER, 25),
            bookEnd = pickerDay(2026, Calendar.DECEMBER, 26)
        ))
    }
}
