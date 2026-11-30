package com.example.code.ui.theme

import androidx.compose.ui.graphics.Color
/*
The app's colors. The first group is the unused default Android Studio palette. The second group is
the main app palette of greens. AppColors gives each green a name for the job it does, so screens
ask for "CardText" or "SubmitButton" instead of a specific green

Role: App Colors

Current Issues:
- none known
*/

val Purple80 = Color(0xFFD0BCFF)
val PurpleGrey80 = Color(0xFFCCC2DC)
val Pink80 = Color(0xFFEFB8C8)

val Purple40 = Color(0xFF6650a4)
val PurpleGrey40 = Color(0xFF625b71)
val Pink40 = Color(0xFF7D5260)

//Main App Palette
val PaleGreen = Color(0xFF97D1A0)
val LightGreen = Color(0xFF8ABF93)
val MediumGreen = Color(0xFF86A98C)
val MossGreen = Color(0xFF6F9877)
val DarkGreen = Color(0xFF2D6837)
val DeepGreen = Color(0xFF1B2E1F)


object AppColors {
    // Input Defaults
    val UnfocusedInputContainer = MediumGreen
    val FocusedInputContainer = LightGreen
    val FocusedInputLabel = PaleGreen

    // Buttons
    val SubmitButton = DarkGreen
    val FilterButton = MediumGreen

    val HomeButton = MediumGreen
    val HomeButtonText = DarkGreen

    // Modal Bottom Sheet
    val BottomSheetBackground = MediumGreen

    // Campsite List
    val CardText = DeepGreen
    val CampsiteCardOpen = LightGreen      // lottery still has space
    val CampsiteCardWaitlist = MossGreen   // lottery full, waiting list only
    val NavBar = LightGreen

    // User List
    val UserCardText = DeepGreen
    val UserCard = MediumGreen
}