package com.example.code.services

import com.example.code.logged_in_device
import com.example.code.logged_in_name
import com.example.code.model.Campsite
import com.example.code.model.Lottery
import com.example.code.model.LotteryResult
import com.example.code.model.Reservation
import com.example.code.model.User
import com.example.code.repositories.CampsiteRepository
import com.example.code.repositories.LotteryRepository
import com.example.code.repositories.ReservationRepository
import com.example.code.rules.EntrantLotteryStatus
import com.example.code.rules.entrantLotteryStatus
import com.example.code.rules.isDrawDue
import com.example.code.rules.isWaitlistFull
import com.example.code.rules.myLotteryOrder
import com.example.code.rules.pickLotteryForCampsite
import com.example.code.rules.reservationId
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import com.example.code.rules.canReserveNow

/* US 01.01.06 As an entrant, I want to join an active lottery from the campsite details screen
US 01.02.01 As an entrant, I want to join the waiting list for a campsite lottery
US 01.02.02 As an entrant, I want to leave the waiting list for a campsite lottery

Puts the lottery pieces together for the entrant screens: finds the right lottery, runs the draw
if it's due, works out the entrant's status, and enters, leaves or reserves. The Firestore work is
done by LotteryRepository, ReservationRepository, CampsiteWaitlist and LotteryDraw
*/

/**
 * The signed in entrant, built from the login details stored in MainActivity
 */
fun currentEntrant(): User = User(deviceId = logged_in_device, name = logged_in_name)

/**
 * Where the entrant stands with the lottery shown on a campsite's details screen
 *
 * @property lottery the lottery shown, or null if the campsite isn't in one
 * @property status the entrant's status in it
 * @property reservation the entrant's reservation from it, or null
 * @property campsites every campsite in the lottery, so the entrant can see what they could win
 * @property wonCampsite the campsite the entrant was given to reserve at, if they won
 */
data class CampsiteLotteryState(
    val lottery: Lottery?,
    val status: EntrantLotteryStatus,
    val reservation: Reservation?,
    val campsites: List<Campsite> = emptyList(),
    val wonCampsite: Campsite? = null
)

/**
 * One row on the "Your Active Lotteries and Waitlists" screen
 *
 * @property lottery the lottery the entrant entered
 * @property campsite the campsite to show for it, or null if it couldn't be loaded
 * @property status the entrant's status in it
 * @property reservation the entrant's reservation from it, or null
 * @property campsiteNames names of every campsite in the lottery
 */
data class MyLotteryRow(
    val lottery: Lottery,
    val campsite: Campsite?,
    val status: EntrantLotteryStatus,
    val reservation: Reservation?,
    val campsiteNames: List<String> = emptyList()
)

/**
 * The lottery actions available to an entrant
 */
