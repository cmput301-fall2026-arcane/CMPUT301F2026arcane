package com.example.code.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.code.col
/*
A card for one notification, shared by entrant notification list and admin log.
The card will show the title, the body text if there is one and the time it was sent. Unread
notifications will get labelled with a dot and have its title bolded.

Role: Notification Card

Current Issues:
- none known
 */

/**
 * Card showing one notification
 *
 * Shows the title, body, and time the notification was sent on the card. When it is not read yet
 * ([unread] is true) a dot goes beside the text and the title is bolded. The card is only clickable
 * if the card is given OnClick
 *
 * @param title notification heading
 * @param body notification text, if nothing is inside it is empty
 * @param time the time it was sent
 * @param unread true, mark notifications as unread with a dot and bold title text
 * @param onClick called when a card is clickable, null if not
 */
@Composable
fun NotificationCard(
    title: String,
    body: String,
    time: String,
    unread: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = col.HomeButton)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            if (unread) {
                Box(
                    Modifier
                        .padding(top = 6.dp, end = 10.dp)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(col.CampsiteCardOpen)
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    title, color = col.HomeButtonText, fontSize = 18.sp,
                    fontWeight = if (unread) FontWeight.Bold else FontWeight.Normal
                )
                if (body.isNotEmpty()) Text(body, color = col.HomeButtonText)
                Text(time, color = col.HomeButtonText.copy(alpha = 0.7f), fontSize = 12.sp)
            }
        }
    }
}