package com.example.code.ui.entrant

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.code.rules.formatDateRange
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.code.model.Reservation
import com.example.code.repositories.ReservationRepository
import com.example.code.col
import com.example.code.services.currentEntrant
import com.example.code.rules.splitReservations
import com.example.code.rules.todayUtcMillis
import com.example.code.sites
import com.example.code.ui.navigation.BottomNavBar
import kotlin.coroutines.cancellation.CancellationException

/* US 01.06.01 As an entrant, I want to view a list of my active reservations
US 01.06.02 As an entrant, I want to view a list of my past reservations

"Your Reservations" page. Active reservations on top, past and cancelled ones below. Tapping one
opens its details
*/

/**
 * Shows the signed in entrant's active and past reservations
 *
 * @param nav the app's main nav controller
 */
@Composable
fun ReservationsScreen(nav: NavController) {
    val reservationsRepo = remember { ReservationRepository() }
    var reservations by remember { mutableStateOf<List<Reservation>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            reservations = reservationsRepo.myReservations(currentEntrant().deviceId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load your reservations"
        }
    }

    Scaffold(
        containerColor = Color.Transparent, // let the background image show through
        bottomBar = { BottomNavBar(selected = "home", navCont = nav) }
    ) { innerPadding ->
        val loaded = reservations
        val currentError = error
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(56.dp))
                Text("Your Reservations", color = Color.White, fontSize = 32.sp)
                Spacer(modifier = Modifier.height(24.dp))
            }
            when {
                currentError != null -> item { Text(currentError, color = Color(0xFFFF8A80)) }
                loaded == null -> item { CircularProgressIndicator(color = col.CampsiteCardOpen) }
                else -> {
                    val (active, past) = splitReservations(loaded, todayUtcMillis())

                    item { SectionHeader("Active Reservations") }
                    if (active.isEmpty()) item { EmptyNote("No active reservations") }
                    items(active) { reservation ->
                        ReservationCard(reservation) { nav.navigate("reservation/${reservation.id}") }
                    }

                    item { SectionHeader("Past Reservations") }
                    if (past.isEmpty()) item { EmptyNote("No past reservations") }
                    items(past) { reservation ->
                        ReservationCard(reservation) { nav.navigate("reservation/${reservation.id}") }
                    }
                }
            }
        }
    }
}

/** Red used to flag a cancelled reservation, dark enough to read on the green cards */
val CancelledRed = Color(0xFFB3261E)

/**
 * One reservation, drawn like a campsite card with its dates. Cancelled ones say so in red next
 * to the dates
 */
@Composable
private fun ReservationCard(reservation: Reservation, onClick: () -> Unit) {
    val cardColor = if (reservation.cancelled) col.CampsiteCardWaitlist else col.CampsiteCardOpen
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cardColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(
            text = reservation.campsiteName,
            color = col.CardText,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = formatDateRange(reservation.startDate, reservation.endDate),
                color = col.CardText,
                fontSize = 13.sp
            )
            if (reservation.cancelled) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Reservation cancelled",
                    color = CancelledRed,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
    var imPath by remember(reservation.campsiteId) {
        mutableStateOf("")
    }
    LaunchedEffect(reservation.campsiteId) {
        sites.getCampsite(reservation.campsiteId) { campsite ->
            imPath = campsite?.imagePath ?: ""
        }
    }
    CampsiteCard(

        item = CampsiteListItem(Campsite(id = reservation.campsiteId, name = name, imagePath = imPath)),
        onClick = onClick
    )
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        color = Color.White,
        fontSize = 20.sp,
        modifier = Modifier.padding(top = 8.dp)
    )
}

@Composable
private fun EmptyNote(text: String) {
    Text(text, color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
}