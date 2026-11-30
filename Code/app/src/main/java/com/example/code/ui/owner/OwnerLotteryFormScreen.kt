package com.example.code.ui.owner

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.code.col
import com.example.code.logged_in_device
import com.example.code.model.Lottery
import com.example.code.repositories.CampsiteRepository
import com.example.code.repositories.LotteryRepository
import com.example.code.repositories.ReservationRepository
import com.example.code.rules.LotteryForm
import com.example.code.rules.NewLotteryCheck
import com.example.code.rules.applyLotteryEdit
import com.example.code.rules.campsitesInRunningLotteries
import com.example.code.rules.canEditLottery
import com.example.code.rules.check
import com.example.code.rules.lotteryFormFrom
import com.example.code.rules.stayClash
import com.example.code.services.DrawOutcome
import com.example.code.services.LotteryDraw
import com.example.code.services.LotteryService
import com.example.code.ui.components.CampsiteDateRangeDialog
import com.example.code.ui.components.TimeOfDayDialog
import com.example.code.ui.components.timeOfDayText
import com.example.code.ui.navigation.BottomNavBar
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.cancellation.CancellationException

/* US 02.02.01 As a campsite owner, I want to create a lottery for my campsite
US 02.04.04 As a campsite owner, I want to set a booking period

Creates a lottery for several of the owner's campsites at once, or edits one. Every campsite in
the lottery shares the same registration, booking and stay dates, so the stay picker greys out a
night if any picked campsite is already booked then. Campsites already in a lottery that hasn't
been drawn can't be picked. Editing changes the lottery as a whole, for every campsite in it
*/

/**
 * Creates a lottery, or edits one when given its id
 *
 * @param nav the app's main nav controller
 * @param lotteryId id of the lottery to edit, or null to create a new one
 */
