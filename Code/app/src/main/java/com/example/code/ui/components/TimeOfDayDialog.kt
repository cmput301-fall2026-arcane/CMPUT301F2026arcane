package com.example.code.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import java.util.Calendar
import java.util.Locale

/**
 * A dialog for picking a time of day
 *
 * @param initialMinutes the time to start on, in minutes since midnight, or null for the current time
 * @param title text shown above the clock
 * @param onConfirm called with the picked time in minutes since midnight
 * @param onClear called when the user removes the time, so the whole day is used instead
 * @param onDismiss called when the dialog is closed without picking
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeOfDayDialog(
    initialMinutes: Int?,
    title: String,
    onConfirm: (Int) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val start = initialMinutes ?: Calendar.getInstance().let {
        it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE)
    }
    val state = rememberTimePickerState(initialHour = start / 60, initialMinute = start % 60)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) { Text("OK") }
        },
        dismissButton = {
            TextButton(onClick = onClear) { Text("Whole day") }
        }
    )
}

/**
 * A time in minutes since midnight as text, e.g. 870 is "2:30 PM"
 *
 * @param minutes minutes since midnight
 * @return the time as text
 */
fun timeOfDayText(minutes: Int): String {
    val hour = minutes / 60
    val shown = if (hour % 12 == 0) 12 else hour % 12
    return String.format(Locale.getDefault(), "%d:%02d %s", shown, minutes % 60, if (hour < 12) "AM" else "PM")
}
