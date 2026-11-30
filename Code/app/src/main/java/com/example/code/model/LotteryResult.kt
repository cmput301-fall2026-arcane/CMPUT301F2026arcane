package com.example.code.model

/*
US 02.05.01 As a campsite owner, I want the system to automatically draw winners after the
registration period ends

A model class of one entrant's result in one lottery. This result holds the same data shape for all
results. A result is written for everyone on the waitlist so the winners and the losers both have
something to be told about. Stored in the "results" collection in Firestore.

Role: Model

Current Issues:
*/

/**
 * A single entrants outcome in a lottery. All entrants who have entered into the lottery
 * will be given a result, regardless if they are winners or not.
 *
 * @property lotteryId drawn lottery id
 * @property deviceId entrants device id of which the result belongs to
 * @property name entrants display name when the lottery drawn
 * @property won bool true if the entrant was picked as the winner
 * @property drawnAt when the draw was run at, in epoch milliseconds
 * @property notified bool true once the entrant has received the result
 * @property campsiteId for a winner, the one campsite in the lottery they can reserve at. Empty for
 * losers and for results drawn before lotteries could hold several campsites
 */
data class LotteryResult (
    val lotteryId: String = "",
    val deviceId: String = "",
    val name: String = "",
    val won: Boolean = false,
    val drawnAt: Long = 0L,
    val notified: Boolean = false,
    val campsiteId: String = ""
)
