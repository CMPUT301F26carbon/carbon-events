/*
 * BookedDatesTest.kt (Vaibhav)
 *
 * Purpose: Compose UI (intent) tests for the owner's Booked dates card on Bookings (US 02.06.01): it
 * counts the nights booked in the two weeks shown instead of "of 14 nights", names every month
 * the two weeks cover, moves on to later weeks and back (never before today), and tapping a day
 * says who is staying that night and where, or that no one is.
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, December 2, 2026). Prompt: "Write
 * tests for the owner's booked dates card: the count, the month, later weeks and tapping a day."
 * Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Parks Lodge's Two Jack Lakeside, with Maya Chen staying soon and Lee Park three weeks out. */
@RunWith(AndroidJUnit4::class)
class BookedDatesTest {
    @get:Rule val compose = createComposeRule()
    private val now = TestData.NOW
    private val today = dayOf(now)

    private fun stay(id: String, name: String, from: Long, to: Long) = WaitlistEntry(
        "lot-two-jack", id, name, now - 10 * TestData.DAY, EntryStatus.WON, from, to, now - TestData.DAY,
        "two-jack", "Two Jack Lakeside", "owner-1", guests = 2,
    )

    private fun show() {
        val store = InMemoryEventsStore(EventsSnapshot(
            campsites = mapOf("two-jack" to TestData.campsite()),
            lotteries = mapOf("lot-two-jack" to TestData.lottery(id = "lot-two-jack").copy(ownerId = "owner-1")),
            entries = listOf(stay("maya", "Maya Chen", today + 1, today + 3), stay("lee", "Lee Park", today + 20, today + 23)),
        ))
        compose.setContent { EventsTheme { OwnerBookingsScreen(AppContainer.inMemory("owner-1", FixedClock(now), store)) } }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("booked_day_${today + 1}").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun inCard(text: String) = hasText(text, substring = true) and hasAnyAncestor(hasTestTag("booked_dates"))

    @Test fun theCount_isTheNightsBookedInTheseTwoWeeks() {
        show()
        compose.onNode(inCard("2 nights booked"), useUnmergedTree = true).assertExists()
        compose.onNode(inCard("of 14"), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun tappingABookedDay_saysWhosStayingAndWhere() {
        show()
        compose.onNodeWithTag("booked_day_${today + 1}").performClick()
        compose.onNode(hasText("Maya Chen", substring = true) and hasAnyAncestor(hasTestTag("booked_day_detail")), useUnmergedTree = true).assertExists()
        compose.onNode(hasText("Two Jack Lakeside", substring = true) and hasAnyAncestor(hasTestTag("booked_day_detail")), useUnmergedTree = true).assertExists()
    }

    @Test fun tappingAFreeDay_saysNoOnesBooked() {
        show()
        compose.onNodeWithTag("booked_day_${today + 5}").performClick()
        compose.onNode(hasText("No one booked", substring = true) and hasAnyAncestor(hasTestTag("booked_day_detail")), useUnmergedTree = true).assertExists()
    }

    @Test fun laterWeeks_showLaterStays_andBackReturns() {
        show()
        compose.onNodeWithTag("booked_next").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("booked_day_${today + 20}").fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(inCard("3 nights booked"), useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("booked_day_${today + 1}").assertDoesNotExist()
        compose.onNodeWithTag("booked_prev").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("booked_day_${today + 1}").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun itNeverGoesBeforeToday() {
        show()
        compose.onNodeWithTag("booked_prev").assertIsNotEnabled()
        compose.onNodeWithTag("booked_day_${today - 1}").assertDoesNotExist()
    }

    @Test fun theTitle_namesEveryMonthTheWeeksCover() {
        val dec20 = java.time.LocalDate.of(2026, 12, 20).toEpochDay()
        val nov1 = java.time.LocalDate.of(2026, 11, 1).toEpochDay()
        val nov20 = java.time.LocalDate.of(2026, 11, 20).toEpochDay()
        assertEquals("Nov 2026", bookedRangeLabel(nov1, nov1 + 13))
        assertEquals("Nov – Dec 2026", bookedRangeLabel(nov20, nov20 + 13))
        assertEquals("Dec 2026 – Jan 2027", bookedRangeLabel(dec20, dec20 + 13))
    }
}
