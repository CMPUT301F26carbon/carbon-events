/*
 * BottomBarFromBellTest.kt (Ansh)
 *
 * Purpose: Compose UI (intent) tests for the bottom tab bar on pages opened over a tab: the
 * notifications page (entrant and owner) and a campsite's manage page keep the bar, and every
 * tab tapped there opens that tab instead of leaving the page stuck where it was; and a lottery's
 * notice opens that lottery's page, with back returning to the list; and after a lottery's "My
 * lotteries" button, the Lotteries tab still opens the list instead of bringing that lottery back.
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, December 2, 2026). Prompt: "Write
 * tests that the bottom tabs work from the notifications page." Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import android.Manifest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The sample entrant Adam Kent and the sample owner Parks Lodge. */
@RunWith(AndroidJUnit4::class)
class BottomBarFromBellTest {
    @get:Rule(order = 0) val permission: GrantPermissionRule = GrantPermissionRule.grant(
        *listOfNotNull(Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS.takeIf { android.os.Build.VERSION.SDK_INT >= 33 }).toTypedArray(),
    )
    @get:Rule(order = 1) val compose = createComposeRule()
    private val now = 1_792_162_800_000L
    private val store = InMemoryEventsStore(SampleData.snapshot(now))

    private fun launch(role: Role) {
        val id = if (role == Role.OWNER) SampleData.OWNER_ID else "test-phone"
        runBlocking {
            if (role == Role.OWNER) store.saveProfile(SampleData.owner(now).copy(activeRole = Role.OWNER))
            else store.saveProfile(UserProfile(id, "Adam Kent", "adam@example.com", activeRole = role))
            store.linkDevice(id, id)
        }
        val c = AppContainer.inMemory(id, FixedClock(now), store)
        compose.setContent {
            EventsTheme {
                EventsApp(c, showSplash = false, splash = {}, setup = {}, alerts = {},
                    entrant = { LocalAppSession.current.let { EntrantShell(it.container, it.requireProfile(), it.profileVm, null, {}) } },
                    owner = { LocalAppSession.current.let { OwnerShell(it.container, it.requireProfile(), it.profileVm) } },
                    admin = {})
            }
        }
    }

    private fun waitFor(m: SemanticsMatcher) = compose.waitUntil(10_000) {
        compose.onAllNodes(m, useUnmergedTree = true).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
    }
    private fun tab(label: String) = compose.onNodeWithTag("nav_$label").performSemanticsAction(SemanticsActions.OnClick)
    private val notifications = hasTestTag("notifs_manage")

    private fun entrantBell() {
        val bell = hasClickAction() and hasAnyChild(hasContentDescription("Notifications"))
        waitFor(bell)
        compose.onAllNodes(bell, useUnmergedTree = true).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitFor(notifications)
    }

    @Test fun entrant_fromTheBell_everyTabOpens() {
        launch(Role.ENTRANT); waitFor(hasTestTag("explore"))
        for ((label, screen) in listOf("Lotteries" to hasText("My Lotteries"), "Bookings" to hasTestTag("entrant_bookings"), "Profile" to hasTestTag("profile_edit"), "Explore" to hasTestTag("explore"))) {
            tab("Explore"); waitFor(hasTestTag("explore"))
            entrantBell()
            tab(label)
            waitFor(screen)
            compose.onAllNodes(notifications, useUnmergedTree = true).assertCountEquals(0)
        }
    }

    @Test fun owner_theBellPageKeepsTheTabBar_andEveryTabOpens() {
        launch(Role.OWNER); waitFor(hasTestTag("owner_campsites"))
        for ((label, screen) in listOf("Lotteries" to hasTestTag("owner_new_lottery"), "Bookings" to hasTestTag("owner_bookings"), "Inbox" to hasTestTag("inbox"), "Profile" to hasTestTag("profile_edit"), "Campsites" to hasTestTag("owner_campsites"))) {
            tab("Campsites"); waitFor(hasTestTag("owner_campsites"))
            compose.onNodeWithTag("owner_bell").performClick()
            waitFor(notifications)
            compose.onNodeWithTag("nav_$label").assertExists()
            tab(label)
            waitFor(screen)
            compose.onAllNodes(notifications, useUnmergedTree = true).assertCountEquals(0)
        }
    }

