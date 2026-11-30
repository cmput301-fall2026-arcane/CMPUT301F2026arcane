package com.example.code.ui.owner

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.code.col
import com.example.code.model.Reservation
import com.example.code.repositories.ReservationRepository
import com.example.code.rules.formatDateRange
import com.example.code.rules.splitReservations
import com.example.code.rules.todayUtcMillis
import com.example.code.services.LotteryDraw
import com.example.code.ui.navigation.BottomNavBar
import kotlin.coroutines.cancellation.CancellationException

/* US 02.12.01 As a campsite owner, I want to message a user who is reserving my campsite */

/**
 * Lists a campsite's active reservations. Tapping one opens the message log with that entrant
 *
 * @param nav the app's main nav controller
 * @param campsiteId id of the campsite
 */
@Composable
fun OwnerReservationsScreen(nav: NavController, campsiteId: String) {
    val repo = remember { ReservationRepository() }
    val draw = remember { LotteryDraw() }
    // each reservation with the entrant's name, saved in their lottery result
    var rows by remember { mutableStateOf<List<Pair<Reservation, String>>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }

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

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Column(modifier = Modifier.weight(1f).padding(16.dp)) {
            Text("Current Reservations", color = Color.White, fontSize = 26.sp)
            status?.let { Text(it, color = Color.White, modifier = Modifier.padding(top = 8.dp)) }

            val loaded = rows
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
                    Text("No current reservations", color = Color.White, modifier = Modifier.padding(top = 16.dp))
                else -> LazyColumn(
                    modifier = Modifier.padding(top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(loaded, key = { it.first.id }) { (reservation, name) ->
                        Card(
                            onClick = { nav.navigate("reservationMessages/${reservation.id}") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = col.HomeButton)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(name, color = col.HomeButtonText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    formatDateRange(reservation.startDate, reservation.endDate),
                                    color = col.HomeButtonText
                                )
                                Text("Tap to message", color = col.HomeButtonText)
                            }
                        }
                    }
                }
            }
        }
        BottomNavBar("campOwnerHome", nav)
    }
}