package com.example.code.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.code.col
import com.example.code.logged_in_device
import com.example.code.logged_in_name
import com.example.code.model.Notification
import com.example.code.model.Reservation
import com.example.code.repositories.CampsiteRepository
import com.example.code.repositories.ReservationRepository
import com.example.code.rules.MAX_MESSAGE_LENGTH
import com.example.code.rules.ThreadRole
import com.example.code.rules.canReplyInThread
import com.example.code.rules.formatDateRange
import com.example.code.rules.messageBody
import com.example.code.rules.messageRecipient
import com.example.code.rules.threadRole
import com.example.code.rules.todayUtcMillis
import com.example.code.rules.validateMessage
import com.example.code.services.NotificationService
import com.example.code.services.loadCampsiteNow
import com.example.code.ui.navigation.BottomNavBar
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

/* US 01.14.01 As an entrant, I want to message the campsite owner for a reservation that I have
US 02.12.01 As a campsite owner, I want to message a user who is reserving my campsite
US 03.12.01 As an admin, I want to review logs of all messages from campsite owners to entrants who
reserved their campsite

The message log for one reservation. The entrant and the campsite owner see the whole conversation
and can reply, an admin can read it but not reply. Messages are the MESSAGE notifications saved by
NotificationService.sendMessage, so a reply also still lands in the other person's inbox

Messages update live while the screen is open. Messages are not marked read when they are shown here
*/

/**
 * Shows the messages about one reservation with a box to reply
 *
 * @param nav the app's main nav controller
 * @param reservationId id of the reservation the messages are about
 */
@Composable
fun ReservationMessagesScreen(nav: NavController, reservationId: String) {
    val reservations = remember { ReservationRepository() }
    val campsites = remember { CampsiteRepository() }
    val service = remember { NotificationService() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val format = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }
    var reservation by remember { mutableStateOf<Reservation?>(null) }
    var ownerId by remember { mutableStateOf("") }
    var messages by remember { mutableStateOf<List<Notification>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    // load the reservation and the owner of its campsite when the screen opens
    LaunchedEffect(reservationId) {
        try {
            val loaded = reservations.loadReservation(reservationId)
            reservation = loaded
            ownerId = loaded?.let { campsites.loadCampsiteNow(it.campsiteId) }?.ownerId ?: ""
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load the reservation"
        }
        loading = false
    }

    // keep the messages live while the screen is open
    DisposableEffect(reservationId) {
        val registration = service.listenToConversation(
            reservationId,
            onChange = { messages = it },
            onError = { error = it }
        )
        onDispose { registration.remove() }
    }

    // show the newest message
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    val current = reservation
    val role = if (current == null) ThreadRole.VIEWER else threadRole(current, ownerId, logged_in_device)
    val recipient = if (current == null) "" else messageRecipient(role, current, ownerId)
    val canReply = current != null && canReplyInThread(role, current, recipient, todayUtcMillis())

    fun send() {
        val toSend = current ?: return
        validateMessage(draft)?.let { status = it; return }
        scope.launch {
            sending = true
            status = try {
                val delivered = service.sendMessage(
                    reservation = toSend,
                    senderId = logged_in_device,
                    senderName = logged_in_name,
                    recipientId = recipient,
                    content = draft.trim(),
                )
                if (delivered) {
                    draft = ""
                    null
                } else {
                    "Could not send the message"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "Could not send the message"
            }
            sending = false
        }
    }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Column(modifier = Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text("Messages", color = Color.White, fontSize = 26.sp)
            current?.let {
                Text(
                    "${it.campsiteName}, ${formatDateRange(it.startDate, it.endDate)}",
                    color = Color.White,
                    fontSize = 14.sp
                )
            }

            val currentError = error
            when {
                loading -> CircularProgressIndicator(
                    color = col.CampsiteCardOpen,
                    modifier = Modifier.padding(top = 16.dp)
                )
                currentError != null ->
                    Text(currentError, color = Color(0xFFFF8A80), modifier = Modifier.padding(top = 16.dp))
                current == null ->
                    Text("Reservation not found", color = Color.White, modifier = Modifier.padding(top = 16.dp))
                else -> {
                    if (messages.isEmpty()) {
                        Text("No messages yet", color = Color.White, modifier = Modifier.padding(top = 16.dp))
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(messages, key = { it.id }) { message ->
                            MessageBubble(
                                message = message,
                                mine = role != ThreadRole.VIEWER && message.senderId == logged_in_device,
                                time = format.format(Date(message.timestamp))
                            )
                        }
                    }
                }
            }
        }

        status?.let {
            Text(it, color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp))
        }
        if (canReply) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(MAX_MESSAGE_LENGTH) },
                    label = { Text("Message") },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    colors = TextFieldDefaults.colors(
                        unfocusedContainerColor = col.UnfocusedInputContainer,
                        focusedContainerColor = col.FocusedInputContainer,
                        focusedLabelColor = col.CardText,
                        unfocusedLabelColor = col.CardText,
                        focusedTextColor = col.CardText,
                        unfocusedTextColor = col.CardText,
                    ),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { send() },
                    enabled = draft.isNotBlank() && !sending,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = col.CampsiteCardWaitlist,
                        disabledContainerColor = col.CampsiteCardWaitlist.copy(alpha = 0.5f)
                    )
                ) {
                    Text(if (sending) "Sending…" else "Send", color = col.CardText)
                }
            }
        } else if (current != null) {
            val note = if (role == ThreadRole.VIEWER) {
                "Read only. Only the entrant and the campsite owner can reply"
            } else {
                "This reservation is over, so you can read the messages but not reply"
            }
            Text(
                note,
                color = Color.White,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        BottomNavBar("home", nav)
    }
}

/**
 * One message in the log. The signed in user's messages sit on the right, everyone else's on the left
 *
 * @param message the message to show
 * @param mine true if the signed in user sent it
 * @param time when it was sent, already formatted
 */
@Composable
private fun MessageBubble(message: Notification, mine: Boolean, time: String) {
    val textColor = if (mine) col.CardText else col.HomeButtonText
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (mine) col.CampsiteCardOpen else col.HomeButton)
                .padding(12.dp)
        ) {
            if (!mine) {
                Text(
                    text = message.senderName.ifEmpty { "Arcane user" },
                    color = textColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(messageBody(message), color = textColor, fontSize = 15.sp)
            Text(time, color = textColor.copy(alpha = 0.7f), fontSize = 11.sp)
        }
    }
}