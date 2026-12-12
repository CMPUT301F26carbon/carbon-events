/*
 * OwnerLotteriesListTest.kt (Aditya)
 *
 * Purpose: Compose UI tests for the owner's Lotteries list (OwnerLotteriesScreen in OwnerLotteries.kt):
 * each row is titled with the lottery's name and says which campsite it's for, and the invitations
 * sent for a lottery show inside that lottery's row, named by the campsite invited, instead of in a
 * separate box (US 02.04.08), lotteries are split into Live Now, Opening Soon and Recently Drawn, and
 * on a waiting list the owner can message anyone, selected or not (US 02.12.01). New lotteries start
 * from the Add button at the top right.
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, December 2, 2026). Prompt: "Write
 * tests for the owner's lottery list showing lottery names and the invitations sent under each one."
 * Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Parks Lodge's "Winter Weekends" lottery at its Gym campsite, with Tunnel Mountain invited. */
@RunWith(AndroidJUnit4::class)
class OwnerLotteriesListTest {
    @get:Rule val compose = createComposeRule()
    private val now = TestData.NOW
    private val gym = TestData.campsite("gym", "Gym").copy(ownerId = "owner-1", location = "Delhi")
    private val lot = TestData.lottery(id = "lot-gym", campsiteId = "gym").copy(name = "Winter Weekends", campsiteName = "Gym", ownerId = "owner-1", groupId = "grp-1")
    private fun invite(id: String, site: String, status: InviteStatus, groupId: String = "grp-1") = LotteryInvite(
        id, groupId, "owner-1", "Parks Lodge", "gym", "Gym", site.lowercase().replace(" ", "-"), site, "owner-2",
        lot.registrationStart, lot.registrationEnd, null, null, lot.winnerCount, null, status, lotteryName = lot.title,
    )

    private var newTapped = 0

    private fun show(vararg invites: LotteryInvite, more: List<Lottery> = emptyList()) {
        val store = InMemoryEventsStore(EventsSnapshot(
            campsites = mapOf("gym" to gym), lotteries = (listOf(lot) + more).associateBy { it.id }, invites = invites.toList(),
        ))
        val c = AppContainer.inMemory("owner-1", FixedClock(now), store)
        compose.setContent { EventsTheme { OwnerLotteriesScreen(c, onOpen = {}, onNew = { newTapped++ }) } }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("owner_lottery_${lot.id}").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun inRow(text: String) = hasText(text, substring = true) and hasAnyAncestor(hasTestTag("owner_lottery_${lot.id}"))

    @Test fun aRow_isTitledWithTheLotterysName_andSaysWhichCampsiteItsFor() {
        show()
        compose.onNode(inRow("Winter Weekends"), useUnmergedTree = true).assertExists()
        compose.onNode(inRow("Gym · Delhi"), useUnmergedTree = true).assertExists()
    }

    @Test fun invitationsSent_showInsideTheirLotterysRow_namedByTheCampsiteInvited() {
        show(invite("inv-1", "Tunnel Mountain", InviteStatus.PENDING), invite("inv-2", "Lake Louise", InviteStatus.ACCEPTED))
        compose.onNode(inRow("Tunnel Mountain"), useUnmergedTree = true).assertExists()
        compose.onNode(hasText("WAITING") and hasAnyAncestor(hasTestTag("owner_lottery_${lot.id}")), useUnmergedTree = true).assertExists()
        compose.onNode(inRow("Lake Louise"), useUnmergedTree = true).assertExists()
        compose.onNode(hasText("JOINED") and hasAnyAncestor(hasTestTag("owner_lottery_${lot.id}")), useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Invitations you sent").assertDoesNotExist()
    }

    @Test fun anInvitationForALotteryNoLongerListed_stillShows() {
        show(invite("inv-3", "Banff Hollow", InviteStatus.PENDING, groupId = "grp-gone"))
        compose.onNodeWithText("Banff Hollow", substring = true).assertExists()
    }

    @Test fun lotteries_areSplitIntoLiveNow_openingSoon_andRecentlyDrawn() {
        val soon = TestData.lottery(id = "lot-soon", campsiteId = "gym", start = now + TestData.DAY, end = now + 5 * TestData.DAY)
            .copy(name = "Spring Opening", campsiteName = "Gym", ownerId = "owner-1")
        val drawn = TestData.lottery(id = "lot-drawn", campsiteId = "gym", start = now - 5 * TestData.DAY, end = now - TestData.DAY)
            .copy(name = "Autumn Draw", campsiteName = "Gym", ownerId = "owner-1", status = LotteryStatus.DRAWN, drawnAt = now - TestData.DAY)
        show(more = listOf(soon, drawn))
        compose.onNodeWithText("Live Now · 1").assertExists()
        compose.onNodeWithText("Opening Soon · 1").assertExists()
        compose.onNodeWithText("Recently Drawn").assertExists()
        compose.onNode(hasText("Spring Opening") and hasAnyAncestor(hasTestTag("owner_lottery_lot-soon")), useUnmergedTree = true).assertExists()
        compose.onNode(hasText("Opens", substring = true) and hasAnyAncestor(hasTestTag("owner_lottery_lot-soon")), useUnmergedTree = true).assertExists()
        val live = compose.onNodeWithText("Live Now · 1").getBoundsInRoot().top
        val opening = compose.onNodeWithText("Opening Soon · 1").getBoundsInRoot().top
        val past = compose.onNodeWithText("Recently Drawn").getBoundsInRoot().top
        org.junit.Assert.assertTrue("in that order", live < opening && opening < past)
    }

    @Test fun onTheWaitingList_theOwnerCanMessageSomeoneNotSelected() {
        val drawn = lot.copy(status = LotteryStatus.DRAWN, drawnAt = now)
        val store = InMemoryEventsStore(EventsSnapshot(
            campsites = mapOf("gym" to gym), lotteries = mapOf(drawn.id to drawn),
            entries = listOf(
                WaitlistEntry(drawn.id, "wren", "Wren Won", now - TestData.DAY, EntryStatus.WON),
                WaitlistEntry(drawn.id, "lee", "Lee Lost", now - TestData.DAY, EntryStatus.LOST),
            ),
        ))
        compose.setContent { EventsTheme { WaitlistScreen(AppContainer.inMemory("owner-1", FixedClock(now), store), drawn.id, onBack = {}) } }
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Lee Lost", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Message Lee Lost", useUnmergedTree = true).assertExists()
    }

    @Test fun theAddButtonAtTheTopRight_startsANewLottery_aboveTheList() {
        show()
        compose.onNodeWithTag("owner_new_lottery").assertIsDisplayed()
        compose.onNodeWithText("New lottery").assertDoesNotExist()
        val add = compose.onNodeWithTag("owner_new_lottery").getBoundsInRoot()
        val row = compose.onNodeWithTag("owner_lottery_${lot.id}").getBoundsInRoot()
        org.junit.Assert.assertTrue("above the list", add.bottom <= row.top)
        compose.onNodeWithTag("owner_new_lottery").performClick()
        org.junit.Assert.assertEquals(1, newTapped)
    }
}