class EntrantLotteries(
    private val lotteries: LotteryRepository = LotteryRepository(),
    private val reservations: ReservationRepository = ReservationRepository(),
    private val campsites: CampsiteRepository = CampsiteRepository(),
    private val waitlist: CampsiteWaitlist = CampsiteWaitlist(),
    private val draw: LotteryDraw = LotteryDraw(),
    private val notifications: NotificationService = NotificationService(),
) {
    /**
     * Works out which lottery to show on a campsite's details screen and where the entrant stands
     *
     * @param campsiteId id of the campsite being viewed
     * @param entrant the signed in entrant
     * @return the lottery and the entrant's status in it
     */
    suspend fun stateForCampsite(campsiteId: String, entrant: User): CampsiteLotteryState {
        val now = System.currentTimeMillis()
        val joinedIds = lotteries.myEntries(entrant.deviceId).map { it.lotteryId }.toSet()
        val resultIds = lotteries.myResults(entrant.deviceId).map { it.lotteryId }.toSet()
        val lottery = pickLotteryForCampsite(
            lotteries.lotteriesForCampsite(campsiteId), now, joinedIds + resultIds
        ) ?: return CampsiteLotteryState(null, EntrantLotteryStatus.NO_LOTTERY, null)

        drawIfDue(lottery, now)
        val result = myResult(lottery.id, entrant.deviceId)
        val reservation = myReservation(lottery.id, entrant.deviceId)
        val status = entrantLotteryStatus(
            now, lottery, lottery.id in joinedIds, result, reservation, campsiteId
        )
        val inLottery = lottery.campsites.mapNotNull { campsites.loadCampsiteNow(it) }
        val wonId = result?.takeIf { it.won }?.campsiteId?.takeIf { it.isNotEmpty() }
        val won = wonId?.let { id -> inLottery.find { it.id == id } ?: campsites.loadCampsiteNow(id) }
        return CampsiteLotteryState(lottery, status, reservation, inLottery, won)
    }

    /**
     * Loads every lottery the entrant has entered for the lotteries screen, wins first
     *
     * @param entrant the signed in entrant
     * @return one row per lottery
     */
    suspend fun myLotteries(entrant: User): List<MyLotteryRow> {
        if (entrant.deviceId.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        val entered = lotteries.loadLotteries(lotteries.myEntries(entrant.deviceId).map { it.lotteryId })
        entered.forEach { drawIfDue(it, now) }

        // load these after drawing so new results are included
        val results = lotteries.myResults(entrant.deviceId).associateBy { it.lotteryId }
        val myReservations = reservations.myReservations(entrant.deviceId).associateBy { it.lotteryId }

        return entered.map { lottery ->
            val reservation = myReservations[lottery.id]
            val result = results[lottery.id]
            val inLottery = lottery.campsites.mapNotNull { campsites.loadCampsiteNow(it) }
            // show the booked campsite, then the one they won, otherwise the lottery's first one
            val campsiteId = reservation?.campsiteId
                ?: result?.takeIf { it.won }?.campsiteId?.takeIf { it.isNotEmpty() }
                ?: lottery.campsites.firstOrNull()
            MyLotteryRow(
                lottery = lottery,
                campsite = inLottery.find { it.id == campsiteId }
                    ?: campsiteId?.let { campsites.loadCampsiteNow(it) },
                status = entrantLotteryStatus(now, lottery, true, result, reservation, campsiteId),
                reservation = reservation,
                campsiteNames = inLottery.map { it.name }
            )
        }.sortedBy { myLotteryOrder(it.status) }
    }

    /**
     * Enters the entrant into a lottery by adding them to its waitlist. A lottery with a waitlist
     * limit is checked against its current entrants first
     */
    suspend fun enter(lottery: Lottery, entrant: User): JoinResult {
        if (lottery.capacity > 0) {
            val count = waitlist.getEntriesForLottery(lottery.id).distinctBy { it.deviceId }.size
            if (isWaitlistFull(count, lottery.capacity)) return JoinResult.WaitlistFull
        }
        return suspendCancellableCoroutine { cont ->
            waitlist.joinWaitlist(entrant, lottery.id, lottery.openDate, lottery.closeDate) {
                if (cont.isActive) cont.resume(it)
            }
        }
    }

    /**
     * Takes the entrant out of a lottery's waitlist. Not allowed once the draw has happened
     */
    suspend fun leave(lottery: Lottery, entrant: User): LeaveResult =
        suspendCancellableCoroutine { cont ->
            waitlist.leaveWaitlist(entrant, lottery.id, lottery.isDrawn) {
                if (cont.isActive) cont.resume(it)
            }
        }

    /**
     * Books a campsite for a lottery winner and notifies them it is confirmed
     *
     * @return the saved reservation
     */
    suspend fun reserve(
        entrant: User,
        lottery: Lottery,
        campsite: Campsite,
        startDate: Long,
        endDate: Long
    ): Reservation {
        // a winner can only book the campsite the draw gave them
        val assigned = myResult(lottery.id, entrant.deviceId)?.campsiteId ?: ""
        if (assigned.isNotEmpty() && assigned != campsite.id) {
            throw IllegalStateException("Your stay from this lottery is at a different campsite")
        }
        val reservation = reservations.reserve(entrant, lottery.id, campsite, startDate, endDate)
        // the booking is saved either way, so a failed notification doesn't fail it
        runCatching { notifications.sendReservationConfirmation(reservation) }
        return reservation
    }

    private suspend fun drawIfDue(lottery: Lottery, now: Long) {
        if (isDrawDue(now, lottery.closeDate, lottery.isDrawn)) {
            // LotteryDraw checks again in Firestore, so two phones drawing at once is safe
            runCatching { draw.runDrawIfDue(lottery) }
        }
    }

    private suspend fun myResult(lotteryId: String, deviceId: String): LotteryResult? {
        if (deviceId.isEmpty()) return null
        return runCatching { draw.getMyResult(lotteryId, deviceId) }.getOrNull()
    }

    private suspend fun myReservation(lotteryId: String, deviceId: String): Reservation? {
        if (deviceId.isEmpty()) return null
        return reservations.loadReservation(reservationId(lotteryId, deviceId))
    }
}

/**
 * Loads one campsite and waits for it, for code that runs in a coroutine
 *
 * @param id the campsite's id
 * @return the campsite, or null if it doesn't exist or couldn't be loaded
 */
suspend fun CampsiteRepository.loadCampsiteNow(id: String): Campsite? =
    suspendCancellableCoroutine { cont ->
        loadCampsite(
            id = id,
            onDone = { if (cont.isActive) cont.resume(it) },
            onError = { if (cont.isActive) cont.resume(null) }
        )
    }

/**
 * A message to show after trying to enter a lottery
 */
fun joinMessage(result: JoinResult): String {
    return when (result) {
        JoinResult.Success -> "You're entered in the lottery!"
        JoinResult.AlreadyJoined -> "You're already entered in this lottery"
        JoinResult.RegistrationClosed -> "Registration for this lottery is closed"
        JoinResult.WaitlistFull -> "This lottery is full"
        is JoinResult.Failure ->
            if (logged_in_device.isEmpty()) "Sign in to enter lotteries" else result.message
    }
}

/**
 * A message to show after trying to leave a lottery
 */
fun leaveMessage(result: LeaveResult): String {
    return when (result) {
        LeaveResult.Success -> "You've left the lottery"
        LeaveResult.NotOnWaitlist -> "You weren't entered in this lottery"
        LeaveResult.DrawCompleted -> "The draw has already happened, so you can't leave now"
        is LeaveResult.Failure -> result.message
    }
}