@Composable
fun OwnerLotteryFormScreen(nav: NavController, lotteryId: String? = null) {
    val campsiteRepo = remember { CampsiteRepository() }
    val lotteryRepo = remember { LotteryRepository() }
    val reservations = remember { ReservationRepository() }
    val service = remember { LotteryService() }
    val draw = remember { LotteryDraw() }
    val scope = rememberCoroutineScope()
    val editing = lotteryId != null

    var form by remember { mutableStateOf(LotteryForm()) }
    var original by remember { mutableStateOf<Lottery?>(null) }
    var loading by remember { mutableStateOf(editing) }
    var locked by remember { mutableStateOf(false) }   // true once the lottery can't be edited
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    // campsites already in another running lottery, and every campsite's booked nights
    var unavailable by remember { mutableStateOf<Set<String>>(emptySet()) }
    var booked by remember { mutableStateOf<Map<String, Set<Long>>>(emptyMap()) }

    DisposableEffect(Unit) {
        campsiteRepo.listenToOwner(logged_in_device)
        onDispose { campsiteRepo.stopListening() }
    }
    val campsites = campsiteRepo.myCampsites

    LaunchedEffect(lotteryId) {
        if (lotteryId == null) return@LaunchedEffect
        try {
            val lottery = lotteryRepo.loadLotteries(listOf(lotteryId)).firstOrNull()
            if (lottery == null) {
                message = "Could not find this lottery"
            } else {
                original = lottery
                form = lotteryFormFrom(lottery)
                if (!canEditLottery(lottery, System.currentTimeMillis())) {
                    locked = true
                    message = "Registration has closed, so this lottery can't be edited any more"
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message = e.message ?: "Could not load the lottery"
        }
        loading = false
    }

    // reload which campsites are free and their booked nights whenever the owner's list changes
    val campsiteIds = campsites.map { it.id }
    LaunchedEffect(campsiteIds) {
        try {
            val lotteries = campsiteIds.flatMap { lotteryRepo.lotteriesForCampsite(it) }.distinctBy { it.id }
            // a lottery whose registration has closed is drawn now, which frees its campsites
            val now = System.currentTimeMillis()
            val drawnIds = lotteries
                .filter { !it.isDrawn && it.id != lotteryId && it.closeDate <= now }
                .filter {
                    when (draw.runDrawIfDue(it)) {
                        is DrawOutcome.Success, DrawOutcome.NoEntrants, DrawOutcome.AlreadyDrawn -> true
                        else -> false
                    }
                }
                .map { it.id }
                .toSet()
            unavailable = campsitesInRunningLotteries(lotteries, lotteryId, drawnIds)
            booked = campsiteIds.associateWith { reservations.bookedNights(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message = e.message ?: "Could not check your campsites"
        }
    }

    // nights the stay can't include, i.e. nights any picked campsite is already booked
    val bookedForPicked = form.campsiteIds.flatMap { booked[it] ?: emptySet() }.toSet()

    fun save() {
        val now = System.currentTimeMillis()
        val built = when (val check = form.check(now)) {
            is NewLotteryCheck.Problem -> { message = check.message; return }
            is NewLotteryCheck.Ok -> check.lottery
        }
        stayClash(
            built.stayStartDate, built.stayEndDate,
            form.campsiteIds.associateWith { booked[it] ?: emptySet() },
            campsites.associate { it.id to it.name }
        )?.let { message = it; return }

        scope.launch {
            busy = true
            try {
                val previous = original
                if (previous == null) service.createLottery(built)
                else service.updateLottery(applyLotteryEdit(previous, built, now))
                nav.popBackStack()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = e.message ?: "Could not save the lottery"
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
            Text(if (editing) "Edit Lottery" else "Create Lottery", color = Color.White, fontSize = 26.sp)
            Spacer(Modifier.height(16.dp))

            message?.let {
                Text(it, color = Color.White, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
            }

            if (loading) {
                CircularProgressIndicator(color = col.CampsiteCardOpen)
            } else {
                OwnerCard {
                    Text("Campsites", color = col.HomeButtonText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    CardLine("Every picked campsite shares the dates below")
                    Spacer(Modifier.height(4.dp))
                    if (campsites.isEmpty()) CardLine("You have no campsites yet")
                    campsites.forEach { campsite ->
                        val taken = campsite.id in unavailable
                        val picked = campsite.id in form.campsiteIds
                        CampsiteCheckRow(
                            name = campsite.name,
                            note = if (taken) "already in a lottery" else null,
                            checked = picked,
                            enabled = !taken && !locked,
                            onToggle = {
                                form = form.copy(
                                    campsiteIds = if (picked) form.campsiteIds - campsite.id
                                    else form.campsiteIds + campsite.id
                                )
                            }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))

                LotteryFormCard(
                    form = form,
                    onChange = { form = it },
                    bookedNights = bookedForPicked,
                    enabled = !locked
                )
                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = { save() },
                    enabled = !busy && !locked,
                    colors = ButtonDefaults.buttonColors(containerColor = col.SubmitButton),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        when {
                            busy -> "Saving..."
                            editing -> "Save changes"
                            else -> "Start lottery"
                        }
                    )
                }
            }
        }
        BottomNavBar("campOwnerHome", nav)
    }
}

/**
 * One of the owner's campsites with a tick box
 */
@Composable
private fun CampsiteCheckRow(
    name: String,
    note: String?,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onToggle)
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = { onToggle() },
            enabled = enabled,
            colors = CheckboxDefaults.colors(checkedColor = col.SubmitButton)
        )
        Column {
            Text(name, color = col.HomeButtonText.copy(alpha = if (enabled) 1f else 0.5f), fontSize = 16.sp)
            note?.let { Text(it, color = col.HomeButtonText.copy(alpha = 0.6f), fontSize = 12.sp) }
        }
    }
}

/**
 * The lottery settings: winners, waitlist limit, and the registration, booking and stay dates.
 * Dates are picked with the same range picker entrants use
 *
 * @param form the current values
 * @param onChange called with the new values whenever something changes
 * @param bookedNights nights the stay can't include
 * @param enabled false to show the values without letting them change
 */
@Composable
private fun LotteryFormCard(
    form: LotteryForm,
    onChange: (LotteryForm) -> Unit,
    bookedNights: Set<Long>,
    enabled: Boolean
) {
    var picking by remember { mutableStateOf<DateSlot?>(null) }
    var pickingTime by remember { mutableStateOf<TimeSlot?>(null) }

    OwnerCard {
        Text("Lottery settings", color = col.HomeButtonText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))

        NumberField("Number of winners", form.numWinners, enabled) { onChange(form.copy(numWinners = it)) }
        NumberField("Waitlist limit (blank for none)", form.capacity, enabled) { onChange(form.copy(capacity = it)) }
        Spacer(Modifier.height(8.dp))

        CardLine("Registration: ${rangeText(form.registrationStart, form.registrationEnd) ?: "not picked"}")
        OwnerButton(
            label = "Pick registration dates",
            onClick = { picking = DateSlot.REGISTRATION },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth()
        )
        if (form.registrationStart != null) {
            TimeButtons(
                startTime = form.registrationStartTime,
                endTime = form.registrationEndTime,
                enabled = enabled,
                onPickStart = { pickingTime = TimeSlot.REGISTRATION_START },
                onPickEnd = { pickingTime = TimeSlot.REGISTRATION_END }
            )
        }
        Spacer(Modifier.height(8.dp))

        CardLine("Booking: ${rangeText(form.bookingStart, form.bookingEnd) ?: "right after the draw, no deadline"}")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OwnerButton(
                label = "Pick booking dates",
                onClick = { picking = DateSlot.BOOKING },
                enabled = enabled,
                modifier = Modifier.weight(1f)
            )
            if (form.bookingStart != null) {
                OwnerButton(
                    label = "Clear",
                    onClick = {
                        onChange(form.copy(bookingStart = null, bookingEnd = null,
                            bookingStartTime = null, bookingEndTime = null))
                    },
                    enabled = enabled,
                    modifier = Modifier.weight(0.5f)
                )
            }
        }
        if (form.bookingStart != null) {
            TimeButtons(
                startTime = form.bookingStartTime,
                endTime = form.bookingEndTime,
                enabled = enabled,
                onPickStart = { pickingTime = TimeSlot.BOOKING_START },
                onPickEnd = { pickingTime = TimeSlot.BOOKING_END }
            )
        }
        Spacer(Modifier.height(8.dp))

        CardLine("Stay: ${rangeText(form.stayStart, form.stayEnd) ?: "not picked"}")
        if (form.campsiteIds.isEmpty()) {
            CardLine("Pick campsites first so their booked nights are greyed out")
        }
        OwnerButton(
            label = "Pick stay dates",
            onClick = { picking = DateSlot.STAY },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth()
        )
    }

    picking?.let { slot ->
        val (start, end) = when (slot) {
            DateSlot.REGISTRATION -> form.registrationStart to form.registrationEnd
            DateSlot.BOOKING -> form.bookingStart to form.bookingEnd
            DateSlot.STAY -> form.stayStart to form.stayEnd
        }
        CampsiteDateRangeDialog(
            startDate = start,
            endDate = end,
            title = slot.title,
            unavailableDates = if (slot == DateSlot.STAY) bookedNights else emptySet(),
            onConfirm = { first, last ->
                val lastDay = last ?: first
                onChange(
                    when (slot) {
                        DateSlot.REGISTRATION -> form.copy(registrationStart = first, registrationEnd = lastDay)
                        DateSlot.BOOKING -> form.copy(bookingStart = first, bookingEnd = lastDay)
                        DateSlot.STAY -> form.copy(stayStart = first, stayEnd = lastDay)
                    }
                )
                picking = null
            },
            onDismiss = { picking = null }
        )
    }

    pickingTime?.let { slot ->
        val current = when (slot) {
            TimeSlot.REGISTRATION_START -> form.registrationStartTime
            TimeSlot.REGISTRATION_END -> form.registrationEndTime
            TimeSlot.BOOKING_START -> form.bookingStartTime
            TimeSlot.BOOKING_END -> form.bookingEndTime
        }
        fun set(minutes: Int?) {
            onChange(
                when (slot) {
                    TimeSlot.REGISTRATION_START -> form.copy(registrationStartTime = minutes)
                    TimeSlot.REGISTRATION_END -> form.copy(registrationEndTime = minutes)
                    TimeSlot.BOOKING_START -> form.copy(bookingStartTime = minutes)
                    TimeSlot.BOOKING_END -> form.copy(bookingEndTime = minutes)
                }
            )
            pickingTime = null
        }
        TimeOfDayDialog(
            initialMinutes = current,
            title = slot.title,
            onConfirm = { set(it) },
            onClear = { set(null) },
            onDismiss = { pickingTime = null }
        )
    }
}

/**
 * Which date range the owner is picking
 */
private enum class DateSlot(val title: String) {
    REGISTRATION("Registration dates"),
    BOOKING("Booking dates"),
    STAY("Nights the winners get")
}

/**
 * Which time the owner is picking on the lottery form
 */
private enum class TimeSlot(val title: String) {
    REGISTRATION_START("Registration opens at"),
    REGISTRATION_END("Registration closes at"),
    BOOKING_START("Booking opens at"),
    BOOKING_END("Booking closes at")
}

/**
 * Buttons for setting the exact start and end time of a picked date range
 */
@Composable
private fun TimeButtons(
    startTime: Int?,
    endTime: Int?,
    enabled: Boolean,
    onPickStart: () -> Unit,
    onPickEnd: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OwnerButton(
            label = "Opens: " + (startTime?.let { timeOfDayText(it) } ?: "start of day"),
            onClick = onPickStart,
            enabled = enabled,
            modifier = Modifier.weight(1f)
        )
        OwnerButton(
            label = "Closes: " + (endTime?.let { timeOfDayText(it) } ?: "end of day"),
            onClick = onPickEnd,
            enabled = enabled,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun NumberField(label: String, value: String, enabled: Boolean, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.filter(Char::isDigit)) },
        label = { Text(label) },
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(12.dp),
        colors = TextFieldDefaults.colors(
            unfocusedContainerColor = col.UnfocusedInputContainer,
            focusedContainerColor = col.FocusedInputContainer,
            focusedLabelColor = col.CardText,
            unfocusedLabelColor = col.CardText
        ),
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
    )
}

/**
 * A moment as its day and time, e.g. "Dec 1, 2:30 PM"
 */
internal fun dayTimeText(millis: Long): String {
    return SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(millis))
}

/**
 * A picked date range as text, or null if nothing has been picked
 */
internal fun rangeText(start: Long?, end: Long?): String? {
    if (start == null) return null
    val last = end ?: start
    // picker days are UTC midnights, so format them as UTC to show the day that was tapped
    val format = SimpleDateFormat("MMM d", Locale.getDefault())
    format.timeZone = TimeZone.getTimeZone("UTC")
    val first = format.format(Date(start))
    return if (last == start) first else "$first – ${format.format(Date(last))}"
}

@Composable
internal fun OwnerCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = col.HomeButton)
    ) {
        Column(modifier = Modifier.padding(16.dp)) { content() }
    }
}

@Composable
internal fun CardLine(text: String) {
    Text(text, color = col.HomeButtonText, fontSize = 15.sp)
}

@Composable
internal fun OwnerButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(containerColor = col.CampsiteCardWaitlist),
        modifier = modifier
    ) {
        Text(label, color = col.CardText)
    }
}
