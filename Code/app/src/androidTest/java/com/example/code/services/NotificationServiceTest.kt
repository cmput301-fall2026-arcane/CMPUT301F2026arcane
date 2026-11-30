package com.example.code.services

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.code.OfflineFirestore
import com.example.code.OfflineFirestore.Companion.CAMPSITE
import com.example.code.OfflineFirestore.Companion.ENTRANT
import com.example.code.OfflineFirestore.Companion.LOTTERY
import com.example.code.OfflineFirestore.Companion.OWNER
import com.example.code.OfflineFirestore.Companion.activeReservation
import com.example.code.model.Campsite
import com.example.code.model.Lottery
import com.example.code.model.LotteryResult
import com.example.code.model.Notification
import com.example.code.model.NotificationType
import com.example.code.model.User
import com.example.code.model.WaitlistEntry
import com.example.code.rules.formatDateRange
import com.example.code.rules.lotteryWonMessage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CopyOnWriteArrayList

// US 01.03.01 - As an entrant, I want to receive a notification when I win the campsite lottery.
// US 01.03.02 - As an entrant, I want to receive a notification when I lose the campsite lottery.
// US 01.05.02 - As an entrant, I want to receive reservation by notification or downloadable CSV.
// US 01.07.02 - As an entrant, I want to receive confirmation of my campsite cancellation by notification or downloadable CSV.
// US 01.10.01 - As an entrant, I want to opt out of receiving notifications.
// US 01.14.01 - As an entrant, I want to message the campsite owner for a reservation that I have.
// US 02.10.01 - As a campsite owner, I want to send notifications to entrants who have joined the waitlist for my campsite lottery.
// US 02.10.02 - As a campsite owner, I want to view a list of all notifications I have sent.
// US 02.12.01 - As a campsite owner, I want to message a user who is reserving my campsite.
// US 03.08.01 - As an admin, I want to review logs of all notifications.
@RunWith(AndroidJUnit4::class)
class NotificationServiceTest {

    @get:Rule
    val firestore = OfflineFirestore()

    private lateinit var service: NotificationService
    private val lottery = Lottery(id = LOTTERY, campsites = listOf(CAMPSITE))

    @Before
    fun setUp() {
        service = NotificationService(firestore.db)
    }

    private fun result(won: Boolean, notified: Boolean = false) = LotteryResult(
        lotteryId = LOTTERY, deviceId = ENTRANT, name = "Priya Sharma", won = won, notified = notified
    )

    private fun seed(
        id: String,
        time: Long,
        from: String = OWNER,
        to: String = ENTRANT,
        suppressed: Boolean = false
    ) = firestore.seed(
        "notifications", id,
        Notification(senderId = from, recipientId = to, timestamp = time, suppressed = suppressed)
    )

    private fun optOut(deviceId: String) =
        firestore.seed("users", deviceId, User(deviceId = deviceId, notificationPreference = false))

    private fun message(from: String, name: String, to: String): Notification {
        firestore.start { service.sendMessage(activeReservation, from, name, to, "Is firewood included?") }
        return firestore.sent(1).single()
    }

    // US 01.03.01
    @Test
    fun winnerIsNotified() {
        firestore.start { service.sendLotteryResults(lottery, listOf(result(won = true))) }
        val n = firestore.sent(1).single()
        assertEquals(NotificationType.LOTTERY_WON, n.type)
        assertEquals(ENTRANT, n.recipientId)
        assertEquals(SYSTEM_SENDER, n.senderId)
        assertEquals(CAMPSITE, n.campsiteId)
        assertEquals(LOTTERY, n.lotteryId)
    }

    // US 01.03.01: in a lottery with several campsites, the winner is sent to the one they were given
    @Test
    fun winnerIsSentToTheCampsiteTheyWereGiven() {
        firestore.seed("campsites", "site2", Campsite(name = "Pine Hollow"))
        val twoSites = lottery.copy(campsites = listOf(CAMPSITE, "site2"))
        firestore.start {
            service.sendLotteryResults(twoSites, listOf(result(won = true).copy(campsiteId = "site2")))
        }
        val n = firestore.sent(1).single()
        assertEquals("site2", n.campsiteId)
        assertEquals(lotteryWonMessage("Pine Hollow"), n.content)
    }

