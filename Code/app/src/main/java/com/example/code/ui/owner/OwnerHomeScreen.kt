package com.example.code.ui.owner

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
Shows the owner's menu of buttons. "Book a Campsite" and "Manage My Campsites" navigate to other
screens, while "View My Reservations" and "View Lotteries" do nothing yet

Role: Owner Home Screen

Current Issues:
- "View My Reservations" and "View Lotteries" have empty onClick handlers
- The welcome text says "Welcome, Admin!" on the owner screen
- MenuButton is copied from the admin and entrant home screens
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
 * Home screen for campsite owners
 *
 * Shows a welcome message and menu buttons. Book a Campsite opens the campsite list and Manage My
 * Campsites opens the owner's campsite list. The two reservation and lottery buttons are
 * placeholders and do nothing yet. The bottom navigation bar is drawn at the bottom
 *
 * @param nav navigates to the screen behind each button and drives the bottom bar
 */
@Composable
fun OwnerHomeScreen(nav: NavController) {
    Column(
        modifier = Modifier.fillMaxSize().systemBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Welcome, Admin!",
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
                onClick = {},
                height = 75.dp,
                modifier = Modifier.weight(1f)
            )

            MenuButton(
                label = "View Lotteries",
                onClick = {},
                height = 75.dp,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(12.dp))

        MenuButton(
            label = "Manage My Campsites",
            onClick = {nav.navigate("ownerCampsites")},
            height = 100.dp,
            modifier = Modifier.fillMaxWidth()
        )
    }
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Bottom
    ) {
        BottomNavBar("campOwnerHome", nav)
    }
}
