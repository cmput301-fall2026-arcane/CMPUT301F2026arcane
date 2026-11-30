package com.example.code.ui.entrant

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.code.col
import com.example.code.logged_in_device
import com.example.code.logged_in_name
import com.example.code.repositories.MessageRepository
import com.example.code.ui.navigation.BottomNavBar

@Composable
fun ReservationMessagesScreen(nav: NavController, reservationId: String) {
    val repo = remember { MessageRepository() }
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    DisposableEffect(reservationId) {
        repo.listenToReservation(reservationId)
        onDispose { repo.stopListening() }
    }

    fun send() {
        if (text.isBlank()) return
        repo.sendMessage(reservationId, logged_in_device, logged_in_name, text.trim()) { ok ->
            if (ok) {
                text = ""
                error = ""
            } else {
                error = "Could not send the message"
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Column(modifier = Modifier.weight(1f).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { nav.popBackStack() }) {
                    Text("↩", color = Color.White, fontSize = 22.sp)
                }
                Text("Message Owner", color = Color.White, fontSize = 26.sp)
            }

            if (repo.messages.isEmpty()) {
                Text("No messages yet", color = Color.White, modifier = Modifier.padding(top = 16.dp))
            }

            LazyColumn(
                modifier = Modifier.weight(1f).padding(top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(repo.messages) { message ->
                    val mine = message.senderId == logged_in_device
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (mine) col.HomeButton else col.UnfocusedInputContainer)
                            .padding(12.dp)
                    ) {
                        Text(if (mine) "You" else message.senderName, color = col.CardText, fontSize = 12.sp)
                        Text(message.text, color = col.CardText, fontSize = 16.sp)
                    }
                }
            }

            if (error.isNotEmpty()) {
                Text(error, color = Color.Red, modifier = Modifier.padding(top = 8.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Message") },
                    colors = TextFieldDefaults.colors(
                        unfocusedContainerColor = col.UnfocusedInputContainer,
                        focusedContainerColor = col.FocusedInputContainer,
                    ),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { send() },
                    colors = ButtonDefaults.buttonColors(containerColor = col.SubmitButton),
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Text("Send")
                }
            }
        }
        BottomNavBar("home", nav)
    }
}
