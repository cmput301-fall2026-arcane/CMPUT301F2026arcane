package com.example.code.ui.entrant

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.code.OfflineFirestore
import com.example.code.OfflineFirestore.Companion.CAMPSITE
import com.example.code.OfflineFirestore.Companion.ENTRANT
import com.example.code.model.Notification
import com.example.code.model.NotificationType
import com.example.code.ui.showScreen
import com.example.code.ui.tap
import com.example.code.ui.waitForText
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

// US 01.03.01 - As an entrant, I want to receive a notification when I win the campsite lottery.
// US 01.03.02 - As an entrant, I want to receive a notification when I lose the campsite lottery.
// US 01.05.02 - As an entrant, I want to receive reservation by notification or downloadable CSV.
// US 01.07.02 - As an entrant, I want to receive confirmation of my campsite cancellation by notification or downloadable CSV.
// US 01.10.01 - As an entrant, I want to opt out of receiving notifications.
// US 01.14.01 - As an entrant, I want to message the campsite owner for a reservation that I have.
// US 02.12.01 - As a campsite owner, I want to message a user who is reserving my campsite.
@RunWith(AndroidJUnit4::class)
class NotificationScreenTest {

    private val firestore = OfflineFirestore()
    private val composeRule = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(firestore).around(composeRule)

    private fun show(vararg notifications: Notification, opens: String = "other") {
        notifications.forEachIndexed { i, n ->
            firestore.seed("notifications", "n$i", n.copy(recipientId = ENTRANT, timestamp = 100L + i))
        }
        composeRule.showScreen(opens) { NotificationScreen(it) }
    }

    @Test
    fun emptyInboxSaysSo() {
        show()
        composeRule.waitForText("No notifications yet")
    }

    // US 01.03.01
    @Test
    fun tappingAWinOpensTheCampsite() {
        show(Notification(type = NotificationType.LOTTERY_WON, campsiteId = CAMPSITE), opens = "campsite")
        composeRule.tap("You won the lottery!")
        composeRule.waitForText("Opened $CAMPSITE")
    }

    // US 01.03.02
    @Test
    fun tappingALossStaysOnTheInbox() {
        show(Notification(type = NotificationType.LOTTERY_LOST, campsiteId = CAMPSITE))
        composeRule.tap("Lottery result")
        composeRule.onNodeWithText("Notifications").assertIsDisplayed()
    }

    // US 01.05.02
    @Test
    fun tappingAConfirmationOpensTheReservation() {
        show(
            Notification(type = NotificationType.RESERVATION_CONFIRMED, reservationId = "r7"),
            opens = "reservation"
        )
        composeRule.tap("Reservation confirmed")
        composeRule.waitForText("Opened r7")
    }

    // US 01.07.02
    @Test
    fun tappingACancellationOpensTheReservation() {
        show(
            Notification(type = NotificationType.RESERVATION_CANCELLED, reservationId = "r7"),
            opens = "reservation"
        )
        composeRule.tap("Reservation cancelled")
        composeRule.waitForText("Opened r7")
    }

    // US 01.14.01, US 02.12.01
    @Test
    fun messageShowsWhoSentIt() {
        show(Notification(senderName = "Sam Lee", content = "Yes, firewood is included"))
        composeRule.waitForText("Message from Sam Lee")
        composeRule.onNodeWithText("Yes, firewood is included").assertIsDisplayed()
    }

    // US 01.10.01
    @Test
    fun suppressedNotificationIsHidden() {
        show(
            Notification(senderName = "Sam Lee", suppressed = true),
            Notification(senderName = "Alex Roy")
        )
        composeRule.waitForText("Message from Alex Roy")
        composeRule.onNodeWithText("Message from Sam Lee").assertDoesNotExist()
    }

    @Test
    fun tappingMarksItRead() {
        show(Notification(senderName = "Sam Lee"))
        composeRule.tap("Message from Sam Lee")
        composeRule.waitUntil(10_000) { firestore.notifications().single().read }
    }
}
