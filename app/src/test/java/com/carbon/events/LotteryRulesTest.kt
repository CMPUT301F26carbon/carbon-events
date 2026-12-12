/*
 * LotteryRulesTest.kt (Vaibhav)
 *
 * Purpose: Unit tests for LotteryRules.kt that no other test calls directly: filling spots a
 * winner gave back (after US 01.04.03), but not once the stays are over, the notice for a
 * rejected reservation, the notice for joining a waiting list (US 01.02.01), and which entries a
 * deleted profile takes off the list.
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, November 20, 2026). Prompt: "Write tests for every part of LotteryRules.kt that isn't tested yet."
 * Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LotteryRulesTest {
    private val now = TestData.NOW

    // ---- Filling spots that open up ----

    private fun drawn(winners: Int, free: Int) = TestData.lottery(winners = winners).copy(status = LotteryStatus.DRAWN, spotsFree = free)
    private fun entry(i: Int, status: EntryStatus) = WaitlistEntry("lot-1", "entrant-$i", "Entrant $i", now, status = status)

    @Test fun fillSpots_promotesOnlyAsManyAsHaveOpened() {
        val list = listOf(entry(1, EntryStatus.WON), entry(2, EntryStatus.LOST), entry(3, EntryStatus.LOST), entry(4, EntryStatus.LOST))
        val result = LotteryDrawer.fillSpots(drawn(winners = 2, free = 1), list, now, Random(7))
        assertEquals(1, result.entries.size)
        assertTrue(result.entries.all { it.status == EntryStatus.WON })
        assertTrue(result.entries.single().entrantId in setOf("entrant-2", "entrant-3", "entrant-4"))
    }

    @Test fun fillSpots_tellsEachPromotedEntrant() {
        val list = listOf(entry(2, EntryStatus.LOST), entry(3, EntryStatus.LOST))
        val result = LotteryDrawer.fillSpots(drawn(winners = 2, free = 2), list, now, Random(1))
        assertEquals(result.winnerIds, result.notifications.map { it.recipientId }.toSet())
        result.notifications.forEach {
            assertEquals(NotificationType.SPOT_OPENED, it.type)
            assertEquals("A spot opened at Two Jack Lakeside!", it.title)
            assertEquals(now, it.createdAt)
        }
    }

    @Test fun fillSpots_withEveryWinnerStillIn_promotesNobody() {
        val list = listOf(entry(1, EntryStatus.WON), entry(2, EntryStatus.WON), entry(3, EntryStatus.LOST))
        assertTrue(LotteryDrawer.fillSpots(drawn(winners = 2, free = 1), list, now).entries.isEmpty())
    }

    @Test fun fillSpots_withNobodyLeftToDraw_promotesNobody() {
        val list = listOf(entry(1, EntryStatus.WON), entry(2, EntryStatus.DECLINED))
        assertTrue(LotteryDrawer.fillSpots(drawn(winners = 2, free = 1), list, now).entries.isEmpty())
    }

    @Test fun fillSpots_neverPromotesPeopleStillWaitingOrWhoDeclined() {
        val list = listOf(entry(1, EntryStatus.WAITING), entry(2, EntryStatus.DECLINED), entry(3, EntryStatus.LOST))
        val result = LotteryDrawer.fillSpots(drawn(winners = 3, free = 3), list, now)
        assertEquals(setOf("entrant-3"), result.winnerIds)
    }

    // ---- Notices ----

    @Test fun rejectedNotice_givesTheReason() {
        val n = LotteryDrawer.rejectedNotice(TestData.lottery(), "entrant-1", "Site closed for repairs", now)
        assertEquals(NotificationType.REJECTED, n.type)
        assertEquals("entrant-1", n.recipientId)
        assertEquals("Reservation at Two Jack Lakeside rejected", n.title)
        assertTrue(n.body.contains("Site closed for repairs"))
        assertEquals("lot-1", n.lotteryId)
    }

    @Test fun rejectedNotice_withoutAReason_saysSo() {
        assertTrue(LotteryDrawer.rejectedNotice(TestData.lottery(), "entrant-1", "  ", now).body.contains("no reason given"))
    }

    // ---- No spots offered once the stays are over ----

    @Test fun aSpotGivenBackAfterTheStaysEnded_goesToNobody() {
        val today = dayOf(now)
        val over = drawn(winners = 2, free = 1).copy(bookingStartDay = today - 10, bookingEndDay = today)
        val list = listOf(entry(1, EntryStatus.WON), entry(2, EntryStatus.LOST))
        val result = LotteryDrawer.fillSpots(over, list, now)
        assertTrue(result.entries.isEmpty())
        assertTrue("nobody is told about nights that have passed", result.notifications.isEmpty())
    }

    @Test fun aSpotGivenBackBeforeTheLastNight_isStillOffered() {
        val today = dayOf(now)
        val lastNightTonight = drawn(winners = 2, free = 1).copy(bookingStartDay = today - 10, bookingEndDay = today + 1)
        val list = listOf(entry(1, EntryStatus.WON), entry(2, EntryStatus.LOST))
        assertEquals(setOf("entrant-2"), LotteryDrawer.fillSpots(lastNightTonight, list, now).winnerIds)
    }

    @Test fun nightsLeft_dependOnTheBookingPeriod() {
        val today = dayOf(now)
        assertTrue("no period set yet", LotteryDrawer.hasNightsLeft(drawn(1, 1).copy(bookingStartDay = null, bookingEndDay = null), now))
        assertTrue(LotteryDrawer.hasNightsLeft(drawn(1, 1).copy(bookingStartDay = today + 2, bookingEndDay = today + 9), now))
        assertTrue(!LotteryDrawer.hasNightsLeft(drawn(1, 1).copy(bookingStartDay = today - 9, bookingEndDay = today - 2), now))
    }

    @Test fun deletingAProfile_takesOffWaitingEntries_andLosingOnesWhileSpotsCanBeRedrawn() {
        val today = dayOf(now)
        val open = drawn(1, 1).copy(bookingStartDay = today + 2, bookingEndDay = today + 9)
        val over = open.copy(bookingStartDay = today - 9, bookingEndDay = today - 2)
        fun entry(status: EntryStatus) = WaitlistEntry(open.id, "me", "Me", now, status)
        assertTrue("waiting for the draw", LotteryDrawer.leavesOnDelete(open, entry(EntryStatus.WAITING), now))
        assertTrue("lost, a spot could still come back", LotteryDrawer.leavesOnDelete(open, entry(EntryStatus.LOST), now))
        assertTrue("lost, stays are over: kept as a result", !LotteryDrawer.leavesOnDelete(over, entry(EntryStatus.LOST), now))
        assertTrue("won is handled by giving the spot back", !LotteryDrawer.leavesOnDelete(open, entry(EntryStatus.WON), now))
    }

    // ---- Joining ----

    @Test fun joinedNotice_namesTheLottery_andWhenTheDrawIs() {
        val lot = TestData.lottery().copy(name = "Winter Weekends")
        val n = LotteryDrawer.joinedNotice(lot, "maya", now)
        assertEquals("maya", n.recipientId)
        assertEquals(NotificationType.JOINED, n.type)
        assertEquals("You joined Winter Weekends", n.title)
        assertTrue(n.body.contains(formatDayTime(lot.registrationEnd)))
        assertEquals(lot.id, n.lotteryId)
        assertEquals("two-jack", n.campsiteId)
        assertEquals(now, n.createdAt)
    }
}
