/*
 * SlotsNoticeTest.kt (Vaibhav)
 *
 * Purpose: Unit tests for the slots update after a winner books (LotteryRules.kt and
 * InMemoryEventsStore.kt): one slot is one guest for one night, out of the campsite's guests times
 * the nights in the booking period, and every winner and the owner are told.
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, November 30, 2026). Prompt: "Write
 * tests for the slots-booked notice." Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Two Jack Lakeside with a 14-night stay period and 2 spots a night, won by Maya and Sam. */
class SlotsNoticeTest {
    private val now = TestData.NOW
    private val today = dayOf(now)
    private val site = TestData.campsite().copy(maxOccupancy = 6)
    private val lot = TestData.lottery(winners = 2).copy(status = LotteryStatus.DRAWN, drawnAt = now, bookingStartDay = today + 5, bookingEndDay = today + 19, spots = 2)
    private fun won(id: String, nights: Int = 0, guests: Int = 1) = WaitlistEntry(lot.id, id, id, now, EntryStatus.WON, wonAt = now)
        .let { if (nights == 0) it else it.copy(checkInDay = today + 6, checkOutDay = today + 6 + nights, guests = guests) }

    @Test fun slots_countCampsiteNights_outOfSpotsTimesThePeriod() {
        val notes = LotteryDrawer.slotsNotices(lot, site, listOf(won("maya", 2, 4), won("sam", 3, 2), WaitlistEntry(lot.id, "lee", "Lee", now, EntryStatus.LOST)), now)
        assertEquals(setOf("maya", "sam", lot.ownerId), notes.map { it.recipientId }.toSet())
        assertTrue(notes.all { it.type == NotificationType.SLOTS && it.body == "5 slots booked · 23 left." })
        assertEquals("${lot.campsiteName} · bookings", notes.first().title)
    }

    @Test fun noStayPeriod_orNoCampsite_sendsNothing() {
        assertTrue(LotteryDrawer.slotsNotices(lot.copy(bookingStartDay = null, bookingEndDay = null), site, listOf(won("maya", 2)), now).isEmpty())
        assertTrue(LotteryDrawer.slotsNotices(lot, null, listOf(won("maya", 2)), now).isEmpty())
    }

    @Test fun booking_inTheStore_tellsEveryWinnerAndTheOwner() = runTest {
        val store = InMemoryEventsStore(EventsSnapshot(
            campsites = mapOf(site.id to site), lotteries = mapOf(lot.id to lot), entries = listOf(won("maya"), won("sam")),
        ))
        store.bookDates(lot.id, "maya", today + 6, today + 8, now, 4, true)
        val told = store.snapshot.notifications.filter { it.type == NotificationType.SLOTS }
        assertEquals(setOf("maya", "sam", lot.ownerId), told.map { it.recipientId }.toSet())
        assertTrue(told.all { it.body == "2 slots booked · 26 left." })
    }

    @Test fun theSlotsUpdate_isAResultsNotification() {
        assertEquals("slots", NotificationType.SLOTS.word)
        assertEquals(NotificationType.SLOTS, NotificationType.of("slots"))
        assertTrue(NotificationPrefs(results = true).allows(NotificationType.SLOTS))
        assertTrue(!NotificationPrefs(results = false).allows(NotificationType.SLOTS))
    }
}
