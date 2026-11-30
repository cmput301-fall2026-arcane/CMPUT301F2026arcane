package com.example.code.ui.admin

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.code.OfflineFirestore
import com.example.code.OfflineFirestore.Companion.ENTRANT
import com.example.code.OfflineFirestore.Companion.OWNER
import com.example.code.model.Notification
import com.example.code.model.NotificationType
import com.example.code.services.SYSTEM_SENDER
import com.example.code.ui.showScreen
import com.example.code.ui.tap
import com.example.code.ui.waitForText
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

// US 03.08.01 - As an admin, I want to review logs of all notifications.
// US 03.12.01 - As an admin, I want to review logs of all messages from campsite owners to entrants who reserved their campsite.
@RunWith(AndroidJUnit4::class)
class AdminNotificationsLogTest {

    private val firestore = OfflineFirestore()
    private val composeRule = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(firestore).around(composeRule)

    private val win = Notification(
        senderId = SYSTEM_SENDER, recipientId = ENTRANT, type = NotificationType.LOTTERY_WON,
        content = "You won the campsite lottery!", timestamp = 200L
    )
    private val message = Notification(
        senderId = OWNER, senderName = "Sam Lee", recipientId = ENTRANT,
        content = "Fire ban in effect", timestamp = 100L, reservationId = "r7"
    )

    private fun show(vararg log: Notification) {
        log.forEachIndexed { i, n -> firestore.seed("notifications", "n$i", n) }
        composeRule.showScreen { AdminNotificationsLogScreen(it) }
    }

    private fun filterBy(chip: String) {
        composeRule.onNodeWithText(chip).performScrollTo().performClick()
    }

    // US 03.08.01
    @Test
    fun everyNotificationIsListed() {
        show(win, message)
        composeRule.waitForText("You won the lottery!")
        composeRule.onNodeWithText("From: System\nTo: $ENTRANT\nYou won the campsite lottery!")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Message from Sam Lee").assertIsDisplayed()
    }

    // US 03.12.01
    @Test
    fun ownerMessageShowsSenderRecipientAndText() {
        show(message)
        composeRule.waitForText("Message from Sam Lee")
        composeRule.onNodeWithText("From: $OWNER\nTo: $ENTRANT\nFire ban in effect").assertIsDisplayed()
    }

    // US 03.12.01
    @Test
    fun messageFilterShowsOnlyMessages() {
        show(win, message)
        composeRule.waitForText("You won the lottery!")
        filterBy("message")
        composeRule.onNodeWithText("Message from Sam Lee").assertIsDisplayed()
        composeRule.onNodeWithText("You won the lottery!").assertDoesNotExist()
    }

    // US 03.08.01
    @Test
    fun allFilterBringsEverythingBack() {
        show(win, message)
        composeRule.waitForText("You won the lottery!")
        filterBy("message")
        filterBy("All")
        composeRule.onNodeWithText("You won the lottery!").assertIsDisplayed()
    }

    // US 03.12.01
    @Test
    fun messageToAnOptedOutEntrantIsStillLogged() {
        show(message.copy(suppressed = true))
        composeRule.waitForText("Message from Sam Lee (opted out)")
    }

    // US 03.08.01
    @Test
    fun emptyLogSaysSo() {
        show()
        composeRule.waitForText("No notifications")
    }

    // US 03.08.01
    @Test
    fun adminHomeOpensTheLog() {
        composeRule.showScreen("adminNotifications") { HomeScreen(it) }
        composeRule.tap("Notification Logs")
        composeRule.waitForText("Opened")
    }
}
