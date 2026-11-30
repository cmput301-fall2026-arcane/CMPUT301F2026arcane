package com.example.code.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.code.OfflineFirestore
import com.example.code.model.Notification

/** Shows a screen, with a stand-in for the page it opens that shows "Opened" and any id */
fun ComposeContentTestRule.showScreen(opens: String = "other", screen: @Composable (NavController) -> Unit) {
    setContent {
        val nav = rememberNavController()
        NavHost(nav, startDestination = "start") {
            composable("start") { screen(nav) }
            composable(opens) { Text("Opened") }
            composable("$opens/{id}") { Text("Opened ${it.arguments?.getString("id")}") }
        }
    }
}

/** Waits for text to load */
fun ComposeContentTestRule.waitForText(text: String) {
    waitUntil(10_000) { onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
}

/** Waits for text to load, then taps it */
fun ComposeContentTestRule.tap(text: String) {
    waitForText(text)
    onNodeWithText(text).performClick()
}

/** Types a message in the open dialog, sends it, and returns what was saved */
fun ComposeContentTestRule.sendMessage(text: String, firestore: OfflineFirestore): Notification {
    onNode(hasSetTextAction()).performTextInput(text)
    onNodeWithText("Send").performClick()
    waitUntil(10_000) { firestore.notifications().isNotEmpty() }
    return firestore.notifications().single()
}
