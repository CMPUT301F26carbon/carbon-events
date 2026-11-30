/*
 * OwnerLotteriesTest.kt (Aditya)
 *
 * Purpose: Compose UI (intent) tests for OwnerLotteries.kt: the waitlist's Edit and Notify buttons
 * (US 02.04.06, US 02.09.01).
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, November 20, 2026). Prompt: "Write UI (intent) tests for the owner's lotteries and waitlist."
 * Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.runner.RunWith
import android.Manifest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.rule.GrantPermissionRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** The sample owner, Parks Lodge, and their campsites. */
@RunWith(AndroidJUnit4::class)
class OwnerLotteriesTest {
    @get:Rule(order = 0) val permission: GrantPermissionRule = GrantPermissionRule.grant(
        *listOfNotNull(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS.takeIf { android.os.Build.VERSION.SDK_INT >= 33 },
        ).toTypedArray(),
    )
    @get:Rule(order = 1) val compose = createComposeRule()
    private val clock = FixedClock(NOW)
    private val store = InMemoryEventsStore(SampleData.snapshot(NOW))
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

    private fun tap(tag: String) { compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick) }

    /** Opens one of My Campsites, scrolling the list to it first. */
    private fun openCampsite(name: String) {
        compose.waitUntil(10_000) { runCatching { compose.onNodeWithTag("owner_campsites").performScrollToNode(hasText(name)) }.isSuccess }
        compose.onNodeWithText(name).performClick()
        waitFor("manage_name")
    }

    // ---- Managing a campsite ----

    @Test fun waitlist_editOpensTheLotteryForm() {
        launchOwner()
        openCampsite("Two Jack Lakeside")
        tap("manage_waitlist")
        waitFor("waitlist_edit")
        compose.onNodeWithTag("waitlist_edit").performClick()
        waitFor("lottery_publish")
    }

    @Test fun waitlist_notifyOpensTheMessageToTheWaitlist() {
        launchOwner()
        openCampsite("Two Jack Lakeside")
        tap("manage_waitlist")
        waitFor("waitlist_notify")
        tap("waitlist_notify")
        waitFor("notify_send")
    }

    @Test fun closeLottery_asksFirst_thenClosesTheWaitlistAndDraws() {
        launchOwner()
        openCampsite("Two Jack Lakeside")
        tap("manage_waitlist")
        waitFor("waitlist_close")
        tap("waitlist_close")
        compose.onNodeWithText("The waitlist closes now", substring = true).assertExists()
        compose.onAllNodesWithText("Close lottery").filterToOne(hasClickAction() and hasAnyAncestor(isDialog())).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(10_000) { store.snapshot.lotteries.values.any { it.campsiteId == "two-jack" && it.closedAt != null } }
        compose.waitUntil(10_000) { store.snapshot.lotteries.values.any { it.campsiteId == "two-jack" && it.status == LotteryStatus.DRAWN } }
    }

    private companion object { const val NOW = 1_792_162_800_000L }
}
