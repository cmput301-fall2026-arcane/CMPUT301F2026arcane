package com.example.code.rules

import com.example.code.model.Campsite
import com.example.code.model.Lottery
import com.example.code.model.LotteryRequest
import com.example.code.model.LotteryRequestStatus

/* US 02.02.01 As a campsite owner, I want to create a lottery for my campsite

A lottery can include other owners' campsites. Those owners are sent a request and the lottery is
only made once all of them accept. One decline cancels the whole request. No Firestore calls so
they can be unit tested
*/

/**
 * The owners, other than the one setting up the lottery, whose campsites are in it
 *
 * @param campsiteIds the picked campsites
 * @param ownerOf campsite id to its owner's device id
 * @param requesterId the owner setting up the lottery
 * @return the other owners, each once
 */
fun ownersToAsk(campsiteIds: Collection<String>, ownerOf: Map<String, String>, requesterId: String): List<String> {
    return campsiteIds.mapNotNull { ownerOf[it] }
        .filter { it.isNotEmpty() && it != requesterId }
        .distinct()
}

/**
 * Checks the campsites picked for a new lottery. The owner has to include one of their own, since
 * they reach the lottery afterwards through their campsite's tools
 *
 * @param campsiteIds the picked campsites
 * @param ownerOf campsite id to its owner's device id
 * @param requesterId the owner setting up the lottery
 * @return null if fine, otherwise what is wrong
 */
fun validateRequestCampsites(
    campsiteIds: Collection<String>,
    ownerOf: Map<String, String>,
    requesterId: String
): String? {
    if (campsiteIds.isEmpty()) return "Pick at least one campsite"
    if (campsiteIds.none { ownerOf[it] == requesterId }) return "Include at least one of your own campsites"
    return null
}

/**
 * Builds the request to send for a lottery that includes other owners' campsites
 *
 * @param lottery the checked lottery from the form
 * @param campsites every campsite that could be in it, used for owners and names
 * @param requesterId the owner sending it
 * @param requesterName their name
 * @param now the current time
 * @return the request, not saved yet
 */
fun lotteryRequest(
    lottery: Lottery,
    campsites: List<Campsite>,
    requesterId: String,
    requesterName: String,
    now: Long
): LotteryRequest {
    val picked = campsites.filter { it.id in lottery.campsites }
    val owners = picked.associate { it.id to it.ownerId }
    return LotteryRequest(
        requesterId = requesterId,
        requesterName = requesterName,
        campsites = lottery.campsites,
        campsiteOwners = owners,
        campsiteNames = picked.associate { it.id to it.name },
        ownersToAsk = ownersToAsk(lottery.campsites, owners, requesterId),
        createdAt = now,
        numWinners = lottery.numWinners,
        capacity = lottery.capacity,
        openDate = lottery.openDate,
        closeDate = lottery.closeDate,
        bookingCloseDate = lottery.bookingCloseDate,
        stayStartDate = lottery.stayStartDate,
        stayEndDate = lottery.stayEndDate
    )
}

/**
 * Why an owner can't answer a request right now, or null if they can
 *
 * @param request the request
 * @param ownerId the owner answering
 * @param now the current time
 * @return what stops them, or null
 */
fun cantAnswerRequest(request: LotteryRequest, ownerId: String, now: Long): String? {
    return when {
        request.status == LotteryRequestStatus.DECLINED -> "This request was declined"
        request.status == LotteryRequestStatus.ACCEPTED -> "This lottery has already started"
        ownerId !in request.ownersToAsk -> "This request isn't waiting on you"
        ownerId in request.accepted -> "You've already accepted this request"
        now >= request.closeDate -> "Registration for this lottery has already closed"
        else -> null
    }
}

/**
 * Records an owner's answer. A decline cancels the whole request, and the last acceptance makes
 * it ACCEPTED so the lottery can be made. A request that can't be answered comes back unchanged
 *
 * @param request the request
 * @param ownerId the owner answering
 * @param accept true to accept, false to decline
 * @param now the current time
 * @return the updated request
 */
fun answerRequest(request: LotteryRequest, ownerId: String, accept: Boolean, now: Long): LotteryRequest {
    if (cantAnswerRequest(request, ownerId, now) != null) return request
    if (!accept) return request.copy(status = LotteryRequestStatus.DECLINED, declinedBy = ownerId)
    val accepted = request.accepted + ownerId
    val everyone = request.ownersToAsk.all { it in accepted }
    return request.copy(
        accepted = accepted,
        status = if (everyone) LotteryRequestStatus.ACCEPTED else LotteryRequestStatus.PENDING
    )
}

/**
 * The lottery to make once everyone has accepted. If registration was meant to open while the
 * request was waiting, it opens now instead
 *
 * @param request the accepted request
 * @param now the current time
 * @return the lottery to save
 */
fun lotteryFromRequest(request: LotteryRequest, now: Long): Lottery {
    return Lottery(
        campsites = request.campsites,
        numWinners = request.numWinners,
        capacity = request.capacity,
        openDate = maxOf(request.openDate, now),
        closeDate = request.closeDate,
        bookingCloseDate = request.bookingCloseDate,
        stayStartDate = request.stayStartDate,
        stayEndDate = request.stayEndDate
    )
}

/**
 * The text the other owners get when a request is sent
 *
 * @param request the request
 * @param ownerId the owner being asked
 * @return the notification text, naming that owner's campsites
 */
fun lotteryRequestMessage(request: LotteryRequest, ownerId: String): String {
    val theirs = request.campsites.filter { request.campsiteOwners[it] == ownerId }
        .joinToString { request.campsiteNames[it] ?: "your campsite" }
    val who = request.requesterName.ifBlank { "Another owner" }
    return "$who wants to include $theirs in a shared lottery. Tap to accept or decline."
}

/**
 * Whether a campsite's tick box can be changed on the lottery form
 *
 * When creating, any campsite not already in a lottery or request can be ticked. When editing, an
 * owner can only add or remove their own campsites: other owners' campsites in the lottery stay
 * in, and adding someone else's would need a new request
 *
 * @param campsite the campsite
 * @param me the owner using the form
 * @param editing true if editing an existing lottery
 * @param unavailable ids of campsites in another running lottery or pending request
 * @return true if the tick box can be changed
 */
fun canToggleCampsite(campsite: Campsite, me: String, editing: Boolean, unavailable: Set<String>): Boolean {
    if (campsite.id in unavailable) return false
    return !editing || campsite.ownerId == me
}

/**
 * Whether a campsite is listed on the lottery form at all. When editing, other owners' campsites
 * are only listed if they're already in the lottery
 *
 * @param campsite the campsite
 * @param me the owner using the form
 * @param editing true if editing an existing lottery
 * @param inThisLottery ids of the campsites in the lottery being edited
 * @return true if it should be listed
 */
fun showCampsiteOnForm(campsite: Campsite, me: String, editing: Boolean, inThisLottery: Set<String>): Boolean {
    return !editing || campsite.ownerId == me || campsite.id in inThisLottery
}
