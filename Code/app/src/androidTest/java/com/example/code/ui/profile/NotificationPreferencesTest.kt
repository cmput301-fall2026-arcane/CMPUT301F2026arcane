package com.example.code.ui.profile

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.code.OfflineFirestore
import com.example.code.OfflineFirestore.Companion.ENTRANT
import com.example.code.model.User
import com.example.code.ui.showScreen
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.Source
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

// US 01.10.01 - As an entrant, I want to opt out of receiving notifications.
@RunWith(AndroidJUnit4::class)
class NotificationPreferencesTest {

    private val firestore = OfflineFirestore()
    private val composeRule = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(firestore).around(composeRule)

    private fun show(wantsNotifications: Boolean) {
        firestore.seed(
            "users", ENTRANT, User(deviceId = ENTRANT, notificationPreference = wantsNotifications)
        )
        composeRule.showScreen { NotificationPreferencesScreen(it) }
        // the switch is disabled until the preference has loaded
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodes(isToggleable() and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun savedPreference() = Tasks.await(
        firestore.db.collection("users").document(ENTRANT).get(Source.CACHE)
    ).getBoolean("notificationPreference")

    @Test
    fun switchIsOffWhenTheUserWantsNotifications() {
        show(wantsNotifications = true)
        composeRule.onNodeWithText("Opt out of all notifications").assertIsDisplayed()
        composeRule.onNode(isToggleable()).assertIsOff()
    }

    @Test
    fun switchIsOnWhenTheUserOptedOut() {
        show(wantsNotifications = false)
        composeRule.onNode(isToggleable()).assertIsOn()
    }

    @Test
    fun turningItOnOptsOut() {
        show(wantsNotifications = true)
        composeRule.onNode(isToggleable()).performClick()
        composeRule.onNode(isToggleable()).assertIsOn()
        firestore.eventually { savedPreference() == false }
    }

    @Test
    fun turningItOffOptsBackIn() {
        show(wantsNotifications = false)
        composeRule.onNode(isToggleable()).performClick()
        composeRule.onNode(isToggleable()).assertIsOff()
        firestore.eventually { savedPreference() == true }
    }
}
