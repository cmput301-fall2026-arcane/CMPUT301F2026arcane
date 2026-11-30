package com.example.code.ui.owner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.code.col
import com.example.code.model.Lottery
import com.example.code.model.LotteryRequest
import com.example.code.model.LotteryResult
import com.example.code.repositories.LotteryRepository
import com.example.code.rules.bookingDeadline
import com.example.code.rules.canEditLottery
import com.example.code.rules.deadlineDayAndTime
import com.example.code.rules.validateBookingDeadline
import com.example.code.rules.canStartLottery
import com.example.code.repositories.CampsiteRepository
import com.example.code.services.loadCampsiteNow
import com.example.code.rules.canStopLottery
import com.example.code.rules.lotteryStatus
import com.example.code.services.CampsiteWaitlist
import com.example.code.services.DrawOutcome
import com.example.code.services.LotteryDraw
import com.example.code.services.LotteryRequestService
import com.example.code.services.LotteryService
import com.example.code.ui.navigation.BottomNavBar
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/* US 02.02.01 As a campsite owner, I want to create a lottery for my campsite
US 02.04.04 As a campsite owner, I want to set a booking period
US 02.05.01 As a campsite owner, I want the system to automatically draw winners after the
registration period ends

Lottery settings for one campsite. Shows the lottery the campsite is in, with every campsite in it,
and lets the owner edit the lottery as a whole while registration is open, or stop it early, which
closes registration and draws the winners straight away with LotteryDraw. New lotteries are made
from the campsite list with "+ Lottery", since one lottery can cover several campsites
*/

/**
 * Starts, shows and stops the lottery for one of the owner's campsites
 *
 * @param nav the app's main nav controller
 * @param campsiteId id of the campsite
 */
