package com.example.code.model

/*
US 02.09.01 As a campsite owner, I want to view a list of entrants who have joined the waitlist
for my campsite lottery

This is a model class for one entrant's place in one lottery's waitlist. Every entrant was the same
data shape which are stored in the "waitlist" collection in Firestore. Alongside with the lottery id
and device id which are combined so that the entrant is unable to join the same lottery twice.
CampsiteWaitList creates, reads, and deletes these entries.

Role: Model

Current Issues:
- None known
*/

/**
 * One entrant's entru on the lottery's waitlist. The entry exists when they join up until they leave
 * the waitlist.
 *
 * @property deviceId device id of the entrant who joined the waitlist
 * @property lotteryId lottery id of the waitlist this entry is on
 * @property name entrant's display name when they joined the waitlist, which is visable to the owner
 * @property joinedAt when the entrant joined the waitlist (creation time of the entry), in epoch
 * milliseconds; the waitlist is sorted from oldest to newest

 * */
data class WaitlistEntry (
    val deviceId: String = "",
    val lotteryId: String = "",
    val name: String = "",
    val joinedAt: Long = 0L
)
