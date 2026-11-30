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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.code.col
import com.example.code.model.Lottery
import com.example.code.model.LotteryResult
import com.example.code.repositories.LotteryRepository
import com.example.code.rules.NewLotteryCheck
import com.example.code.rules.canStartLottery
import com.example.code.rules.canStopLottery
import com.example.code.rules.lotteryStatus
import com.example.code.rules.newLottery
import com.example.code.services.CampsiteWaitlist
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
US 02.05.01 As a campsite owner, I want the system to automatically draw winners after the
registration period ends

Lottery settings for one campsite. Shows the campsite's newest lottery and lets the owner stop it
early, which closes registration and draws the winners straight away with LotteryDraw. Once the
lottery has been drawn, or if there isn't one, the owner can start a new one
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
    val scope = rememberCoroutineScope()

    var refreshKey by remember { mutableStateOf(0) }   // bump to reload the lottery
    var loading by remember { mutableStateOf(true) }
    var latest by remember { mutableStateOf<Lottery?>(null) }
    var drawn by remember { mutableStateOf(false) }
    var entrants by remember { mutableStateOf(0) }
    var winners by remember { mutableStateOf<List<LotteryResult>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var showStopConfirm by remember { mutableStateOf(false) }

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

    fun startLottery(lottery: Lottery) {
        scope.launch {
            busy = true
            message = try {
                service.createLottery(lottery)
                "Lottery started! Entrants can enter until ${dayTimeText(lottery.closeDate)}"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.message ?: "Could not start the lottery"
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
                        LotterySummaryCard(lottery, drawn, entrants, winners)
                        Spacer(Modifier.height(12.dp))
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

                    if (canStartLottery(lottery, drawn)) {
                        NewLotteryForm(
                            campsiteId = campsiteId,
                            busy = busy,
                            onProblem = { message = it },
                            onStart = { startLottery(it) }
                        )
                    }
                }
            }
        }
        BottomNavBar("campOwnerHome", nav)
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
    winners: List<LotteryResult>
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
        CardLine("Registration: ${dayTimeText(lottery.openDate)} – ${dayTimeText(lottery.closeDate)}")
        CardLine(
            if (lottery.bookingOpenDate > 0L) {
                "Booking: ${dayTimeText(lottery.bookingOpenDate)} – ${dayTimeText(lottery.bookingCloseDate)}"
            } else {
                "Booking: winners can reserve as soon as they're drawn"
            }
        )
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
                else "Winners: " + winners.joinToString { it.name.ifEmpty { "Unnamed entrant" } }
            )
        }
    }
}

/**
 * The form for starting a new lottery. Dates are picked with the same range picker entrants use
 */
