/*
 * OwnerTest.kt (Aditya)
 *
 * Purpose: Compose UI (intent) tests for Owner.kt, the owner's shell: the bell and the tabs. The bell
 * opens the owner's notifications (app updates such as invitation answers, and conversations), and
 * opening them clears the bell's count; tapping one about one of their lotteries opens it.
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, November 20, 2026). Prompt: "Write UI (intent) tests for the owner's shell."
 * Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.runner.RunWith
import android.Manifest
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.rule.GrantPermissionRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** The sample owner, Parks Lodge, and their campsites. */
@RunWith(AndroidJUnit4::class)
class OwnerTest {
    @get:Rule(order = 0) val permission: GrantPermissionRule = GrantPermissionRule.grant(
        *listOfNotNull(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS.takeIf { android.os.Build.VERSION.SDK_INT >= 33 },
        ).toTypedArray(),
    )
    @get:Rule(order = 1) val compose = createComposeRule()
    private val clock = FixedClock(NOW)
    private var store = InMemoryEventsStore(SampleData.snapshot(NOW))
    private val owner = SampleData.OWNER_ID

    /** Signs the sample owner (Parks Lodge) in on this phone and opens My Campsites. */
    private fun launchOwner(seed: suspend () -> Unit = {}) {
        runBlocking {
            store.saveProfile(SampleData.owner(NOW).copy(activeRole = Role.OWNER))
            store.linkDevice(owner, owner)
            seed()
        }
        val c = AppContainer.inMemory(owner, clock, store)
        compose.setContent {
            EventsTheme {
                EventsApp(c, showSplash = false, splash = {}, setup = {}, alerts = {},
                    entrant = {},
                    owner = { LocalAppSession.current.let { OwnerShell(it.container, it.requireProfile(), it.profileVm) } },
                    admin = {},
                )
            }
        }
        waitFor("owner_campsites")
    }

    private fun waitFor(tag: String) = compose.waitUntil(10_000) {
        compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
    }

    // ---- Managing a campsite ----

    @Test fun theBell_opensTheOwnersNotifications() {
        launchOwner()
        compose.onNodeWithTag("owner_bell").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Notifications").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun anAppUpdateForTheOwner_showsBehindTheBell_andReadingItClearsTheCount() {
        val update = AppNotification("note-owner-1", owner, NotificationType.MESSAGE, "Lake Louise joined Winter Weekends", "Their campsite is now in your lottery.", "lot-two-jack", "two-jack", NOW)
        store = InMemoryEventsStore(SampleData.snapshot(NOW).let { it.copy(notifications = it.notifications + update) })
        launchOwner()
        compose.waitUntil(10_000) { compose.onAllNodes(hasText("1") and hasAnyAncestor(hasTestTag("owner_bell")), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("owner_bell").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Lake Louise joined Winter Weekends").fetchSemanticsNodes().isNotEmpty() }
        compose.waitUntil(10_000) { store.snapshot.notifications.filter { it.recipientId == owner }.all { it.read } }
    }

    @Test fun tappingANoticeAboutTheirLottery_opensThatLottery() {
        val lot = SampleData.snapshot(NOW).lotteries.values.first { it.ownerId == owner }
        val update = AppNotification("note-owner-2", owner, NotificationType.SLOTS, "2 of 4 slots booked", "Two nights are still free.", lot.id, lot.campsiteId, NOW)
        store = InMemoryEventsStore(SampleData.snapshot(NOW).let { it.copy(notifications = it.notifications + update) })
        launchOwner()
        compose.onNodeWithTag("owner_bell").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("2 of 4 slots booked").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("2 of 4 slots booked").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText(lot.title, substring = true).fetchSemanticsNodes().isNotEmpty() && compose.onAllNodesWithText("Waitlist", substring = true).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object { const val NOW = 1_792_162_800_000L }
}
