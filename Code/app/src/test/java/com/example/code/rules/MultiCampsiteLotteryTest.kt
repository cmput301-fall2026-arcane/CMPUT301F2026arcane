package com.example.code.rules

import com.example.code.model.Lottery
import com.example.code.model.LotteryResult
import com.example.code.model.WaitlistEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone
import kotlin.random.Random

// Lotteries that cover several campsites: creating, editing, drawing and what entrants see
class MultiCampsiteLotteryTest {

    private val zone = TimeZone.getTimeZone("America/Edmonton")

    private fun pickerDay(day: Int): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        utc.clear()
        utc.set(2026, Calendar.DECEMBER, day)
        return utc.timeInMillis
    }

    private fun localAt(day: Int, hour: Int, minute: Int = 0): Long {
        val cal = Calendar.getInstance(zone)
        cal.clear()
        cal.set(2026, Calendar.DECEMBER, day, hour, minute)
        return cal.timeInMillis
    }

    // Dec 1 2026, 10am local
    private val now = localAt(1, 10)

    private fun form(campsites: Set<String> = setOf("x", "y", "z")) = LotteryForm(
        campsiteIds = campsites,
        numWinners = "3",
        capacity = "10",
        registrationStart = pickerDay(2),
        registrationEnd = pickerDay(4),
        stayStart = pickerDay(20),
        stayEnd = pickerDay(22)
    )

    private fun ok(result: NewLotteryCheck): Lottery {
        assertTrue("expected Ok but was $result", result is NewLotteryCheck.Ok)
        return (result as NewLotteryCheck.Ok).lottery
    }

    // ---- creating ----

    @Test
    fun everyPickedCampsiteIsInTheLottery() {
        assertEquals(setOf("x", "y", "z"), ok(form().check(now, zone)).campsites.toSet())
    }

    @Test
    fun blankAndRepeatedCampsitesAreDropped() {
        val lottery = ok(newLottery(listOf("x", "", "x", "y"), "1", "", pickerDay(2), pickerDay(4),
            null, null, now, zone, stayStart = pickerDay(20), stayEnd = pickerDay(20)))
        assertEquals(listOf("x", "y"), lottery.campsites)
    }

    @Test
    fun aLotteryNeedsAtLeastOneCampsite() {
        val result = form(emptySet()).check(now, zone)
        assertEquals(NewLotteryCheck.Problem("Pick at least one campsite"), result)
    }

    // ---- the shared stay ----

    @Test
    fun stayIsFreeWhenNoPickedCampsiteIsBooked() {
        assertNull(stayClash(pickerDay(20), pickerDay(22),
            mapOf("x" to setOf(pickerDay(19)), "y" to setOf(pickerDay(23)))))
    }

    @Test
    fun stayClashesWhenAnyPickedCampsiteIsBooked() {
        assertEquals(
            "Pine Hollow is already booked on some of the stay nights",
            stayClash(pickerDay(20), pickerDay(22),
                mapOf("x" to emptySet(), "y" to setOf(pickerDay(21))), mapOf("y" to "Pine Hollow"))
        )
    }

    @Test
    fun campsitesInAnUndrawnLotteryCantBePicked() {
        val running = Lottery(id = "a", campsites = listOf("x", "y"))
        val other = Lottery(id = "b", campsites = listOf("z"))
        assertEquals(setOf("x", "y", "z"), campsitesInRunningLotteries(listOf(running, other)))
    }

    @Test
    fun theLotteryBeingEditedKeepsItsCampsites() {
        val editing = Lottery(id = "a", campsites = listOf("x", "y"))
        assertTrue(campsitesInRunningLotteries(listOf(editing), editingId = "a").isEmpty())
    }

    @Test
    fun drawnLotteriesFreeTheirCampsites() {
        val drawn = Lottery(id = "a", campsites = listOf("x"))
        assertTrue(campsitesInRunningLotteries(listOf(drawn), drawnIds = setOf("a")).isEmpty())
    }

    // ---- editing ----

    @Test
    fun lotteryCanBeEditedUntilRegistrationCloses() {
        val lottery = ok(form().check(now, zone))
        assertTrue(canEditLottery(lottery, now))
        assertFalse(canEditLottery(lottery, lottery.closeDate))
    }

    @Test
    fun savedLotteryFillsTheFormWithTheSameValues() {
        val original = form()
        val lottery = ok(original.check(now, zone))
        assertEquals(original, lotteryFormFrom(lottery, zone))
    }

    @Test
    fun formWithExactTimesComesBackTheSame() {
        val original = form().copy(
            registrationStartTime = 9 * 60 + 30,
            registrationEndTime = 17 * 60,
            bookingStart = pickerDay(5),
            bookingEnd = pickerDay(8),
            bookingEndTime = 12 * 60
        )
        val lottery = ok(original.check(now, zone))
        assertEquals(original, lotteryFormFrom(lottery, zone))
    }

    @Test
    fun bookingWithoutTimesComesBackTheSame() {
        val original = form().copy(bookingStart = pickerDay(5), bookingEnd = pickerDay(8))
        assertEquals(original, lotteryFormFrom(ok(original.check(now, zone)), zone))
    }

    @Test
    fun checkingAnUnchangedFormGivesTheSameLottery() {
        val lottery = ok(form().check(now, zone))
        assertEquals(lottery, ok(lotteryFormFrom(lottery, zone).check(now, zone)))
    }

    @Test
    fun editKeepsTheIdAndAnOpenDateThatHasPassed() {
        val original = Lottery(id = "lot1", openDate = now - 1000, closeDate = now + 1000)
        val edited = Lottery(openDate = now, closeDate = now + 5000)
        val saved = applyLotteryEdit(original, edited, now)
        assertEquals("lot1", saved.id)
        assertEquals(now - 1000, saved.openDate)
        assertEquals(now + 5000, saved.closeDate)
    }

    @Test
    fun editCanMoveAnOpenDateThatHasntComeYet() {
        val original = Lottery(id = "lot1", openDate = now + 1000, closeDate = now + 9000)
        val edited = Lottery(openDate = now + 5000, closeDate = now + 9000)
        assertEquals(now + 5000, applyLotteryEdit(original, edited, now).openDate)
    }

    // ---- drawing ----

    @Test
    fun winnersAreSharedEvenlyBetweenCampsites() {
        val winners = (1..7).map { "w$it" }
        val assigned = assignCampsites(winners, listOf("x", "y", "z"), Random(4))
        assertEquals(winners.toSet(), assigned.keys)
        val counts = assigned.values.groupingBy { it }.eachCount().values.sorted()
        assertEquals(listOf(2, 2, 3), counts)
    }

    @Test
    fun fewerWinnersThanCampsitesEachGetADifferentOne() {
        val assigned = assignCampsites(listOf("a", "b"), listOf("x", "y", "z"), Random(1))
        assertEquals(2, assigned.values.toSet().size)
    }

    @Test
    fun singleCampsiteLotteryGivesEveryoneThatCampsite() {
        assertEquals(mapOf("a" to "x", "b" to "x"), assignCampsites(listOf("a", "b"), listOf("x")))
    }

    @Test
    fun noCampsitesMeansNoAssignment() {
        assertTrue(assignCampsites(listOf("a"), emptyList()).isEmpty())
    }

    @Test
    fun onlyWinnersAreGivenACampsite() {
        val entries = listOf(WaitlistEntry("a", "lot1", "A"), WaitlistEntry("b", "lot1", "B"))
        val results = buildResults("lot1", entries, listOf("a"), 900L, mapOf("a" to "y"))
        assertEquals("y", results.single { it.deviceId == "a" }.campsiteId)
        assertEquals("", results.single { it.deviceId == "b" }.campsiteId)
    }

    // ---- what the entrant sees ----

    private val drawnLottery = Lottery(id = "lot1", campsites = listOf("x", "y"), openDate = 0L, closeDate = 1L)
    private val wonY = LotteryResult(lotteryId = "lot1", deviceId = "a", won = true, campsiteId = "y")

    @Test
    fun winnerCanReserveAtTheirOwnCampsite() {
        assertEquals(EntrantLotteryStatus.WON,
            entrantLotteryStatus(now, drawnLottery, true, wonY, null, campsiteId = "y"))
    }

    @Test
    fun winnerLookingAtAnotherCampsiteIsSentToTheirs() {
        assertEquals(EntrantLotteryStatus.WON_ELSEWHERE,
            entrantLotteryStatus(now, drawnLottery, true, wonY, null, campsiteId = "x"))
        assertEquals("GO TO YOUR CAMPSITE", lotteryButtonLabel(EntrantLotteryStatus.WON_ELSEWHERE))
        assertTrue(canPressLotteryButton(EntrantLotteryStatus.WON_ELSEWHERE))
    }

    @Test
    fun wonElsewhereMessageNamesTheCampsite() {
        assertEquals("You won! Your stay is at Pine Hollow",
            lotteryStatusMessage(EntrantLotteryStatus.WON_ELSEWHERE, drawnLottery, "Pine Hollow"))
    }

    @Test
    fun oldResultsWithoutACampsiteStillWinAnywhere() {
        val old = wonY.copy(campsiteId = "")
        assertEquals(EntrantLotteryStatus.WON,
            entrantLotteryStatus(now, drawnLottery, true, old, null, campsiteId = "x"))
    }

    @Test
    fun winNotificationNamesTheCampsite() {
        assertEquals(
            "You won the campsite lottery! Your stay is at Pine Hollow. Tap to reserve your nights.",
            lotteryWonMessage("Pine Hollow")
        )
        assertEquals("You won the campsite lottery!", lotteryWonMessage(""))
    }
}
