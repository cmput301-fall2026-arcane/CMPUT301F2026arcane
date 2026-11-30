package com.example.code.ui.owner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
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
import com.example.code.logged_in_device
import com.example.code.logged_in_name
import com.example.code.model.LotteryRequest
import com.example.code.model.LotteryRequestStatus
import com.example.code.rules.cantAnswerRequest
import com.example.code.services.LotteryRequestService
import com.example.code.ui.navigation.BottomNavBar
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/* US 02.02.01 As a campsite owner, I want to create a lottery for my campsite

Shows a shared lottery request: who sent it, every campsite in it, the dates and settings, and who
has answered. An owner the request is waiting on can accept or decline it here
*/

/**
 * One shared lottery request, opened from its notification
 *
 * @param nav the app's main nav controller
 * @param requestId id of the request
 */
@Composable
fun LotteryRequestScreen(nav: NavController, requestId: String) {
    val service = remember { LotteryRequestService() }
    val scope = rememberCoroutineScope()
    var request by remember { mutableStateOf<LotteryRequest?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(requestId) {
        try {
            request = service.load(requestId)
            if (request == null) message = "This request no longer exists"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message = e.message ?: "Could not load the request"
        }
        loading = false
    }

    fun answer(accept: Boolean) {
        scope.launch {
            busy = true
            message = try {
                val updated = service.answer(requestId, logged_in_device, logged_in_name, accept)
                request = updated
                when {
                    !accept -> "You declined. The other owners have been told"
                    updated.status == LotteryRequestStatus.ACCEPTED ->
                        "Everyone has accepted, so the lottery is now set up"
                    else -> "Accepted. Waiting on the other owners"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.message ?: "Could not answer the request"
            }
            busy = false
        }
    }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text("Shared Lottery Request", color = Color.White, fontSize = 26.sp)
            Spacer(Modifier.height(16.dp))

            message?.let {
                Text(it, color = Color.White, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
            }

            val loaded = request
            when {
                loading -> CircularProgressIndicator(color = col.CampsiteCardOpen)
                loaded != null -> {
                    RequestCard(loaded)
                    val canAnswer = cantAnswerRequest(loaded, logged_in_device, System.currentTimeMillis()) == null
                    if (canAnswer) {
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OwnerButton(
                                label = "Accept",
                                onClick = { answer(true) },
                                enabled = !busy,
                                modifier = Modifier.weight(1f)
                            )
                            OwnerButton(
                                label = "Decline",
                                onClick = { answer(false) },
                                enabled = !busy,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
        BottomNavBar("notifications", nav)
    }
}

/**
 * Everything in the request
 */
@Composable
private fun RequestCard(request: LotteryRequest) {
    OwnerCard {
        Text(
            when (request.status) {
                LotteryRequestStatus.ACCEPTED -> "Accepted by everyone, the lottery is set up"
                LotteryRequestStatus.DECLINED -> "Declined, this lottery won't go ahead"
                else -> "Waiting on ${request.ownersToAsk.size - request.accepted.size} owner(s)"
            },
            color = col.HomeButtonText,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        CardLine("From: ${request.requesterName.ifBlank { "Another owner" }}")
        CardLine("Campsites:")
        request.campsites.forEach { id ->
            val name = request.campsiteNames[id] ?: "Unknown campsite"
            val owner = request.campsiteOwners[id]
            val note = when {
                owner == logged_in_device -> " (yours)"
                owner == request.requesterId -> ""
                owner in request.accepted -> " (accepted)"
                owner == request.declinedBy -> " (declined)"
                else -> " (waiting)"
            }
            CardLine("  • $name$note")
        }
        CardLine("Registration: ${dayTimeText(request.openDate)} – ${dayTimeText(request.closeDate)}")
        CardLine("Booking opens: when winners are drawn")
        CardLine(
            "Booking closes: " +
                    if (request.bookingCloseDate > 0L) dayTimeText(request.bookingCloseDate) else "no deadline"
        )
        if (request.stayStartDate > 0L) {
            CardLine("Stay: ${rangeText(request.stayStartDate, request.stayEndDate)}")
        }
        CardLine("Winners to draw: ${request.numWinners}")
        CardLine(if (request.capacity > 0) "Waitlist limit: ${request.capacity}" else "Waitlist limit: none")
        CardLine("Once running, every owner can change the timings, but not each other's campsites")
    }
}
