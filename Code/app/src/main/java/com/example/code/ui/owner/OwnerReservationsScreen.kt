package com.example.code.ui.owner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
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
import com.example.code.logged_in_device
import com.example.code.logged_in_name
import com.example.code.model.Reservation
import com.example.code.repositories.ReservationRepository
import com.example.code.rules.ReservationTab
import com.example.code.rules.formatDateRange
import com.example.code.rules.reservationsForTab
import com.example.code.rules.todayUtcMillis
import com.example.code.services.LotteryDraw
import com.example.code.services.NotificationService
import com.example.code.ui.components.ComposeMessageDialog
import com.example.code.ui.navigation.BottomNavBar
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/* US 02.12.01 As a campsite owner, I want to message a user who is reserving my campsite
US 02.12.02 As a campsite owner, I want to cancel a reservation and notify the entrant

A campsite's reservations, split into current, past and cancelled lists. Tapping a reservation
opens a message to that entrant. Current reservations can be cancelled by the owner, which frees
their nights, moves them to the cancelled list and notifies the entrant
*/

/**
 * Shows and manages a campsite's reservations
 *
 * @param nav the app's main nav controller
 * @param campsiteId id of the campsite
 */
@Composable
fun OwnerReservationsScreen(nav: NavController, campsiteId: String) {
    val repo = remember { ReservationRepository() }
    val draw = remember { LotteryDraw() }
    val notifications = remember { NotificationService() }
    val scope = rememberCoroutineScope()

    var refreshKey by remember { mutableStateOf(0) }   // bump to reload the reservations
    var tab by remember { mutableStateOf(ReservationTab.CURRENT) }
    var reservations by remember { mutableStateOf<List<Reservation>?>(null) }
    // entrant names by device id, saved in their lottery result
    var names by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var messaging by remember { mutableStateOf<Reservation?>(null) }
    var cancelling by remember { mutableStateOf<Reservation?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(campsiteId, refreshKey) {
        try {
            val all = repo.reservationsForCampsite(campsiteId)
            val found = names.toMutableMap()
            all.filter { it.deviceId !in found }.forEach {
                found[it.deviceId] = draw.getMyResult(it.lotteryId, it.deviceId)?.name ?: "Entrant"
            }
            names = found
            reservations = all
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load reservations"
        }
    }

    fun nameOf(reservation: Reservation) = names[reservation.deviceId]?.ifEmpty { null } ?: "Entrant"

    fun cancelReservation(reservation: Reservation, reason: String) {
        scope.launch {
            busy = true
            status = try {
                repo.cancel(reservation.id)
                val notified = runCatching {
                    notifications.sendOwnerCancellation(
                        reservation = reservation,
                        ownerId = logged_in_device,
                        ownerName = logged_in_name,
                        reason = reason
                    )
                }.getOrDefault(false)
                if (notified) "Reservation cancelled. ${nameOf(reservation)} has been notified"
                else "Reservation cancelled, but the notification could not be sent"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.message ?: "Could not cancel the reservation"
            }
            busy = false
            cancelling = null
            refreshKey++
        }
    }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Column(modifier = Modifier.weight(1f).padding(16.dp)) {
            Text("Reservations", color = Color.White, fontSize = 26.sp)

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            ) {
                ReservationTab.entries.forEach { option ->
                    Button(
                        onClick = { tab = option },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (option == tab) col.SubmitButton else col.HomeButton,
                            contentColor = if (option == tab) Color.White else col.HomeButtonText
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(option.label, fontWeight = FontWeight.Bold)
                    }
                }
            }

            status?.let { Text(it, color = Color.White, modifier = Modifier.padding(top = 8.dp)) }

            val loaded = reservations?.let { reservationsForTab(it, tab, todayUtcMillis()) }
            val currentError = error
            when {
                currentError != null ->
                    Text(currentError, color = Color(0xFFFF8A80), modifier = Modifier.padding(top = 16.dp))
                loaded == null ->
                    CircularProgressIndicator(
                        color = col.CampsiteCardOpen,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                loaded.isEmpty() ->
                    Text(
                        "No ${tab.label.lowercase()} reservations",
                        color = Color.White,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                else -> LazyColumn(
                    modifier = Modifier.padding(top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(loaded, key = { it.id }) { reservation ->
                        ReservationCard(
                            name = nameOf(reservation),
                            reservation = reservation,
                            canCancel = tab == ReservationTab.CURRENT,
                            busy = busy,
                            onMessage = { messaging = reservation },
                            onCancel = { cancelling = reservation }
                        )
                    }
                }
            }
        }
        BottomNavBar("campOwnerHome", nav)
    }

    messaging?.let { reservation ->
        ComposeMessageDialog(
            title = "Message entrant",
            onDismiss = { messaging = null },
            onSend = { text ->
                scope.launch {
                    status = try {
                        val delivered = notifications.sendMessage(
                            reservation = reservation,
                            senderId = logged_in_device,
                            senderName = logged_in_name,
                            recipientId = reservation.deviceId,
                            content = text,
                        )
                        if (delivered) "Message sent"
                        else "Could not send the message"
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        "Could not send the message"
                    }
                    messaging = null
                }
            }
        )
    }

    cancelling?.let { reservation ->
        CancelReservationDialog(
            name = nameOf(reservation),
            dates = formatDateRange(reservation.startDate, reservation.endDate),
            busy = busy,
            onConfirm = { reason -> cancelReservation(reservation, reason) },
            onDismiss = { if (!busy) cancelling = null }
        )
    }
}

/**
 * One reservation in the owner's list
 */
@Composable
private fun ReservationCard(
    name: String,
    reservation: Reservation,
    canCancel: Boolean,
    busy: Boolean,
    onMessage: () -> Unit,
    onCancel: () -> Unit
) {
    Card(
        onClick = onMessage,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = col.HomeButton)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(name, color = col.HomeButtonText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(formatDateRange(reservation.startDate, reservation.endDate), color = col.HomeButtonText)
            Text(
                if (reservation.rulesAccepted) "Rules accepted ✓" else "Rules not accepted",
                color = col.HomeButtonText
            )
            Text("Tap to message", color = col.HomeButtonText)
            if (canCancel) {
                Button(
                    onClick = onCancel,
                    enabled = !busy,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = col.CampsiteCardWaitlist),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Text("Cancel reservation", color = col.CardText)
                }
            }
        }
    }
}

/**
 * Asks the owner to confirm a cancellation, with an optional reason sent to the entrant
 */
@Composable
private fun CancelReservationDialog(
    name: String,
    dates: String,
    busy: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cancel this reservation?") },
        text = {
            Column {
                Text("$name's stay on $dates will be cancelled and they'll be notified. This can't be undone.")
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason (optional)") },
                    minLines = 2,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(reason) }, enabled = !busy) {
                Text(if (busy) "Cancelling…" else "Cancel reservation")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Keep it") }
        }
    )
}
