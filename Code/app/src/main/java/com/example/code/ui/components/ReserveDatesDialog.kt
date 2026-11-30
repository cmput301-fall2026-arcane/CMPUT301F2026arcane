package com.example.code.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.coroutines.cancellation.CancellationException
import com.example.code.repositories.ReservationRepository
import com.example.code.rules.MAX_STAY_NIGHTS

/* US 01.06.01 As an entrant, I want to view a list of my active reservations

The date picker a lottery winner uses to choose their nights. Loads the nights already booked at
the campsite first so they are greyed out
*/

/**
 * Lets a winner pick the nights to reserve at a campsite. Booked nights can't be picked, and stays
 * longer than MAX_STAY_NIGHTS or spanning a booked night can't be confirmed
 *
 * @param campsiteId id of the campsite being booked
 * @param onConfirm called with the first and last night (UTC midnight millis) when OK is tapped
 * @param onDismiss called when the dialog is closed without picking
 * @param firstNight first night the lottery gives away, 0 for no limit
 * @param lastNight last night the lottery gives away, 0 for no limit
 */
@Composable
fun ReserveDatesDialog(
    campsiteId: String,
    rules: String,
    onConfirm: (startDate: Long, endDate: Long) -> Unit,
    onDismiss: () -> Unit,
    firstNight: Long = 0L,
    lastNight: Long = 0L
) {
    val reservations = remember { ReservationRepository() }
    var booked by remember { mutableStateOf<Set<Long>?>(null) }
    var picked by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var agreed by remember { mutableStateOf(false) }

    LaunchedEffect(campsiteId) {
        booked = try {
            reservations.bookedNights(campsiteId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptySet()
        }
    }

    val loaded = booked
    val dates = picked
    if (dates != null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Rules and cancellation policy") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(rules.ifBlank { "This campsite has no extra rules." })
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 12.dp)
                    ) {
                        Checkbox(checked = agreed, onCheckedChange = { agreed = it })
                        Text("I have read and agree to the rules and cancellation policy")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { onConfirm(dates.first, dates.second) },
                    enabled = agreed
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        )
    } else if (loaded == null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            confirmButton = {},
            text = { Text("Loading available nights...") }
        )
    } else {
        CampsiteDateRangeDialog(
            startDate = null,
            endDate = null,
            unavailableDates = loaded,
            checkStay = true,
            title = "Pick your nights (up to $MAX_STAY_NIGHTS)",
            onConfirm = { start, end -> if (start != null) picked = start to (end ?: start) },
            onDismiss = onDismiss,
            firstAllowed = firstNight.takeIf { it > 0L },
            lastAllowed = lastNight.takeIf { it > 0L }
        )
    }
}