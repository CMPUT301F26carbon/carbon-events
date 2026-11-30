/*
 * LotteryClosingTest.kt (Suvir)
 *
 * Purpose: Unit tests for Close lottery and shared-lottery invitations: only the owner who created
 * a lottery can close it, closing ends the waitlist for their campsites and the draw runs, other
 * owners' campsites follow, invitations put aside to answer later can still be accepted with the
 * spots chosen, and none can be answered once the lottery has closed.
 *
 * AI use: written with AI assistance (November 30, 2026). Prompt: "Write
 * tests for closing a lottery and answering invitations later." Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Parks Lodge hosts "Summer Weekends" at Two Jack Lakeside and invited Jasper's Whistlers Hollow. */
class LotteryClosingTest {
    private val now = TestData.NOW
    private val day = TestData.DAY
    private val today = dayOf(now)
    private val twoJack = TestData.campsite("two-jack", "Two Jack Lakeside", owner = "parks")
    private val whistlers = TestData.campsite("whistlers", "Whistlers Hollow", "Jasper, AB", owner = "jasper")
    private val host = Lottery(
        "two-jack/jul", "two-jack", "Two Jack Lakeside", "parks", now - day, now + 3 * day, 2,
        bookingStartDay = today + 10, bookingEndDay = today + 14, groupId = "grp-1", name = "Summer Weekends", hostId = "parks",
    )
    private val invite = LotteryInvite(
        "inv-1", "grp-1", "parks", "Parks Lodge", "two-jack", "Two Jack Lakeside", "whistlers", "Whistlers Hollow", "jasper",
        host.registrationStart, host.registrationEnd, host.bookingStartDay, host.bookingEndDay, 2, null, lotteryName = "Summer Weekends",
    )
    private fun store() = InMemoryEventsStore(EventsSnapshot(
        campsites = mapOf(twoJack.id to twoJack, whistlers.id to whistlers), lotteries = mapOf(host.id to host), invites = listOf(invite),
    ))

    @Test fun onlyTheHost_canClose_andOnlyWhileTheWaitlistIsOpen() {
        assertTrue(LotteryClosing.canClose(host, "parks", now))
        assertFalse(LotteryClosing.canClose(host, "jasper", now))
        assertFalse("not open yet", LotteryClosing.canClose(host, "parks", host.registrationStart - 1))
        assertFalse("already closed", LotteryClosing.canClose(host, "parks", host.registrationEnd))
        assertFalse("an older lottery without a host is its owner's", LotteryClosing.canClose(host.copy(hostId = ""), "jasper", now))
    }

    @Test fun closing_endsTheWaitlistNow_andTheDrawRuns() = runTest {
        val store = store()
        LotteryClosing.close(store, host, listOf(host), "parks", now)
        val closed = store.observeLottery(host.id).first()!!
        assertEquals(now, closed.registrationEnd)
        assertEquals(now, closed.closedAt)
        assertTrue(closed.isDrawDue(now))
        assertTrue(store.runDrawIfDue(host.id, now))
    }

    @Test fun anotherOwner_cantClose() = runTest {
        val e = runCatching { LotteryClosing.close(store(), host, listOf(host), "jasper", now) }.exceptionOrNull()
        assertEquals("Only the owner who created this lottery can close it.", e?.message)
    }

    @Test fun later_keepsTheInvitation_whichCanStillBeAccepted_withTheSpotsChosen() = runTest {
        val store = store()
        store.postponeInvite("inv-1", "jasper", now)
        assertEquals(InviteStatus.LATER, store.observeInvitesTo("jasper").first().single().status)
        val id = store.answerInvite("inv-1", "jasper", true, now, spots = 3)
        val theirs = store.observeLottery(id!!).first()!!
        assertEquals(3, theirs.spots)
        assertEquals("the inviting owner stays the host", "parks", theirs.host)
        assertEquals("Summer Weekends", theirs.name)
    }

    @Test fun afterTheHostCloses_invitationsNoLongerWork_andTheOtherCampsitesFollow() = runTest {
        val store = store()
        val theirs = store.observeLottery(store.answerInvite("inv-1", "jasper", true, now)!!).first()!!
        // A second invitation that was never answered.
        val unanswered = invite.copy(id = "inv-2", campsiteId = "tunnel", campsiteName = "Tunnel Mountain")
        LotteryClosing.close(store, host, listOf(host, theirs), "parks", now)
        val all = store.observeLotteries().first()
        assertTrue(LotteryInvites.isClosed(unanswered, all, now))
        assertEquals(LotteryInvites.CLOSED, LotteryInvites.checkAccept(unanswered, "jasper", whistlers, now, all))
        assertEquals(listOf(theirs.id), LotteryClosing.toFollow(all.filter { it.ownerId == "jasper" }, all, now).map { it.id })
        // Jasper's phone follows: its draw scheduler closes their campsite too.
        DrawScheduler(store, FixedClock(now)).drawDue(all.filter { it.ownerId == "jasper" })
        assertNotNull(store.observeLottery(theirs.id).first()!!.closedAt)
    }

    @Test fun later_isRefused_onceTheLotteryHasClosed() = runTest {
        val store = store()
        LotteryClosing.close(store, host, listOf(host), "parks", now)
        val e = runCatching { store.postponeInvite("inv-1", "jasper", now) }.exceptionOrNull()
        assertEquals(LotteryInvites.CLOSED, e?.message)
        assertNull(store.observeInvitesTo("jasper").first().single().answeredAt)
    }
}
