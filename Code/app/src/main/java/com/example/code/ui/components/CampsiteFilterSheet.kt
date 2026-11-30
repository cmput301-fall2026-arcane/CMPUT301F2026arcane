package com.example.code.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerColors
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.code.rules.CampsiteFilters
import com.example.code.col
import com.example.code.rules.todayUtcMillis
import com.example.code.rules.validateStay

private const val MAX_GUESTS = 50

/**
 * Bottom sheet for the location and number of guests filters. Changes only apply when the
 * entrant taps Apply
 *
 * @param current the filters currently in use, used to fill in the sheet
 * @param onApply called with the new filters when Apply or Clear is tapped
 * @param onDismiss called when the sheet is closed without applying
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampsiteFilterSheet(
    current: CampsiteFilters,
    onApply: (CampsiteFilters) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var location by remember { mutableStateOf(current.location) }
    var guests by remember { mutableStateOf(current.minGuests) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = col.BottomSheetBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            Text("Filters", color = col.CardText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = location,
                onValueChange = { location = it },
                label = { Text("Location") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = TextFieldDefaults.colors(
                    unfocusedContainerColor = col.UnfocusedInputContainer,
                    focusedContainerColor = col.FocusedInputContainer,
                    focusedLabelColor = col.CardText,
                    unfocusedLabelColor = col.CardText,
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(20.dp))

            Text("Number of guests", color = col.CardText, fontSize = 16.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StepButton("−", enabled = guests > 0) { guests-- }
                Text(
                    text = if (guests == 0) "Any" else guests.toString(),
                    color = col.CardText,
                    fontSize = 20.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(72.dp)
                )
                StepButton("+", enabled = guests < MAX_GUESTS) { guests++ }
            }
            Spacer(modifier = Modifier.height(28.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button( //filter clear without date
                    onClick = { onApply(current.copy(location = "", minGuests = 0)) },
                    colors = ButtonDefaults.buttonColors(containerColor = col.FilterButton),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Clear", color = col.CardText)
                }
                Button(
                    onClick = { onApply(current.copy(location = location.trim(), minGuests = guests)) },
                    colors = ButtonDefaults.buttonColors(containerColor = col.SubmitButton),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Apply")
                }
            }
        }
    }
}

/**
 * A round − or + button for the guests counter
 */
@Composable
private fun StepButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(containerColor = col.SubmitButton),
        modifier = Modifier.size(40.dp)
    ) {
        Text(label, fontSize = 20.sp)
    }
}

