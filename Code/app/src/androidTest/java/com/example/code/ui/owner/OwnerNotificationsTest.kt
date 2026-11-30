package com.example.code.ui.owner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.code.OfflineFirestore
import com.example.code.OfflineFirestore.Companion.CAMPSITE
import com.example.code.OfflineFirestore.Companion.ENTRANT
import com.example.code.OfflineFirestore.Companion.LOTTERY
import com.example.code.OfflineFirestore.Companion.OWNER
import com.example.code.logged_in_device
import com.example.code.logged_in_name
import com.example.code.model.Notification
import com.example.code.model.WaitlistEntry
import com.example.code.ui.sendMessage
import com.example.code.ui.showScreen
import com.example.code.ui.tap
import com.example.code.ui.waitForText
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

// US 02.10.01 - As a campsite owner, I want to send notifications to entrants who have joined the waitlist for my campsite lottery.
// US 02.10.02 - As a campsite owner, I want to view a list of all notifications I have sent.
// US 02.12.01 - As a campsite owner, I want to message a user who is reserving my campsite.
@RunWith(AndroidJUnit4::class)
class OwnerNotificationsTest {

    private val firestore = OfflineFirestore()
    private val composeRule = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(firestore).around(composeRule)

    @Before
    fun signInAsOwner() {
        logged_in_device = OWNER
        logged_in_name = "Sam Lee"
        firestore.seed("lotteries", LOTTERY, mapOf("campsites" to listOf(CAMPSITE)))
    }

    private fun seedSent(
        to: String,
        content: String,
        lottery: String = LOTTERY,
        suppressed: Boolean = false
    ) = firestore.seed(
        "notifications", "$lottery-$to",
        Notification(
            senderId = OWNER, recipientId = to, batchId = "batch-$lottery", lotteryId = lottery,
            content = content, timestamp = 100L, suppressed = suppressed
        )
    )

    // US 02.10.01
    @Test
    fun waitlistMessageIsSentToTheWaitlist() {
        firestore.seed("waitlist", "w1", WaitlistEntry(ENTRANT, LOTTERY, "Priya Sharma", 100L))
        composeRule.showScreen { OwnerWaitlistScreen(it, CAMPSITE) }
        composeRule.tap("Message waitlist")
        val n = composeRule.sendMessage("Road closed Friday", firestore)
        assertEquals(ENTRANT, n.recipientId)
        assertEquals(OWNER, n.senderId)
        assertEquals("Sam Lee", n.senderName)
        assertEquals("Road closed Friday", n.content)
    }

    // US 02.10.01
    @Test
    fun emptyWaitlistCannotBeMessaged() {
        composeRule.showScreen { OwnerWaitlistScreen(it, CAMPSITE) }
        composeRule.waitForText("0 entrants")
        composeRule.onNodeWithText("Message waitlist").assertDoesNotExist()
    }

    // US 02.10.02
    @Test
    fun sentListGroupsOneSendAndCountsOptOuts() {
        seedSent("d1", "Road closed Friday")
        seedSent("d2", "Road closed Friday")
        seedSent("d3", "Road closed Friday", suppressed = true)
        composeRule.showScreen { OwnerSentNotificationsScreen(it, CAMPSITE) }
        composeRule.waitForText("Road closed Friday")
        composeRule.onNodeWithText("Sent to 3 entrants (1 opted out of alerts)").assertIsDisplayed()
    }

    // US 02.10.02
    @Test
    fun sentListLeavesOutOtherCampsites() {
        seedSent("d1", "Road closed Friday")
        seedSent("d2", "Another campsite", lottery = "lot2")
        composeRule.showScreen { OwnerSentNotificationsScreen(it, CAMPSITE) }
        composeRule.waitForText("Road closed Friday")
        composeRule.onNodeWithText("Another campsite").assertDoesNotExist()
    }

    // US 02.10.02
    @Test
    fun nothingSentSaysSo() {
        composeRule.showScreen { OwnerSentNotificationsScreen(it, CAMPSITE) }
        composeRule.waitForText("You haven't sent any notifications")
    }

    // US 02.10.02
    @Test
    fun ownerToolsOpensTheSentList() {
        composeRule.showScreen("ownerSentNotifications") { OwnerToolsScreen(it, CAMPSITE) }
        composeRule.tap("All Notifications Sent")
        composeRule.waitForText("Opened $CAMPSITE")
    }

    // US 02.12.01
    @Test
    fun ownerToolsOpensTheReservations() {
        composeRule.showScreen("ownerReservations") { OwnerToolsScreen(it, CAMPSITE) }
        composeRule.tap("Reservations")
        composeRule.waitForText("Opened $CAMPSITE")
    }

    // US 02.12.03
    @Test
    fun ownerToolsOpensTheBookingCalendar() {
        composeRule.showScreen("ownerBookingCalendar") { OwnerToolsScreen(it, CAMPSITE) }
        composeRule.tap("Booking Calendar")
        composeRule.waitForText("Opened $CAMPSITE")
    }
}
