package com.example.code.model

import com.google.firebase.firestore.DocumentId

/*
Model class for lottery listings. All lotteries will hold the same data shape, where the Owner will
be able to build it. The LotteryRepository will save it there from Firestore which will then be
listed on the screen whether or no there is a lottery at that campsite.

Role: Model

Current Issues:
*/

/**
 * A lottery listing registered by an owner. A lottery can contain multiple campsites
 *
 * @param id Firestore doc id
 * @param campsites list of campsite ids
 * @param numWinners number of winners
 * @param openDate date the lottery opens
 * @param closeDate date the lottery closes
 * @param stayStartDate first night of the stay being given away, UTC midnight millis. 0 if none
 * @param stayEndDate last night of the stay being given away, UTC midnight millis. 0 if none
 */
data class Lottery(
    @DocumentId val id: String = "",
    val campsites: List<String> = emptyList(),
    val numWinners: Int = 1,
    val openDate: Long = System.currentTimeMillis(),
    val closeDate: Long = System.currentTimeMillis() + 24 * 60 * 60 * 1000,
    val bookingOpenDate: Long = 0L,
    val bookingCloseDate: Long = 0L,
    val capacity: Int = 0,
    val stayStartDate: Long = 0L,
    val stayEndDate: Long = 0L,

) {
    val createdAt: Long = System.currentTimeMillis()
    val winners: List<String> = emptyList()
    val drawnAt: Long? = null

    val isDrawn: Boolean get() = drawnAt != null
}