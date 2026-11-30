package com.example.code.rules

import com.example.code.model.Campsite
import com.example.code.model.Lottery
import com.example.code.ui.entrant.CampsiteListItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CampsiteDateFilterTest {

    private fun day(n: Int) = n * DAY_MILLIS

    private fun site(id: String, vararg stays: Pair<Long, Long>) =
        CampsiteListItem(Campsite(id = id, name = id), stays = stays.toList())

    private fun dates(start: Int, end: Int) = CampsiteFilters(startDate = day(start), endDate = day(end))

    @Test
    fun overlappingStaysMatch() {
        assertTrue(staysOverlap(day(10) to day(14), day(12), day(20)))
        assertTrue(staysOverlap(day(10) to day(14), day(5), day(10)))
        assertTrue(staysOverlap(day(10) to day(14), day(14), day(14)))
    }

    @Test
    fun separateStaysDontMatch() {
        assertFalse(staysOverlap(day(10) to day(14), day(15), day(20)))
        assertFalse(staysOverlap(day(10) to day(14), day(1), day(9)))
    }

    @Test
    fun dateFilterKeepsCampsitesWhoseLotteryCoversThoseNights() {
        val shown = filterCampsites(
            listOf(site("a", day(10) to day(14)), site("b", day(20) to day(22)), site("c")),
            "", dates(12, 13)
        )
        assertEquals(listOf("a"), shown.map { it.campsite.id })
    }

    @Test
    fun noDateFilterShowsCampsitesWithoutLotteries() {
        val shown = filterCampsites(listOf(site("a"), site("b", day(1) to day(2))), "")
        assertEquals(2, shown.size)
    }

    @Test
    fun singleDayPickMatchesWhenInsideAStay() {
        val filters = CampsiteFilters(startDate = day(11), endDate = null)
        assertEquals(1, filterCampsites(listOf(site("a", day(10) to day(14))), "", filters).size)
    }

    @Test
    fun staysAreGroupedByCampsiteAndOldLotteriesSkipped() {
        val stays = staysByCampsite(listOf(
            Lottery(id = "1", campsites = listOf("a"), stayStartDate = day(10), stayEndDate = day(12)),
            Lottery(id = "2", campsites = listOf("a", "b"), stayStartDate = day(20), stayEndDate = day(20)),
            Lottery(id = "3", campsites = listOf("c"))
        ))
        assertEquals(listOf(day(10) to day(12), day(20) to day(20)), stays["a"])
        assertEquals(listOf(day(20) to day(20)), stays["b"])
        assertFalse("c" in stays)
    }

    @Test
    fun stayWithMissingEndIsOneNight() {
        val stays = staysByCampsite(listOf(Lottery(campsites = listOf("a"), stayStartDate = day(5))))
        assertEquals(listOf(day(5) to day(5)), stays["a"])
    }
}