@Composable
fun OwnerLotteryScreen(nav: NavController, campsiteId: String) {
    val lotteries = remember { LotteryRepository() }
    val service = remember { LotteryService() }
    val draw = remember { LotteryDraw() }
    val waitlist = remember { CampsiteWaitlist() }
    val campsites = remember { CampsiteRepository() }
    val scope = rememberCoroutineScope()

    var refreshKey by remember { mutableStateOf(0) }   // bump to reload the lottery
    var loading by remember { mutableStateOf(true) }
    var latest by remember { mutableStateOf<Lottery?>(null) }
    var drawn by remember { mutableStateOf(false) }
    var entrants by remember { mutableStateOf(0) }
    var winners by remember { mutableStateOf<List<LotteryResult>>(emptyList()) }
    var campsiteNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var showStopConfirm by remember { mutableStateOf(false) }
    // the booking deadline being picked after the draw, null when the dialog is closed
    var deadlineEdit by remember { mutableStateOf<Pair<Long?, Int?>?>(null) }
    // a shared lottery request with this campsite that's still waiting on other owners
    var pendingRequest by remember { mutableStateOf<LotteryRequest?>(null) }

    LaunchedEffect(campsiteId, refreshKey) {
        pendingRequest = runCatching {
            LotteryRequestService().pending().firstOrNull { campsiteId in it.campsites }
        }.getOrNull()
    }

    LaunchedEffect(campsiteId, refreshKey) {
        loading = true
        try {
            val lottery = lotteries.lotteriesForCampsite(campsiteId).maxByOrNull { it.openDate }
            latest = lottery
            if (lottery == null) {
                drawn = false
                entrants = 0
                winners = emptyList()
            } else {
                // the same call the entrant screens make, so a lottery past its close date is drawn
                // here too. It also tells us whether the lottery has been drawn already
                drawn = when (draw.runDrawIfDue(lottery)) {
                    is DrawOutcome.Success, DrawOutcome.NoEntrants, DrawOutcome.AlreadyDrawn -> true
                    else -> false
                }
                entrants = waitlist.getEntriesForLottery(lottery.id).distinctBy { it.deviceId }.size
                winners = if (drawn) draw.getWinners(lottery.id) else emptyList()
                campsiteNames = lottery.campsites.associateWith { id ->
                    campsites.loadCampsiteNow(id)?.name ?: "Unknown campsite"
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message = e.message ?: "Could not load the lottery"
        }
        loading = false
    }

    fun stopLottery() {
        val lottery = latest ?: return
        scope.launch {
            busy = true
            message = try {
                val closed = service.closeRegistration(lottery)
                when (val outcome = draw.runDrawIfDue(closed)) {
                    is DrawOutcome.Success ->
                        "Lottery stopped. ${outcome.winners.size} of ${outcome.entrants} entrants won"
                    DrawOutcome.NoEntrants -> "Lottery stopped. No one entered, so there are no winners"
                    DrawOutcome.AlreadyDrawn -> "This lottery has already been drawn"
                    DrawOutcome.NotDue -> "Could not stop the lottery. Try again"
                    is DrawOutcome.Failure -> outcome.message
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.message ?: "Could not stop the lottery"
            }
            busy = false
            refreshKey++
        }
    }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text("Lottery Settings", color = Color.White, fontSize = 26.sp)
            Spacer(Modifier.height(16.dp))

            message?.let {
                Text(it, color = Color.White, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
            }

            val lottery = latest
            when {
                loading -> CircularProgressIndicator(color = col.CampsiteCardOpen)
                else -> {
                    if (lottery != null) {
                        LotterySummaryCard(lottery, drawn, entrants, winners, campsiteNames)
                        Spacer(Modifier.height(12.dp))
                        if (canEditLottery(lottery, System.currentTimeMillis())) {
                            OwnerButton(
                                label = "Edit lottery (all its campsites)",
                                onClick = { nav.navigate("ownerEditLottery/${lottery.id}") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            // registration is over, but the winners' booking deadline can still move
                            OwnerButton(
                                label = "Change booking deadline",
                                onClick = { deadlineEdit = deadlineDayAndTime(lottery.bookingCloseDate) },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OwnerButton(
                                label = "View waitlist",
                                onClick = { nav.navigate("ownerWaitlist/$campsiteId") },
                                modifier = Modifier.weight(1f)
                            )
                            if (canStopLottery(lottery, drawn)) {
                                OwnerButton(
                                    label = "Stop & draw now",
                                    onClick = { showStopConfirm = true },
                                    enabled = !busy,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                    }

                    pendingRequest?.let { request ->
                        CardLine(
                            "A shared lottery with this campsite is waiting on " +
                                    "${request.ownersToAsk.size - request.accepted.size} other owner(s) to accept"
                        )
                        OwnerButton(
                            label = "View request",
                            onClick = { nav.navigate("lotteryRequest/${request.id}") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                    if (canStartLottery(lottery, drawn) && pendingRequest == null) {
                        CardLine(
                            if (lottery == null) "This campsite isn't in a lottery yet."
                            else "This lottery's winners have been drawn."
                        )
                        Text(
                            "To start a lottery, go to Your Campsites and tap + Lottery",
                            color = Color.White
                        )
                    }
                }
            }
        }
        BottomNavBar("campOwnerHome", nav)
    }

    deadlineEdit?.let { (day, time) ->
        val lottery = latest
        AlertDialog(
            onDismissRequest = { deadlineEdit = null },
            title = { Text("Booking deadline") },
            text = {
                OwnerCard {
                    BookingDeadlinePicker(
                        day = day,
                        time = time,
                        enabled = true,
                        onChange = { newDay, newTime -> deadlineEdit = newDay to newTime }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (lottery == null) return@TextButton
                    val now = System.currentTimeMillis()
                    val deadline = bookingDeadline(day, time)
                    val problem = validateBookingDeadline(lottery.closeDate, deadline, now)
                    deadlineEdit = null
                    if (problem != null) {
                        message = problem
                        return@TextButton
                    }
                    scope.launch {
                        busy = true
                        message = try {
                            service.updateBookingDeadline(lottery.id, deadline)
                            if (deadline == 0L) "Booking no longer has a deadline"
                            else "Booking now closes ${dayTimeText(deadline)}"
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            e.message ?: "Could not change the deadline"
                        }
                        busy = false
                        refreshKey++
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { deadlineEdit = null }) { Text("Cancel") }
            }
        )
    }

    if (showStopConfirm) {
        AlertDialog(
            onDismissRequest = { showStopConfirm = false },
            title = { Text("Stop this lottery?") },
            text = {
                Text("Registration closes now and the winners are drawn straight away. This can't be undone.")
            },
            confirmButton = {
                TextButton(onClick = { showStopConfirm = false; stopLottery() }) { Text("Stop & draw") }
            },
            dismissButton = {
                TextButton(onClick = { showStopConfirm = false }) { Text("Keep it running") }
            }
        )
    }
}

/**
 * Where the campsite's newest lottery stands
 */
@Composable
private fun LotterySummaryCard(
    lottery: Lottery,
    drawn: Boolean,
    entrants: Int,
    winners: List<LotteryResult>,
    campsiteNames: Map<String, String>
) {
    val now = System.currentTimeMillis()
    OwnerCard {
        Text(
            lotteryStatus(
                now, lottery.openDate, lottery.closeDate,
                lottery.bookingOpenDate, lottery.bookingCloseDate, drawn
            ),
            color = col.HomeButtonText,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        CardLine("Campsites: " + lottery.campsites.joinToString { campsiteNames[it] ?: "..." })
        CardLine("Registration: ${dayTimeText(lottery.openDate)} – ${dayTimeText(lottery.closeDate)}")
        // lotteries made before booking opened at the draw can still have their own open time
        val bookingOpens =
            if (lottery.bookingOpenDate > 0L) dayTimeText(lottery.bookingOpenDate) else "when winners are drawn"
        val bookingCloses =
            if (lottery.bookingCloseDate > 0L) dayTimeText(lottery.bookingCloseDate) else "no deadline"
        CardLine("Booking opens: $bookingOpens")
        CardLine("Booking closes: $bookingCloses")
        if (lottery.stayStartDate > 0L) {
            CardLine("Stay: ${rangeText(lottery.stayStartDate, lottery.stayEndDate)}")
        }
        CardLine("Winners to draw: ${lottery.numWinners}")
        CardLine(
            if (lottery.capacity > 0) "Entrants: $entrants / ${lottery.capacity}"
            else "Entrants: $entrants"
        )
        if (drawn) {
            Spacer(Modifier.height(8.dp))
            CardLine(
                if (winners.isEmpty()) "No winners were drawn"
                else "Winners: " + winners.joinToString { winner ->
                    val name = winner.name.ifEmpty { "Unnamed entrant" }
                    val site = campsiteNames[winner.campsiteId]
                    if (site != null && lottery.campsites.size > 1) "$name ($site)" else name
                }
            )
        }
    }
}
