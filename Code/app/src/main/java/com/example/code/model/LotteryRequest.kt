package com.example.code.model

import com.google.firebase.firestore.DocumentId

/*
US 02.02.01 As a campsite owner, I want to create a lottery for my campsite

A lottery that includes other owners' campsites waits as a request until every one of those owners
accepts. It holds the lottery's settings flat, so the lottery can be made from it once everyone has
said yes. Stored in the "lotteryRequests" collection in Firestore.

Role: Model
*/

/** Where a lottery request is */
object LotteryRequestStatus {
    const val PENDING = "PENDING"
    const val ACCEPTED = "ACCEPTED"
    const val DECLINED = "DECLINED"
}

/**
 * A lottery waiting for the other campsite owners in it to accept
 *
 * @property id Firestore doc id
 * @property requesterId device id of the owner who set up the lottery
 * @property requesterName their name when they sent it
 * @property campsites ids of every campsite in the lottery, the requester's and the others'
 * @property campsiteOwners campsite id to the device id of its owner
 * @property campsiteNames campsite id to its name, for showing the request
 * @property ownersToAsk device ids of the other owners who have to accept
 * @property accepted device ids of the owners who have accepted so far
 * @property declinedBy device id of the owner who declined, empty if nobody has
 * @property status PENDING, ACCEPTED or DECLINED from LotteryRequestStatus
 * @property lotteryId id of the lottery made once everyone accepted, empty until then
 * @property createdAt when the request was sent, in epoch milliseconds
 * The rest are the lottery's settings, the same as on Lottery
 */
data class LotteryRequest(
    @DocumentId val id: String = "",
    val requesterId: String = "",
    val requesterName: String = "",
    val campsites: List<String> = emptyList(),
    val campsiteOwners: Map<String, String> = emptyMap(),
    val campsiteNames: Map<String, String> = emptyMap(),
    val ownersToAsk: List<String> = emptyList(),
    val accepted: List<String> = emptyList(),
    val declinedBy: String = "",
    val status: String = LotteryRequestStatus.PENDING,
    val lotteryId: String = "",
    val createdAt: Long = 0L,
    val numWinners: Int = 1,
    val capacity: Int = 0,
    val openDate: Long = 0L,
    val closeDate: Long = 0L,
    val bookingCloseDate: Long = 0L,
    val stayStartDate: Long = 0L,
    val stayEndDate: Long = 0L
)