@Composable
private fun NewLotteryForm(
    campsiteId: String,
    busy: Boolean,
    onProblem: (String) -> Unit,
    onStart: (Lottery) -> Unit
) {
    var numWinners by remember { mutableStateOf("1") }
    var capacity by remember { mutableStateOf("") }
    var registrationStart by remember { mutableStateOf<Long?>(null) }
    var registrationEnd by remember { mutableStateOf<Long?>(null) }
    var bookingStart by remember { mutableStateOf<Long?>(null) }
    var bookingEnd by remember { mutableStateOf<Long?>(null) }
    var pickingRegistration by remember { mutableStateOf(false) }
    var pickingBooking by remember { mutableStateOf(false) }
    // the nights the winners get, which is also what entrants' date filter looks at
    var stayStart by remember { mutableStateOf<Long?>(null) }
    var stayEnd by remember { mutableStateOf<Long?>(null) }
    var pickingStay by remember { mutableStateOf(false) }
    // exact times in minutes since midnight, null means the start or end of the picked day
    var registrationStartTime by remember { mutableStateOf<Int?>(null) }
    var registrationEndTime by remember { mutableStateOf<Int?>(null) }
    var bookingStartTime by remember { mutableStateOf<Int?>(null) }
    var bookingEndTime by remember { mutableStateOf<Int?>(null) }
    var pickingTime by remember { mutableStateOf<TimeSlot?>(null) }

    OwnerCard {
        Text("Start a lottery", color = col.HomeButtonText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))

        NumberField("Number of winners", numWinners) { numWinners = it }
        NumberField("Waitlist limit (blank for none)", capacity) { capacity = it }
        Spacer(Modifier.height(8.dp))

        CardLine("Registration: ${rangeText(registrationStart, registrationEnd) ?: "not picked"}")
        OwnerButton(
            label = "Pick registration dates",
            onClick = { pickingRegistration = true },
            modifier = Modifier.fillMaxWidth()
        )
        if (registrationStart != null) {
            TimeButtons(
                startTime = registrationStartTime,
                endTime = registrationEndTime,
                onPickStart = { pickingTime = TimeSlot.REGISTRATION_START },
                onPickEnd = { pickingTime = TimeSlot.REGISTRATION_END }
            )
        }
        Spacer(Modifier.height(8.dp))

        CardLine(
            "Booking: ${rangeText(bookingStart, bookingEnd) ?: "right after the draw, no deadline"}"
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OwnerButton(
                label = "Pick booking dates",
                onClick = { pickingBooking = true },
                modifier = Modifier.weight(1f)
            )
            if (bookingStart != null) {
                OwnerButton(
                    label = "Clear",
                    onClick = {
                        bookingStart = null
                        bookingEnd = null
                        bookingStartTime = null
                        bookingEndTime = null
                    },
                    modifier = Modifier.weight(0.5f)
                )
            }
        }
        if (bookingStart != null) {
            TimeButtons(
                startTime = bookingStartTime,
                endTime = bookingEndTime,
                onPickStart = { pickingTime = TimeSlot.BOOKING_START },
                onPickEnd = { pickingTime = TimeSlot.BOOKING_END }
            )
        }
        Spacer(Modifier.height(8.dp))

        CardLine("Stay: ${rangeText(stayStart, stayEnd) ?: "not picked"}")
        OwnerButton(
            label = "Pick stay dates",
            onClick = { pickingStay = true },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))

        Button(
            onClick = {
                when (val check = newLottery(
                    campsiteId, numWinners, capacity,
                    registrationStart, registrationEnd, bookingStart, bookingEnd,
                    System.currentTimeMillis(),
                    registrationStartTime = registrationStartTime,
                    registrationEndTime = registrationEndTime,
                    bookingStartTime = bookingStartTime,
                    bookingEndTime = bookingEndTime,
                    stayStart = stayStart,
                    stayEnd = stayEnd
                )) {
                    is NewLotteryCheck.Ok -> onStart(check.lottery)
                    is NewLotteryCheck.Problem -> onProblem(check.message)
                }
            },
            enabled = !busy,
            colors = ButtonDefaults.buttonColors(containerColor = col.SubmitButton),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (busy) "Starting..." else "Start lottery")
        }
    }

    if (pickingRegistration) {
        CampsiteDateRangeDialog(
            startDate = registrationStart,
            endDate = registrationEnd,
            title = "Registration dates",
            onConfirm = { start, end ->
                registrationStart = start
                registrationEnd = end ?: start
                pickingRegistration = false
            },
            onDismiss = { pickingRegistration = false }
        )
    }

    if (pickingBooking) {
        CampsiteDateRangeDialog(
            startDate = bookingStart,
            endDate = bookingEnd,
            title = "Booking dates",
            onConfirm = { start, end ->
                bookingStart = start
                bookingEnd = end ?: start
                pickingBooking = false
            },
            onDismiss = { pickingBooking = false }
        )
    }

    if (pickingStay) {
        CampsiteDateRangeDialog(
            startDate = stayStart,
            endDate = stayEnd,
            title = "Nights the winners get",
            onConfirm = { start, end ->
                stayStart = start
                stayEnd = end ?: start
                pickingStay = false
            },
            onDismiss = { pickingStay = false }
        )
    }

    pickingTime?.let { slot ->
        val current = when (slot) {
            TimeSlot.REGISTRATION_START -> registrationStartTime
            TimeSlot.REGISTRATION_END -> registrationEndTime
            TimeSlot.BOOKING_START -> bookingStartTime
            TimeSlot.BOOKING_END -> bookingEndTime
        }
        fun set(minutes: Int?) {
            when (slot) {
                TimeSlot.REGISTRATION_START -> registrationStartTime = minutes
                TimeSlot.REGISTRATION_END -> registrationEndTime = minutes
                TimeSlot.BOOKING_START -> bookingStartTime = minutes
                TimeSlot.BOOKING_END -> bookingEndTime = minutes
            }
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
 * Which time the owner is picking on the new lottery form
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
    onPickStart: () -> Unit,
    onPickEnd: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OwnerButton(
            label = "Opens: " + (startTime?.let { timeOfDayText(it) } ?: "start of day"),
            onClick = onPickStart,
            modifier = Modifier.weight(1f)
        )
        OwnerButton(
            label = "Closes: " + (endTime?.let { timeOfDayText(it) } ?: "end of day"),
            onClick = onPickEnd,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * A moment as its day and time, e.g. "Dec 1, 2:30 PM"
 */
private fun dayTimeText(millis: Long): String {
    return SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(millis))
}

/**
 * A picked date range as text, or null if nothing has been picked
 */
private fun rangeText(start: Long?, end: Long?): String? {
    if (start == null) return null
    val last = end ?: start
    // picker days are UTC midnights, so format them as UTC to show the day that was tapped
    val format = SimpleDateFormat("MMM d", Locale.getDefault())
    format.timeZone = TimeZone.getTimeZone("UTC")
    val first = format.format(Date(start))
    return if (last == start) first else "$first – ${format.format(Date(last))}"
}

@Composable
private fun OwnerCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = col.HomeButton)
    ) {
        Column(modifier = Modifier.padding(16.dp)) { content() }
    }
}

@Composable
private fun CardLine(text: String) {
    Text(text, color = col.HomeButtonText, fontSize = 15.sp)
}

@Composable
private fun OwnerButton(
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

@Composable
private fun NumberField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.filter(Char::isDigit)) },
        label = { Text(label) },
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