    // US 01.03.02
    @Test
    fun loserIsNotified() {
        firestore.start { service.sendLotteryResults(lottery, listOf(result(won = false))) }
        val n = firestore.sent(1).single()
        assertEquals(NotificationType.LOTTERY_LOST, n.type)
        assertEquals(ENTRANT, n.recipientId)
    }

    @Test
    fun alreadyNotifiedResultsAreSkipped() {
        runBlocking {
            val done = listOf(result(won = true, notified = true))
            assertEquals(0, service.sendLotteryResults(lottery, done))
        }
        assertTrue(firestore.notifications().isEmpty())
    }

    // US 01.03.01: showing a drawn lottery retries results that were never sent
    @Test
    fun unsentResultsAreRetried() {
        firestore.seed("lotteries", LOTTERY, mapOf("campsites" to listOf(CAMPSITE), "drawnAt" to 1L))
        firestore.seed("results", "${LOTTERY}_$ENTRANT", result(won = true))
        firestore.start { LotteryDraw(firestore.db).runDrawIfDue(lottery) }
        assertEquals(NotificationType.LOTTERY_WON, firestore.sent(1).single().type)
    }

    // US 01.05.02
    @Test
    fun reservationConfirmationIsSent() {
        firestore.start { service.sendReservationConfirmation(activeReservation) }
        val n = firestore.sent(1).single()
        assertEquals(NotificationType.RESERVATION_CONFIRMED, n.type)
        assertEquals(ENTRANT, n.recipientId)
        assertEquals(activeReservation.id, n.reservationId)
        assertEquals("Your reservation for Two Jack Lakeside has been confirmed!", n.content)
    }

    // US 01.07.02
    @Test
    fun reservationCancellationIsSent() {
        firestore.start { service.sendReservationCancellation(activeReservation) }
        val n = firestore.sent(1).single()
        assertEquals(NotificationType.RESERVATION_CANCELLED, n.type)
        assertEquals(ENTRANT, n.recipientId)
        assertEquals(activeReservation.id, n.reservationId)
        assertEquals("Your reservation for Two Jack Lakeside has been cancelled.", n.content)
    }

    @Test
    fun reservationWithoutAnEntrantIsNotSent() {
        val noEntrant = activeReservation.copy(deviceId = "")
        runBlocking {
            assertFalse(service.sendReservationConfirmation(noEntrant))
            assertFalse(service.sendReservationCancellation(noEntrant))
        }
    }

    // US 02.10.01
    @Test
    fun everyoneOnTheWaitlistIsMessagedOnce() {
        listOf("w1" to "d1", "w2" to "d2", "w3" to "d2").forEach { (id, device) ->
            firestore.seed("waitlist", id, WaitlistEntry(deviceId = device, lotteryId = LOTTERY))
        }
        firestore.seed("waitlist", "other", WaitlistEntry(deviceId = "d9", lotteryId = "lot2"))
        firestore.start { service.sendToWaitlist(OWNER, "Sam Lee", LOTTERY, "Road closed Friday") }
        val sent = firestore.sent(2)
        assertEquals(listOf("d1", "d2"), sent.map { it.recipientId }.sorted())
        sent.forEach {
            assertEquals(NotificationType.MESSAGE, it.type)
            assertEquals(OWNER, it.senderId)
            assertEquals("Sam Lee", it.senderName)
            assertEquals("Road closed Friday", it.content)
            assertEquals(LOTTERY, it.lotteryId)
            assertTrue(it.timestamp > 0)
        }
        // one send shares a batch and a time
        assertEquals(1, sent.map { it.batchId to it.timestamp }.distinct().size)
    }

    // US 02.10.01
    @Test
    fun emptyWaitlistSendsNothing() {
        runBlocking {
            assertEquals(0, service.sendToWaitlist(OWNER, "Sam Lee", LOTTERY, "Road closed Friday"))
        }
    }

    // US 01.14.01
    @Test
    fun entrantMessagesTheOwner() {
        val n = message(ENTRANT, "Priya Sharma", OWNER)
        assertEquals(NotificationType.MESSAGE, n.type)
        assertEquals(ENTRANT, n.senderId)
        assertEquals("Priya Sharma", n.senderName)
        assertEquals(OWNER, n.recipientId)
        assertEquals(activeReservation.id, n.reservationId)
        assertEquals(CAMPSITE, n.campsiteId)
        assertEquals(LOTTERY, n.lotteryId)
        assertFalse(n.read)
    }