/**
 * Pop up calendar for picking the first and last night of a stay. Past dates can't be picked
 *
 * @param startDate the currently picked first date, or null
 * @param endDate the currently picked last date, or null
 * @param onConfirm called with the picked dates when OK is tapped
 * @param onDismiss called when the dialog is closed without picking
 * @param unavailableDates nights that need to be greyed out and unselectable
 * @param checkStay when true, only works for valid stay -> for reserving not filtering
 * @param title calendar text -> used for both filtering and reserving
 * @param firstAllowed earliest night that can be picked, or null for no limit
 * @param lastAllowed latest night that can be picked, or null for no limit
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampsiteDateRangeDialog(
    startDate: Long?,
    endDate: Long?,
    onConfirm: (Long?, Long?) -> Unit,
    onDismiss: () -> Unit,
    unavailableDates: Set<Long> = emptySet(),
    checkStay: Boolean = false,
    title: String = "Select your dates",
    firstAllowed: Long? = null,
    lastAllowed: Long? = null
) {
    val today = remember { todayUtcMillis() }
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = startDate,
        initialSelectedEndDateMillis = endDate,
        // open on the first allowed month so a stay months away doesn't need scrolling to
        initialDisplayedMonthMillis = startDate ?: firstAllowed?.takeIf { it > today },
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                utcTimeMillis >= today && utcTimeMillis !in unavailableDates &&
                    (firstAllowed == null || utcTimeMillis >= firstAllowed) &&
                    (lastAllowed == null || utcTimeMillis <= lastAllowed)
        }
    )

    //catching booked nights within a range (not the ends)
    val pickedStart = state.selectedStartDateMillis
    val stayProblem = if (checkStay && pickedStart != null){
        validateStay (pickedStart, state.selectedEndDateMillis ?: pickedStart, unavailableDates)
    } else {
        null
    }


    val colors = campsiteCalendarColors()

    DatePickerDialog(
        onDismissRequest = onDismiss,
        colors = colors,
        confirmButton = {
            TextButton(
                onClick = { onConfirm(state.selectedStartDateMillis, state.selectedEndDateMillis) },
                enabled = state.selectedStartDateMillis != null && stayProblem == null
            ) {
                Text("OK", color = col.CardText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = col.CardText)
            }
        }
    ) {
        DateRangePicker(
            state = state,
            colors = colors,
            title = {
                Text(title, modifier = Modifier.padding(start = 24.dp, top = 16.dp))
            },
            modifier = Modifier.weight(1f)
        )
        if (stayProblem != null) {
            Text(
                text = stayProblem,
                color = col.CardText,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
            )
        }
    }
}

/**
 * The colours shared by every campsite calendar, so the picker looks the same everywhere
 *
 * @param containerColor the calendar's background, for when it sits on a card of the same green
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun campsiteCalendarColors(
    containerColor: Color = col.BottomSheetBackground
): DatePickerColors = DatePickerDefaults.colors(
    containerColor = containerColor,
    selectedDayContainerColor = col.SubmitButton,
    dayInSelectionRangeContainerColor = col.CampsiteCardOpen,
    todayDateBorderColor = col.SubmitButton,
    // booked nights are disabled, but a booking can still be highlighted on the calendar
    disabledSelectedDayContainerColor = col.SubmitButton,
    disabledSelectedDayContentColor = Color.White
)

/**
 * The same calendar as CampsiteDateRangeDialog, shown on a page to look at rather than pick from.
 * Unavailable nights are greyed out and one range can be highlighted. Tapping a free day doesn't
 * change the highlight, it is reported through onFreeDayTapped instead
 *
 * @param unavailableDates nights to grey out, as UTC midnight millis
 * @param highlightStart first night to highlight, or null for none
 * @param highlightEnd last night to highlight, or null for none
 * @param headline text above the calendar, e.g. what is highlighted
 * @param onFreeDayTapped called with a free day the user tapped
 * @param modifier the calendar needs a bounded height, e.g. Modifier.weight(1f)
 * @param title small text at the top, or null for none
 * @param containerColor the calendar's background
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampsiteCalendarView(
    unavailableDates: Set<Long>,
    highlightStart: Long?,
    highlightEnd: Long?,
    headline: String,
    onFreeDayTapped: (Long) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = "Booked nights",
    containerColor: Color = col.BottomSheetBackground
) {
    val colors = campsiteCalendarColors(containerColor)
    // a new highlight rebuilds the calendar so it opens on that month
    key(highlightStart, highlightEnd) {
        val state = rememberDateRangePickerState(
            initialSelectedStartDateMillis = highlightStart,
            initialSelectedEndDateMillis = highlightEnd,
            initialDisplayedMonthMillis = highlightStart ?: todayUtcMillis(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis !in unavailableDates
            }
        )

        // the calendar is only for looking: put a tapped day back to the highlight
        val pickedStart = state.selectedStartDateMillis
        val pickedEnd = state.selectedEndDateMillis
        LaunchedEffect(pickedStart, pickedEnd) {
            if (pickedStart != highlightStart || pickedEnd != highlightEnd) {
                val tapped = if (pickedEnd != null && pickedEnd != highlightEnd) pickedEnd else pickedStart
                state.setSelection(highlightStart, highlightEnd)
                tapped?.let(onFreeDayTapped)
            }
        }

        DateRangePicker(
            state = state,
            colors = colors,
            title = {
                if (title != null) Text(title, modifier = Modifier.padding(start = 24.dp, top = 16.dp))
            },
            headline = {
                Text(
                    headline,
                    fontSize = 18.sp,
                    modifier = Modifier.padding(start = 24.dp, end = 12.dp, bottom = 8.dp)
                )
            },
            showModeToggle = false,
            modifier = modifier
        )
    }
}

/**
 * Pop up calendar for picking one day, styled like the range picker. Past days can't be picked
 *
 * @param day the currently picked day as UTC midnight millis, or null
 * @param title text shown above the calendar
 * @param onConfirm called with the picked day when OK is tapped
 * @param onDismiss called when the dialog is closed without picking
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampsiteDayDialog(
    day: Long?,
    title: String,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val today = remember { todayUtcMillis() }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = day,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis >= today
        }
    )
    val colors = campsiteCalendarColors()
    DatePickerDialog(
        onDismissRequest = onDismiss,
        colors = colors,
        confirmButton = {
            TextButton(
                onClick = { state.selectedDateMillis?.let(onConfirm) },
                enabled = state.selectedDateMillis != null
            ) {
                Text("OK", color = col.CardText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = col.CardText) }
        }
    ) {
        DatePicker(
            state = state,
            colors = colors,
            title = { Text(title, modifier = Modifier.padding(start = 24.dp, top = 16.dp)) },
            showModeToggle = false
        )
    }
}
