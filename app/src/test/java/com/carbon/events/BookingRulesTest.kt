/*
 * BookingRulesTest.kt (Vaibhav)
 *
 * Purpose: Unit tests for BookingRules.kt: overlapping stays and booked nights, editing a
 * published lottery (US 02.04.06), and one campsite's lotteries never offering the same night,
 * including refusing a lottery that doesn't fit (requireRoom).
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, November 20, 2026). Prompt: "Write tests for every part of BookingRules.kt that isn't tested yet."
 * Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookingRulesTest {
    private val now = TestData.NOW

    // ---- Filling spots that open up ----

    private fun drawn(winners: Int, free: Int) = TestData.lottery(winners = winners).copy(status = LotteryStatus.DRAWN, spotsFree = free)
    private fun entry(i: Int, status: EntryStatus) = WaitlistEntry("lot-1", "entrant-$i", "Entrant $i", now, status = status)

    // ---- Booked nights ----

    @Test fun stays_thatShareANight_overlap() {
        assertTrue(BookingPolicy.overlaps(10, 13, 12, 15))
        assertTrue("one inside the other", BookingPolicy.overlaps(10, 20, 12, 14))
    }

    @Test fun checkingOut_onTheDaySomeoneChecksIn_isNotAnOverlap() {
        assertFalse(BookingPolicy.overlaps(10, 13, 13, 15))
        assertFalse(BookingPolicy.overlaps(13, 15, 10, 13))
    }

    @Test fun takenNights_areEveryBookedNight_butNotCheckOutDays() {
        val a = entry(1, EntryStatus.WON).copy(checkInDay = 100, checkOutDay = 102)
        val b = entry(2, EntryStatus.WON).copy(checkInDay = 105, checkOutDay = 106)
        val notBooked = entry(3, EntryStatus.WON)
        val lost = entry(4, EntryStatus.LOST).copy(checkInDay = 110, checkOutDay = 112)
        assertEquals(setOf(100L, 101L, 105L), BookingPolicy.takenNights(listOf(a, b, notBooked, lost)))
    }

    @Test fun takenNights_withNoBookings_isEmpty() {
        assertTrue(BookingPolicy.takenNights(emptyList()).isEmpty())
    }

    // ---- Editing a published lottery ----

    private val open = TestData.lottery(start = now - TestData.DAY, end = now + 3 * TestData.DAY).copy(entrantCount = 4)

    @Test fun editing_aDrawnLottery_isRefused() {
        val drawn = open.copy(status = LotteryStatus.DRAWN)
        assertEquals("Winners have been drawn, so this lottery can no longer be changed.", LotteryEditPolicy.check(drawn, drawn.copy(winnerCount = 3), now))
    }

    @Test fun editing_canMoveTheCloseLater_andChangeWinners() {
        assertNull(LotteryEditPolicy.check(open, open.copy(registrationEnd = open.registrationEnd + TestData.DAY, winnerCount = 5), now))
    }

    @Test fun editing_cantMoveToAnotherCampsite() {
        assertEquals("A lottery can't be moved to another campsite.", LotteryEditPolicy.check(open, open.copy(campsiteId = "elsewhere"), now))
    }

    @Test fun editing_cantChangeTheStartOnceOpen() {
        assertEquals("Registration has already opened, so its start can't change.", LotteryEditPolicy.check(open, open.copy(registrationStart = now), now))
    }

    @Test fun editing_beforeItOpens_canMoveTheStart() {
        val later = TestData.lottery(start = now + TestData.DAY, end = now + 4 * TestData.DAY)
        assertNull(LotteryEditPolicy.check(later, later.copy(registrationStart = now + 2 * TestData.DAY), now))
    }

    @Test fun editing_theCloseMustStayInTheFuture_andAfterTheStart() {
        assertEquals("The closing time must be in the future.", LotteryEditPolicy.check(open, open.copy(registrationEnd = now), now))
        val later = TestData.lottery(start = now + 2 * TestData.DAY, end = now + 4 * TestData.DAY)
        assertEquals("Closing must be after opening.", LotteryEditPolicy.check(later, later.copy(registrationEnd = now + TestData.DAY), now))
    }

    @Test fun editing_needsAtLeastOneWinner() {
        assertEquals("Draw at least 1 winner.", LotteryEditPolicy.check(open, open.copy(winnerCount = 0), now))
    }

    @Test fun editing_cantCapBelowThePeopleAlreadyWaiting() {
        assertEquals("The cap can't be below the 4 people already on the waitlist.", LotteryEditPolicy.check(open, open.copy(waitlistCap = 3), now))
        assertNull(LotteryEditPolicy.check(open, open.copy(waitlistCap = 4), now))
    }

    // ---- One campsite's lotteries share its places a night (spots) ----

    private val nov = TestData.lottery().copy(id = "two-jack/nov-2026", bookingStartDay = 100, bookingEndDay = 110, spots = 4)

    @Test fun spotsTaken_countsOnlyLotteriesSharingANight_atTheSameCampsite() {
        val others = listOf(nov, nov.copy(id = "dec", bookingStartDay = 108, bookingEndDay = 120, spots = 1), nov.copy(id = "elsewhere", campsiteId = "tunnel"))
        // Nights 105-109 share with nov (4); nights 108-109 also share with dec (1).
        assertEquals(5, StayPeriods.spotsTaken(nov.copy(id = "new", bookingStartDay = 105, bookingEndDay = 115), others))
        // Touching check-out days share no night.
        assertEquals(0, StayPeriods.spotsTaken(nov.copy(id = "new", bookingStartDay = 90, bookingEndDay = 100), others))
        assertEquals(0, StayPeriods.spotsTaken(nov.copy(id = "new", bookingStartDay = null, bookingEndDay = null), others))
    }

    @Test fun overlappingLotteries_fit_whileTheirSpotsStayWithinTheCampsiteSize() {
        val new = nov.copy(id = "new", bookingStartDay = 105, bookingEndDay = 115, spots = 2)
        assertNull("4 + 2 fit in 6", StayPeriods.problem(new, listOf(nov), 6))
        val msg = StayPeriods.problem(new.copy(spots = 3), listOf(nov), 6)
        assertEquals("Two Jack Lakeside has 6 spots a night and other lotteries already take 4 on some of these nights, so this lottery can have at most 2 there.", msg)
        assertTrue(StayPeriods.problem(new, listOf(nov.copy(spots = 6)), 6)!!.contains("already full"))
        assertNull("an unknown campsite isn't checked", StayPeriods.problem(new.copy(spots = 9), listOf(nov), null))
    }

    @Test fun theStore_refusesALotteryThatOverfillsTheCampsite_andAnEditIntoOne() = kotlinx.coroutines.runBlocking {
        val store = InMemoryEventsStore()
        val siteId = store.createCampsite(TestData.campsite()) // 6 places a night
        val nov = nov.copy(campsiteId = siteId)
        val first = store.createLottery(nov)
        assertTrue(runCatching { store.createLottery(nov.copy(bookingStartDay = 108, bookingEndDay = 112, spots = 3)) }.exceptionOrNull() is LotteryEditException)
        val second = store.createLottery(nov.copy(bookingStartDay = 108, bookingEndDay = 112, spots = 2))
        val edit = store.snapshot.lotteries.getValue(second).copy(spots = 3)
        assertTrue(runCatching { store.updateLottery(edit, TestData.NOW) }.exceptionOrNull() is LotteryEditException)
        assertEquals(2, store.snapshot.lotteries.size)
        assertEquals(2, store.snapshot.lotteries.getValue(second).spots)
        assertTrue(first != second)
    }

    // ---- A lottery's winners book within its spots ----

    private fun booked(id: String, inDay: Long, outDay: Long) =
        WaitlistEntry("lot", id, id, 0L, EntryStatus.WON, checkInDay = inDay, checkOutDay = outDay, bookedAt = 1L)

    @Test fun aNight_isTaken_onlyOnceEverySpotIsBooked() {
        val others = listOf(booked("a", 100, 103), booked("b", 102, 104))
        assertEquals(setOf(100L, 101L, 102L, 103L), BookingPolicy.takenNights(others, 1))
        assertEquals(setOf(102L), BookingPolicy.takenNights(others, 2))
        assertEquals(emptySet<Long>(), BookingPolicy.takenNights(others, 3))
    }

    // ---- Room at a campsite ----

    @Test fun requireRoom_letsALotteryThatFitsThrough() {
        val lot = TestData.lottery().copy(bookingStartDay = 20_500L, bookingEndDay = 20_505L, spots = 2)
        val other = TestData.lottery(id = "lot-2").copy(bookingStartDay = 20_503L, bookingEndDay = 20_508L, spots = 2)
        StayPeriods.requireRoom(lot, listOf(other), 4)
        StayPeriods.requireRoom(lot, listOf(other), null)
    }

    @Test fun requireRoom_refusesALotteryThatDoesntFit() {
        val lot = TestData.lottery().copy(bookingStartDay = 20_500L, bookingEndDay = 20_505L, spots = 2)
        val other = TestData.lottery(id = "lot-2").copy(bookingStartDay = 20_503L, bookingEndDay = 20_508L, spots = 2)
        val refused = runCatching { StayPeriods.requireRoom(lot, listOf(other), 3) }.exceptionOrNull()
        assertTrue(refused is LotteryEditException)
        assertTrue(refused!!.message!!.contains("at most 1"))
    }
}