    @Test fun owner_fromACampsitesManagePage_theTabsOpen() {
        launch(Role.OWNER); waitFor(hasTestTag("owner_campsites"))
        compose.onNodeWithTag("owner_campsites").performScrollToNode(hasText("Two Jack Lakeside", substring = true))
        compose.onAllNodesWithText("Two Jack Lakeside", substring = true).onFirst().performClick()
        waitFor(hasTestTag("manage_name"))
        tab("Lotteries"); waitFor(hasTestTag("owner_new_lottery"))
        tab("Campsites"); waitFor(hasTestTag("owner_campsites"))
        compose.onAllNodes(hasTestTag("manage_name"), useUnmergedTree = true).assertCountEquals(0)
    }

    @Test fun entrant_aLotterysNotice_opensItsPage_andBackReturns() {
        launch(Role.ENTRANT); waitFor(hasTestTag("explore"))
        runBlocking { store.joinWaitlist("lot-two-jack", "test-phone", "Adam Kent", now) }
        entrantBell()
        compose.onNodeWithTag("notification_JOINED").performSemanticsAction(SemanticsActions.OnClick)
        waitFor(hasTestTag("lottery_page"))
        androidx.test.espresso.Espresso.pressBack()
        waitFor(notifications)
    }

    private val myLotteries = hasTestTag("my_lottery_lot-two-jack")
    private val lotteryPage = hasTestTag("lottery_page")

    private fun lotteriesTabShowsTheList() {
        tab("Bookings"); waitFor(hasTestTag("entrant_bookings"))
        tab("Lotteries"); waitFor(myLotteries)
        compose.onAllNodes(lotteryPage, useUnmergedTree = true).assertCountEquals(0)
        tab("Explore"); waitFor(hasTestTag("explore"))
        compose.onAllNodes(lotteryPage, useUnmergedTree = true).assertCountEquals(0)
        tab("Lotteries"); waitFor(myLotteries)
        compose.onAllNodes(lotteryPage, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test fun entrant_afterALotterysMyLotteriesButton_theLotteriesTabStillOpensTheList() {
        launch(Role.ENTRANT); waitFor(hasTestTag("explore"))
        runBlocking { store.joinWaitlist("lot-two-jack", "test-phone", "Adam Kent", now) }
        tab("Lotteries"); waitFor(myLotteries)
        compose.onNodeWithTag("my_lottery_lot-two-jack").performSemanticsAction(SemanticsActions.OnClick)
        waitFor(lotteryPage)
        waitFor(hasText("My lotteries"))
        compose.onNodeWithText("My lotteries").performSemanticsAction(SemanticsActions.OnClick)
        waitFor(myLotteries)
        compose.onAllNodes(lotteryPage, useUnmergedTree = true).assertCountEquals(0)
        lotteriesTabShowsTheList()
    }

    @Test fun entrant_fromALotteryOpenedByItsNotice_theLotteriesTabStillOpensTheList() {
        launch(Role.ENTRANT); waitFor(hasTestTag("explore"))
        runBlocking { store.joinWaitlist("lot-two-jack", "test-phone", "Adam Kent", now) }
        entrantBell()
        compose.onNodeWithTag("notification_JOINED").performSemanticsAction(SemanticsActions.OnClick)
        waitFor(lotteryPage)
        waitFor(hasText("My lotteries"))
        compose.onNodeWithText("My lotteries").performSemanticsAction(SemanticsActions.OnClick)
        waitFor(myLotteries)
        compose.onAllNodes(lotteryPage, useUnmergedTree = true).assertCountEquals(0)
        lotteriesTabShowsTheList()
    }
}