    // US 02.12.01
    @Test
    fun ownerMessagesTheEntrant() {
        val n = message(OWNER, "Sam Lee", ENTRANT)
        assertEquals(OWNER, n.senderId)
        assertEquals("Sam Lee", n.senderName)
        assertEquals(ENTRANT, n.recipientId)
    }

    // US 01.14.01, US 02.12.01
    @Test
    fun messageSaysWhichReservationItIsAbout() {
        val dates = formatDateRange(activeReservation.startDate, activeReservation.endDate)
        assertEquals(
            "Two Jack Lakeside, $dates:\nIs firewood included?",
            message(ENTRANT, "Priya Sharma", OWNER).content
        )
    }

    @Test
    fun messageWithoutARecipientIsNotSent() {
        runBlocking {
            assertFalse(service.sendMessage(activeReservation, ENTRANT, "Priya Sharma", "", "Hello"))
        }
        assertTrue(firestore.notifications().isEmpty())
    }

    // US 01.10.01
    @Test
    fun optedOutRecipientIsSuppressed() {
        optOut(ENTRANT)
        assertTrue(message(OWNER, "Sam Lee", ENTRANT).suppressed)
    }

    // US 01.10.01
    @Test
    fun otherRecipientsAreNotSuppressed() {
        optOut("d9")
        assertFalse(message(OWNER, "Sam Lee", ENTRANT).suppressed)
    }

    // US 02.10.02
    @Test
    fun ownerLoadsOnlyWhatTheySentNewestFirst() {
        seed("old", 100L)
        seed("new", 200L)
        seed("other", 300L, from = "other-owner")
        assertEquals(listOf("new", "old"), runBlocking { service.getSentBy(OWNER) }.map { it.id })
    }

    @Test
    fun recipientLoadsEverythingSentToThemNewestFirst() {
        seed("old", 100L, suppressed = true)
        seed("new", 200L)
        seed("other", 300L, to = "d9")
        assertEquals(listOf("new", "old"), runBlocking { service.getSentTo(ENTRANT) }.map { it.id })
    }

    // US 03.08.01
    @Test
    fun adminLoadsEverythingNewestFirst() {
        seed("old", 100L, suppressed = true)
        seed("new", 200L, from = "other-owner", to = "d9")
        assertEquals(listOf("new", "old"), runBlocking { service.getAllNotifications() }.map { it.id })
    }

    // US 01.10.01
    @Test
    fun inboxIncludesSuppressedButNotOtherPeoplesNotifications() {
        seed("old", 100L)
        seed("optedOut", 200L, suppressed = true)
        seed("other", 300L, to = "d9")
        var inbox = emptyList<String>()
        val listener = service.listenToNotifications(ENTRANT, { inbox = it.map { n -> n.id } }, {})
        firestore.eventually { inbox == listOf("optedOut", "old") }
        listener.remove()
    }

    // US 01.10.01
    @Test
    fun onlyUnsuppressedNotificationsAlert() {
        seed("n1", 100L)
        seed("optedOut", 200L, suppressed = true)
        seed("other", 300L, to = "d9")
        val alerts = CopyOnWriteArrayList<String>()
        val listener = service.listenForAlerts(ENTRANT) { alerts.add(it.id) }
        firestore.eventually { firestore.notifications().any { it.alerted } }
        listener.remove()
        assertEquals(listOf("n1"), alerts.toList())
        assertEquals(listOf("n1"), firestore.notifications().filter { it.alerted }.map { it.id })
    }

    @Test
    fun inboxUpdatesWhenANotificationArrives() {
        var inbox = listOf("not loaded")
        val listener = service.listenToNotifications(ENTRANT, { inbox = it.map { n -> n.id } }, {})
        firestore.eventually { inbox.isEmpty() }
        seed("new", 200L)
        firestore.eventually { inbox == listOf("new") }
        listener.remove()
    }

    @Test
    fun markReadMarksOnlyThatNotification() {
        seed("n1", 100L)
        seed("n2", 200L)
        firestore.start { service.markRead("n1") }
        firestore.eventually { firestore.notifications().any { it.read } }
        assertEquals(listOf("n1"), firestore.notifications().filter { it.read }.map { it.id })
    }
}
