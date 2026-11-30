package com.example.code.ui.entrant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.code.col
import com.example.code.ui.navigation.BottomNavBar
/*
Shows the entrant's menu buttons. Each button allows them to navigate from one screen to another:
booking a campsite, viewing reservations, and viewing lotteries

Role: Entrant Home Screen

Current Issues:
- none known
 */

/**
 * Creates a menu button which contains the same format for all for consistency
 *
 * The function takes in label (what to call it), desired height to create a button box.
 *
 * @param label Text displayed inside the button
 * @param onClick Triggered when the user clicks on the button
 * @param height Fixed vertical size applied to the button
 * @param modifier Used to configure padding and layout
 */
@Composable
private fun MenuButton(label: String, onClick: () -> Unit, height: Dp, modifier: Modifier) {
    Card(
        onClick = onClick,
        modifier = modifier.height(height),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = col.HomeButton)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                label,
                color = col.HomeButtonText,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Entrant home screen
 *
 * Shows a welcome message and menu button that go to a campsite list, entrants reservation and their
 * lotteries. The bottom navigation bar highlights the entrant home tab
 *
 * @param nav navigates to the screen behind each button and drives the bottom bar
 */
@Composable
fun EntrantHomeScreen(nav: NavController) {
    Column(
        modifier = Modifier.fillMaxSize().systemBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Welcome, Entrant!",
            color = Color.White,
            fontSize = 36.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(24.dp))

        MenuButton(
            label = "Book a Campsite",
            onClick = { nav.navigate("campsites") },
            height = 150.dp,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MenuButton(
                label = "View My Reservations",
                onClick = { nav.navigate("reservations") },
                height = 75.dp,
                modifier = Modifier.weight(1f)
            )

            MenuButton(
                label = "View Lotteries",
                onClick = { nav.navigate("myLotteries") },
                height = 75.dp,
                modifier = Modifier.weight(1f)
            )
        }
    }
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Bottom
    ) {
        BottomNavBar("entrantHome", nav)
    }
}


