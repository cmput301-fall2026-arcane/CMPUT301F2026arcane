package com.example.code.ui.owner

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.code.col
import com.example.code.logged_in_device
import com.example.code.logged_in_name
import com.example.code.model.Reservation
import com.example.code.repositories.ReservationRepository
import com.example.code.rules.formatDateRange
import com.example.code.rules.splitReservations
import com.example.code.rules.todayUtcMillis
import com.example.code.services.LotteryDraw
import com.example.code.services.NotificationService
import com.example.code.ui.components.ComposeMessageDialog
import com.example.code.ui.components.NotificationCard
import com.example.code.ui.navigation.BottomNavBar
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/* US 02.12.01 As a campsite owner, I want to message a user who is reserving my campsite */

/**
 * Lists a campsite's active reservations. Tapping one opens a message to that entrant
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
    // each reservation with the entrant's name, saved in their lottery result
    var rows by remember { mutableStateOf<List<Pair<Reservation, String>>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var messaging by remember { mutableStateOf<Reservation?>(null) }

    LaunchedEffect(campsiteId) {
        try {
            val (active, _) = splitReservations(
                repo.reservationsForCampsite(campsiteId), todayUtcMillis()
            )
            rows = active.map { it to (draw.getMyResult(it.lotteryId, it.deviceId)?.name ?: "Entrant") }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load reservations"
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = { BottomNavBar(selected = "campOwnerHome", navCont = nav) }
    ) { innerPadding ->
        val loaded = rows
        val currentError = error
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 24.dp)
        ) {
            item {
                Spacer(Modifier.height(56.dp))
                Text("Current Reservations", color = Color.White, fontSize = 32.sp)
                status?.let { Text(it, color = Color.White) }
            }
            when {
                currentError != null -> item { Text(currentError, color = Color(0xFFFF8A80)) }
                loaded == null -> item { CircularProgressIndicator(color = col.CampsiteCardOpen) }
                loaded.isEmpty() -> item { Text("No current reservations", color = Color.White) }
                else -> items(loaded, key = { it.first.id }) { (reservation, name) ->
                    NotificationCard(
                        title = name,
                        body = formatDateRange(reservation.startDate, reservation.endDate),
                        time = "Tap to message",
                        onClick = { messaging = reservation }
                    )
                }
            }
        }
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
                        else "Not delivered: this entrant opted out of notifications"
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
}