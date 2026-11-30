package com.example.code.model

/*
A Model class for reservation made by a lottery winner. All reservations will hold the same data
shape. The ReservationRepository will save it there from Firestore and will be stored in the
"reservations" collection under reservationId(lotteryId, deviceId), so a winner can only hold
one reservation per lottery.

Role: Model

Current Issues:
*/

/**
 * A campsite booking made by an entrant who won its lottery
 *
 * @property id Firestore doc id, the same as reservationId(lotteryId, deviceId)
 * @property lotteryId id of the lottery the entrant won
 * @property campsiteId id of the booked campsite
 * @property campsiteName name of the campsite when it was booked, so lists don't need to load it
 * @property deviceId device id of the entrant who booked
 * @property startDate first night, as UTC midnight millis from the date picker
 * @property endDate last night, as UTC midnight millis from the date picker
 * @property createdAt when the reservation was made
 * @property cancelled true once the entrant has cancelled it
 */
data class Reservation(
    val id: String = "",
    val lotteryId: String = "",
    val campsiteId: String = "",
    val campsiteName: String = "",
    val deviceId: String = "",
    val startDate: Long = 0L,
    val endDate: Long = 0L,
    val createdAt: Long = 0L,
    val cancelled: Boolean = false,
    val rulesAccepted: Boolean = false
)