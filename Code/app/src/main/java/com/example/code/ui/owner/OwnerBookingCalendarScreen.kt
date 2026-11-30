package com.example.code.ui.owner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.code.col
import com.example.code.model.Reservation
import com.example.code.repositories.ReservationRepository
import com.example.code.rules.bookedNightsByReservation
import com.example.code.rules.formatDateRange
import com.example.code.services.LotteryDraw
import com.example.code.ui.components.CampsiteCalendarView
import com.example.code.ui.navigation.BottomNavBar
import kotlin.coroutines.cancellation.CancellationException

/* US 02.12.03 As a campsite owner, I want to see on a calendar when my campsite is booked

Shows the campsite's booked nights on the same calendar entrants pick their dates from, greyed out
the way entrants see them. Tapping a booking in the list highlights its nights on the calendar and
says whose stay it is. Cancelled reservations have given their nights back, so they aren't shown
*/

/**
 * Shows when a campsite is booked on the shared campsite calendar
 *
 * @param nav the app's main nav controller
 * @param campsiteId id of the campsite
 */
@Composable
fun OwnerBookingCalendarScreen(nav: NavController, campsiteId: String) {
    val repo = remember { ReservationRepository() }
    val draw = remember { LotteryDraw() }

    var reservations by remember { mutableStateOf<List<Reservation>?>(null) }
    var names by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var error by remember { mutableStateOf<String?>(null) }
    var highlighted by remember { mutableStateOf<Reservation?>(null) }
    var tappedText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(campsiteId) {
        try {
            val all = repo.reservationsForCampsite(campsiteId)
                .filter { !it.cancelled }
                .sortedBy { it.startDate }
            names = all.distinctBy { it.deviceId }.associate {
                it.deviceId to (draw.getMyResult(it.lotteryId, it.deviceId)?.name?.ifEmpty { null } ?: "Entrant")
            }
            reservations = all
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load the bookings"
        }
    }

    fun nameOf(r: Reservation) = names[r.deviceId] ?: "Entrant"

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Column(modifier = Modifier.weight(1f).padding(16.dp)) {
            Text("Booking Calendar", color = Color.White, fontSize = 26.sp)

            val loaded = reservations
            val currentError = error
            when {
                currentError != null ->
                    Text(currentError, color = Color(0xFFFF8A80), modifier = Modifier.padding(top = 16.dp))
                loaded == null ->
                    CircularProgressIndicator(
                        color = col.CampsiteCardOpen,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                else -> {
                    val nights = bookedNightsByReservation(loaded)
                    val current = highlighted
                    CampsiteCalendarView(
                        unavailableDates = nights.keys,
                        highlightStart = current?.startDate,
                        highlightEnd = current?.endDate,
                        headline = current?.let { "${nameOf(it)}: ${formatDateRange(it.startDate, it.endDate)}" }
                            ?: "Greyed-out nights are booked",
                        onFreeDayTapped = { tappedText = "${formatDateRange(it, null)} is free" },
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = 12.dp)
                    )

                    tappedText?.let {
                        Text(it, color = Color.White, modifier = Modifier.padding(top = 8.dp))
                    }

                    if (loaded.isEmpty()) {
                        Text(
                            "No bookings yet",
                            color = Color.White,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    } else {
                        Text(
                            "Tap a booking to show it on the calendar",
                            color = Color.White,
                            modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)
                        )
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 200.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(loaded, key = { it.id }) { reservation ->
                                val selected = reservation.id == current?.id
                                Card(
                                    onClick = {
                                        highlighted = if (selected) null else reservation
                                        tappedText = null
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (selected) col.SubmitButton else col.HomeButton
                                    )
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            nameOf(reservation),
                                            color = if (selected) Color.White else col.HomeButtonText,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            formatDateRange(reservation.startDate, reservation.endDate),
                                            color = if (selected) Color.White else col.HomeButtonText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        BottomNavBar("campOwnerHome", nav)
    }
}
