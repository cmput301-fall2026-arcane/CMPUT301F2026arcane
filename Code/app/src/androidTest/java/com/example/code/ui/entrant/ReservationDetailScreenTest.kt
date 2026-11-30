package com.example.code.ui.entrant

import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.code.OfflineFirestore
import com.example.code.OfflineFirestore.Companion.CAMPSITE
import com.example.code.OfflineFirestore.Companion.ENTRANT
import com.example.code.OfflineFirestore.Companion.OWNER
import com.example.code.OfflineFirestore.Companion.activeReservation
import com.example.code.OfflineFirestore.Companion.pastReservation
import com.example.code.model.Campsite
import com.example.code.model.Reservation
import com.example.code.rules.reservationCsv
import com.example.code.ui.sendMessage
import com.example.code.ui.showScreen
import com.example.code.ui.waitForText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import java.io.File

// US 01.05.02 - As an entrant, I want to receive reservation by notification or downloadable CSV.
// US 01.07.02 - As an entrant, I want to receive confirmation of my campsite cancellation by notification or downloadable CSV.
// US 01.14.01 - As an entrant, I want to message the campsite owner for a reservation that I have.
@RunWith(AndroidJUnit4::class)
class ReservationDetailScreenTest {

    private val firestore = OfflineFirestore()
    private val composeRule = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(firestore).around(composeRule)

    private var suggestedName: Any? = null

    // Shows the screen with the file picker replaced by one that answers with the given file
    private fun show(
        reservation: Reservation = activeReservation,
        ownerId: String = OWNER,
        picked: Uri? = null
    ) {
        firestore.seed("reservations", reservation.id, reservation)
        firestore.seed("campsites", CAMPSITE, Campsite(name = "Two Jack Lakeside", ownerId = ownerId))
        val picker = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(
                    requestCode: Int,
                    contract: ActivityResultContract<I, O>,
                    input: I,
                    options: ActivityOptionsCompat?
                ) {
                    suggestedName = input
                    dispatchResult(requestCode, picked)
                }
            }
        }
        composeRule.showScreen { nav ->
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
                ReservationDetailScreen(nav, reservation.id)
            }
        }
        composeRule.waitForText("Two Jack Lakeside")
    }

    private fun newFile() = File.createTempFile(
        "reservation", ".csv", InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
    )

    private fun press(text: String) {
        composeRule.onNodeWithText(text).performScrollTo().assertIsDisplayed().performClick()
    }

    // US 01.05.02
    @Test
    fun activeReservationHasADownloadButton() {
        show()
        composeRule.onNodeWithText("DOWNLOAD CSV").performScrollTo().assertIsDisplayed()
    }

    // US 01.05.02
    @Test
    fun downloadSavesTheConfirmedReservation() {
        val file = newFile()
        show(picked = Uri.fromFile(file))
        press("DOWNLOAD CSV")
        composeRule.waitForText("CSV saved")
        assertEquals("reservation.csv", suggestedName)
        assertEquals(reservationCsv(activeReservation), file.readText())
    }

    // US 01.07.02
    @Test
    fun downloadSavesTheCancelledReservation() {
        val file = newFile()
        val cancelled = activeReservation.copy(cancelled = true)
        show(cancelled, picked = Uri.fromFile(file))
        press("DOWNLOAD CSV")
        composeRule.waitForText("CSV saved")
        assertEquals(reservationCsv(cancelled), file.readText())
    }

    @Test
    fun cancelledReservationIsFlagged() {
        show(activeReservation.copy(cancelled = true))
        composeRule.onNodeWithText("This reservation has been cancelled").assertIsDisplayed()
    }

    @Test
    fun failedSaveShowsAMessage() {
        show(picked = Uri.fromFile(File("/no-such-folder/reservation.csv")))
        press("DOWNLOAD CSV")
        composeRule.waitForText("Could not save the CSV")
    }

    @Test
    fun closingTheFilePickerSavesNothing() {
        show(picked = null)
        press("DOWNLOAD CSV")
        composeRule.onNodeWithText("CSV saved").assertDoesNotExist()
        composeRule.onNodeWithText("Could not save the CSV").assertDoesNotExist()
    }

    // US 01.14.01
    @Test
    fun messageGoesToTheOwner() {
        show()
        press("MESSAGE OWNER")
        composeRule.onNodeWithText("Message campsite owner").assertIsDisplayed()
        val n = composeRule.sendMessage("Is firewood included?", firestore)
        assertEquals(OWNER, n.recipientId)
        assertEquals(ENTRANT, n.senderId)
        assertEquals("Priya Sharma", n.senderName)
        assertTrue(n.content.endsWith("\nIs firewood included?"))
    }

    // US 01.14.01
    @Test
    fun cancelClosesTheMessageWithoutSending() {
        show()
        press("MESSAGE OWNER")
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Message campsite owner").assertDoesNotExist()
        assertTrue(firestore.notifications().isEmpty())
    }

    // US 01.14.01
    @Test
    fun cancelledReservationCannotMessage() {
        show(activeReservation.copy(cancelled = true))
        composeRule.onNodeWithText("MESSAGE OWNER").assertDoesNotExist()
    }

    // US 01.14.01
    @Test
    fun pastReservationCannotMessage() {
        show(pastReservation)
        composeRule.onNodeWithText("MESSAGE OWNER").assertDoesNotExist()
    }

    // US 01.14.01
    @Test
    fun campsiteWithoutAnOwnerCannotBeMessaged() {
        show(ownerId = "")
        composeRule.onNodeWithText("MESSAGE OWNER").assertDoesNotExist()
    }
}
