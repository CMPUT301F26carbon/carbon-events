/*
 * ProfileDeletionTest.kt (Rayner)
 *
 * Purpose: Unit tests for what deleting a profile does to the person's lottery entries: open
 * waiting lists are left, a won spot that hasn't been stayed in goes back to the lottery, and
 * finished stays stay in the owner's records (US 01.08.01, US 03.02.01); and
 * after registration closes the person still comes off the list, so no draw or re-draw picks them.
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, November 16, 2026). Prompt: "Write
 * tests for what deleting a profile does to waiting lists and reservations." Reviewed, edited and
 * run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

/** The sample data: an open list (Two Jack) and a drawn lottery with two booked winners (Johnston Canyon). */
class ProfileDeletionTest {
    private val now = TestData.NOW
    private val store = InMemoryEventsStore(SampleData.snapshot(now))

    private fun person(i: Int) = UserProfile("sample-entrant-$i", "Entrant $i", "entrant$i@example.com")
    private fun entry(lotteryId: String, i: Int) = store.snapshot.entries.firstOrNull { it.lotteryId == lotteryId && it.entrantId == "sample-entrant-$i" }
    private fun lottery(id: String) = store.snapshot.lotteries.getValue(id)

    @Test fun deleting_leavesOpenWaitingLists_andLowersTheCount() = runTest {
        val before = lottery("lot-two-jack").entrantCount
        store.deleteProfile(person(2), now)
        assertNull(entry("lot-two-jack", 2))
        assertEquals(before - 1, lottery("lot-two-jack").entrantCount)
    }

    @Test fun deleting_givesBackABookedStayThatHasNotFinished() = runTest {
        val free = lottery("lot-johnston").spotsFree
        store.deleteProfile(person(1), now) // their stay is in progress
        assertEquals(EntryStatus.CANCELLED, entry("lot-johnston", 1)!!.status)
        assertEquals(free + 1, lottery("lot-johnston").spotsFree)
    }

    @Test fun deleting_keepsAFinishedStayInTheOwnersRecords() = runTest {
        val free = lottery("lot-johnston").spotsFree
        store.deleteProfile(person(0), now) // their stay ended two days ago
        assertEquals(EntryStatus.WON, entry("lot-johnston", 0)!!.status)
        assertEquals(free, lottery("lot-johnston").spotsFree)
    }

    @Test fun deleting_takesALosingEntryOff_whileASpotCouldStillBeRedrawn() = runTest {
        store.deleteProfile(person(3), now) // Johnston Canyon's stays are still going
        assertNull(entry("lot-johnston", 3))
    }

    @Test fun deleting_leavesOtherPeoplesEntriesAlone() = runTest {
        val others = store.snapshot.entries.filter { it.entrantId != "sample-entrant-2" }
        store.deleteProfile(person(2), now)
        assertEquals(others, store.snapshot.entries.filter { it.entrantId != "sample-entrant-2" })
    }

    @Test fun wonSpot_goesBackOnlyWhileTheStayIsAhead() {
        val today = dayOf(now)
        val won = WaitlistEntry("lot", "me", "Me", now, EntryStatus.WON)
        assertTrue("won, not booked yet", won.givesSpotBackOnDelete(now))
        assertTrue("stay ends today", won.copy(checkInDay = today - 2, checkOutDay = today).givesSpotBackOnDelete(now))
        assertFalse("stay ended yesterday", won.copy(checkInDay = today - 3, checkOutDay = today - 1).givesSpotBackOnDelete(now))
        assertFalse("never won", won.copy(status = EntryStatus.WAITING).givesSpotBackOnDelete(now))
    }

    // ---- After registration has closed ----

    /** A lottery that closed an hour ago, not drawn yet, with entrants 0 to 2 waiting. */
    private fun closed(): InMemoryEventsStore {
        val lot = TestData.lottery().copy(registrationStart = now - 7_200_000L, registrationEnd = now - 3_600_000L, winnerCount = 1, entrantCount = 3)
        return InMemoryEventsStore(EventsSnapshot(
            campsites = mapOf(lot.campsiteId to TestData.campsite()),
            lotteries = mapOf(lot.id to lot),
            entries = (0..2).map { WaitlistEntry(lot.id, "sample-entrant-$it", "Entrant $it", now - 5_000_000L) },
        ))
    }

    @Test fun deletingAfterRegistrationCloses_stillTakesYouOffTheList() = runTest {
        val s = closed()
        val lot = s.snapshot.lotteries.values.single()
        s.deleteProfile(person(0), now)
        assertNull(s.snapshot.entries.firstOrNull { it.entrantId == "sample-entrant-0" })
        assertEquals(2, s.snapshot.lotteries.getValue(lot.id).entrantCount)
        s.runDrawIfDue(lot.id, now)
        assertTrue(s.snapshot.entries.none { it.entrantId == "sample-entrant-0" })
    }

    @Test fun someoneWhoLostAndDeleted_isntPickedForASpotGivenBack() = runTest {
        val s = closed()
        val lot = s.snapshot.lotteries.values.single()
        s.runDrawIfDue(lot.id, now)
        val winner = s.snapshot.entries.single { it.status == EntryStatus.WON }.entrantId
        val (leaving, staying) = s.snapshot.entries.filter { it.status == EntryStatus.LOST }.map { it.entrantId }
        s.deleteProfile(UserProfile(leaving, "Leaving", ""), now)
        s.giveUpSpot(lot.id, winner, now)
        s.fillFreeSpots(lot.id, now)
        assertEquals(EntryStatus.WON, s.snapshot.entries.single { it.entrantId == staying }.status)
        assertNull(s.snapshot.entries.firstOrNull { it.entrantId == leaving })
    }
}
