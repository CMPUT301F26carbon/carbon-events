/*
 * LotteriesTest.kt (Suvir)
 *
 * Purpose: Compose tests for Lotteries.kt: My Lotteries shows open entries and results (US 01.03.01, US 01.03.02), a card
 * opens the lottery's page (not the campsite's) with room between a winner's row and its Choose your dates
 * button, and Notifications lists them; tapping a lottery's notice opens that lottery.
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, November 6, 2026). Prompt: "Write
 * a test file for each source file that has none." Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LotteriesTest {
    @get:Rule val compose = createComposeRule()
    private val open = TestData.lottery("lot-open")
    private val drawn = TestData.lottery("lot-drawn", campsiteId = "lake-louise").copy(status = LotteryStatus.DRAWN, drawnAt = TestData.NOW - 1)
    private val store = InMemoryEventsStore(EventsSnapshot(
        campsites = mapOf("two-jack" to TestData.campsite(), "lake-louise" to TestData.campsite("lake-louise", "Lake Louise Tent Sites")),
        lotteries = mapOf(open.id to open, drawn.id to drawn),
        entries = listOf(WaitlistEntry(open.id, "maya", "Maya Chen", TestData.NOW), WaitlistEntry(drawn.id, "maya", "Maya Chen", TestData.NOW, EntryStatus.WON)),
        notifications = listOf(AppNotification("n1", "maya", NotificationType.LOTTERY_WON, "You won Lake Louise Tent Sites!", "Choose your dates.", drawn.id, "lake-louise", TestData.NOW)),
    ))
    private val c = AppContainer.inMemory("maya", FixedClock(TestData.NOW), store)

    @Test fun myLotteries_showsAnOpenEntry() {
        compose.setContent { EventsTheme { MyLotteriesScreen(c, onOpen = {}, onExplore = {}, onNotifications = {}) } }
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("my_lottery_lot-open")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("my_lottery_lot-open").assertExists()
    }

    @Test fun tappingAnEntry_opensTheLotterysPage_notTheCampsites() {
        val opened = mutableListOf<String>()
        compose.setContent { EventsTheme { MyLotteriesScreen(c, onOpen = { opened += it }, onExplore = {}, onNotifications = {}) } }
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("my_lottery_lot-open")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("my_lottery_lot-open").performClick()
        assertEquals(listOf("lot-open"), opened)
    }

    @Test fun aWinnersCard_opensTheLottery_andItsButtonStillBooks() {
        val opened = mutableListOf<String>(); val booked = mutableListOf<String>()
        compose.setContent { EventsTheme { MyLotteriesScreen(c, onOpen = { opened += it }, onExplore = {}, onNotifications = {}, onBook = { booked += it }) } }
        compose.onNodeWithText("Results", substring = true).performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("book_lot-drawn")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("book_lot-drawn").performClick()
        assertEquals(listOf("lot-drawn"), booked)
        assertTrue(opened.isEmpty())
        compose.onNodeWithText("You won!", substring = true, ignoreCase = true, useUnmergedTree = true).performClick()
        assertEquals(listOf("lot-drawn"), opened)
    }

    @Test fun aWinnersCard_leavesRoomAboveTheButton() {
        compose.setContent { EventsTheme { MyLotteriesScreen(c, onOpen = {}, onExplore = {}, onNotifications = {}) } }
        compose.onNodeWithText("Results", substring = true).performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("book_lot-drawn")).fetchSemanticsNodes().isNotEmpty() }
        val tag = compose.onNodeWithText("You won!", substring = true, ignoreCase = true, useUnmergedTree = true).getBoundsInRoot()
        val button = compose.onNodeWithTag("book_lot-drawn").getBoundsInRoot()
        assertTrue("at least 12dp between the row and the button", (button.top - tag.bottom).value >= 12f)
    }

    @Test fun tappingALotteryNotice_opensThatLottery() {
        val lotteries = mutableListOf<String>(); val campsites = mutableListOf<String>()
        compose.setContent { EventsTheme { NotificationsScreen(c, onBack = {}, onOpen = { campsites += it }, onLottery = { lotteries += it }) } }
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("notification_LOTTERY_WON")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("notification_LOTTERY_WON").performClick()
        assertEquals(listOf(drawn.id), lotteries)
        assertTrue(campsites.isEmpty())
    }

    @Test fun notifications_listTheWin() {
        compose.setContent { EventsTheme { NotificationsScreen(c, onBack = {}, onOpen = {}) } }
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("notification_LOTTERY_WON")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("You won Lake Louise Tent Sites!").assertExists()
    }
}
