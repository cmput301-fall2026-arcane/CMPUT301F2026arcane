package com.example.code.rules

import com.example.code.model.Lottery
import com.example.code.model.LotteryResult
import com.example.code.model.WaitlistEntry
import kotlin.random.Random

/* US 02.05.01 As a campsite owner, I want the system to automatically draw winners after the
registration period ends

Checks for the draw. No Firestore calls so they can be unit tested
*/

/**
 * Builds a result for every entrant, marking the ones that were drawn as winners
 *
 * @param lotteryId id of the lottery that was drawn
 * @param entries everyone on the waitlist
 * @param winnerIds device ids of the entrants that won
 * @param drawnAt the time the draw ran
 * @return a result for every entrant
 */
fun buildResults(
    lotteryId: String,
    entries: List<WaitlistEntry>,
    winnerIds: List<String>,
    drawnAt: Long,
    assignedCampsites: Map<String, String> = emptyMap()
): List<LotteryResult> {
    val won = winnerIds.toSet()
    return entries.map {
        val winner = won.contains(it.deviceId)
        LotteryResult(
            lotteryId = lotteryId,
            deviceId = it.deviceId,
            name = it.name,
            won = winner,
            drawnAt = drawnAt,
            campsiteId = if (winner) assignedCampsites[it.deviceId] ?: "" else ""
        )
    }
}

/**
 * Gives each winner one of the lottery's campsites to reserve at. The campsites are shuffled and
 * then dealt out in turn, so they are shared as evenly as possible and which campsite gets an
 * extra winner is random
 *
 * @param winnerIds device ids of the winners, already in random order from the draw
 * @param campsiteIds the lottery's campsites
 * @param random source of randomness, replaceable in tests
 * @return winner device id to the campsite id they can reserve at, empty if there are no campsites
 */
fun assignCampsites(
    winnerIds: List<String>,
    campsiteIds: List<String>,
    random: Random = Random.Default
): Map<String, String> {
    val campsites = campsiteIds.filter { it.isNotEmpty() }.distinct().shuffled(random)
    if (campsites.isEmpty()) return emptyMap()
    return winnerIds.withIndex().associate { (i, id) -> id to campsites[i % campsites.size] }
}

/**
 * Builds the document id for a result. Using the lottery and the device id together stops an
 * entrant from holding two results in the same lottery
 *
 * @param lotteryId id of the lottery
 * @param deviceId device id of the entrant
 * @return the document id for the result
 */
fun resultId(lotteryId: String, deviceId: String): String {
    return "${lotteryId}_$deviceId"
}

/**
 * Randomly selects up to numWinners distinct entrants from the waitlist.
 * If there are fewer entrants than winners, everyone wins
 *
 * @param lottery the lottery being drawn
 * @param entries the waitlist entries for the lottery
 * @param random source of randomness, replaceable in tests
 *
 * @return the winning entries
 */
fun drawWinners(
    lottery: Lottery,
    entries: List<WaitlistEntry>,
    random: Random = Random.Default
): List<WaitlistEntry> {
    return entries
        .filter { it.lotteryId == lottery.id }
        .distinctBy { it.deviceId }
        .shuffled(random)
        .take(lottery.numWinners)
}