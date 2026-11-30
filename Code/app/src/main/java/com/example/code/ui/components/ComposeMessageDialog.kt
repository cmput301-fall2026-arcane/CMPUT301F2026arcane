package com.example.code.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/*
A dialog for writing on message to a group of entrants. This stays disabled until something is typed
and the dialog locks while a message is being sent.

 Role: Compose Message Dialog

 Current Issues:
 - Dialog never closes itself after sending a message
 */

/**
 * Dialog for writing a message to a group of entrants
 *
 * Show the number of entrants that will receive the message. The Send button is disabled when the
 * text is blank or being sent (button reads "Sending...") until the caller closes the dialog. When
 * the message is sending, cancel is disabled and you are not able to tap outside of the dialog.
 *
 * @param recipients how many entrants will receive the message
 * @param onDismiss called when dialog is cancelled or closed
 * @param onSend called with the trimmed message when Send is tapped
 */
@Composable
fun ComposeMessageDialog(recipients: Int, onDismiss: () -> Unit, onSend: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!sending) onDismiss() },
        title = { Text("Message $recipients entrants") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Message") },
                minLines = 3
            )
        },
        confirmButton = {
            TextButton(
                enabled = text.isNotBlank() && !sending,
                onClick = { sending = true; onSend(text.trim()) }
            ) { Text(if (sending) "Sending…" else "Send") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !sending) { Text("Cancel") } }
    )
}