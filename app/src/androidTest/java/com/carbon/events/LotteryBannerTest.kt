/*
 * LotteryBannerTest.kt (Ansh)
 *
 * Purpose: Compose UI tests for the banner that drops in at the top of the lottery page
 * (LotteryPageScreen in LotteryPage.kt) once joining or leaving goes through: it names the
 * lottery, shows only after the server confirms, and a join that fails shows no banner
 * (US 01.02.01, US 01.02.02); and the picture at the top of the page, the campsite's photo or the
 * default scene when it has none.
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, December 2, 2026). Prompt: "Write
 * tests for a banner at the top of the lottery page when someone joins or leaves." Reviewed, edited
 * and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Maya on the "Winter Weekends" lottery at Two Jack Lakeside. */
@RunWith(AndroidJUnit4::class)
class LotteryBannerTest {
    @get:Rule val compose = createComposeRule()
    private val now = TestData.NOW
    private val maya = UserProfile("maya", "Maya Chen", "maya@example.com")

    private fun show(lot: Lottery, entries: List<WaitlistEntry> = emptyList()): InMemoryEventsStore {
        val store = InMemoryEventsStore(EventsSnapshot(campsites = mapOf("two-jack" to TestData.campsite()), lotteries = mapOf(lot.id to lot), entries = entries))
        val c = AppContainer.inMemory("maya", FixedClock(now), store)
        compose.setContent { EventsTheme { LotteryPageScreen(c, maya, lot.id, onBack = {}, onCampsite = {}, onMyLotteries = {}) } }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("lottery_action").fetchSemanticsNodes().isNotEmpty() }
        return store
    }

    private fun waitForBanner() = compose.waitUntil(10_000) { compose.onAllNodesWithTag("lottery_banner").fetchSemanticsNodes().isNotEmpty() }

    @Test fun joining_dropsABannerAtTheTop_namingTheLottery() {
        val lot = TestData.lottery().copy(name = "Winter Weekends")
        val store = show(lot)
        compose.onNodeWithTag("lottery_action").performSemanticsAction(SemanticsActions.OnClick)
        waitForBanner()
        compose.onNode(hasText("You joined Winter Weekends", substring = true) and hasAnyAncestor(hasTestTag("lottery_banner")), useUnmergedTree = true).assertExists()
        assertTrue(store.snapshot.entries.any { it.entrantId == "maya" })
        val banner = compose.onNodeWithTag("lottery_banner").getBoundsInRoot()
        val button = compose.onNodeWithTag("lottery_action").getBoundsInRoot()
        assertTrue("at the top, above the button", banner.top < button.top)
    }

    @Test fun leaving_dropsABanner_sayingTheyLeft() {
        val lot = TestData.lottery().copy(name = "Winter Weekends")
        show(lot, listOf(WaitlistEntry(lot.id, "maya", "Maya Chen", now - 1_000)))
        compose.onNodeWithTag("lottery_action").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("Leave").performSemanticsAction(SemanticsActions.OnClick)
        waitForBanner()
        compose.onNode(hasText("You left Winter Weekends", substring = true) and hasAnyAncestor(hasTestTag("lottery_banner")), useUnmergedTree = true).assertExists()
    }

    @Test fun aJoinThatFails_showsNoBanner() {
        val full = TestData.lottery().copy(name = "Winter Weekends", waitlistCap = 1, entrantCount = 0)
        val store = show(full, listOf(WaitlistEntry(full.id, "sam", "Sam", now - 1_000)))
        compose.onNodeWithTag("lottery_action").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("lottery_message").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("lottery_banner").assertDoesNotExist()
        assertTrue(store.snapshot.entries.none { it.entrantId == "maya" })
    }

    @Test fun thePage_opensWithAPicture_evenWhenTheCampsiteHasNoPhoto() {
        show(TestData.lottery().copy(name = "Winter Weekends"))
        compose.onNodeWithTag("lottery_picture").assertIsDisplayed()
        val picture = compose.onNodeWithTag("lottery_picture").getBoundsInRoot()
        val title = compose.onNodeWithTag("lottery_title").getBoundsInRoot()
        assertTrue("above the name", picture.bottom <= title.top)
    }
}
