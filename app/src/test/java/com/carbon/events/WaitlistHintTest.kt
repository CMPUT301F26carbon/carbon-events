/*
 * WaitlistHintTest.kt (Aditya)
 *
 * Purpose: Unit tests for what an owner's empty waiting list says (waitlistHint in
 * OwnerLotteries.kt): when campers can join before it opens, that they can join while it's open,
 * and that no one joined once it has closed.
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, December 2, 2026). Prompt: "Write
 * tests for the empty waiting list text." Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Two Jack Lakeside lottery before, during and after its waitlist. */
class WaitlistHintTest {
    private val now = TestData.NOW
    private val day = TestData.DAY

    @Test fun beforeItOpens_saysWhenCampersCanJoin() {
        val lot = TestData.lottery(start = now + day, end = now + 3 * day)
        assertEquals("Campers can join once the waitlist opens on ${formatDayTime(lot.registrationStart)}.", waitlistHint(lot, now))
    }

    @Test fun whileItsOpen_saysCampersCanJoinNow() =
        assertEquals("The waitlist is open. Campers who join show up here.", waitlistHint(TestData.lottery(), now))

    @Test fun afterItCloses_orIsDrawn_saysNoOneJoined() {
        val closed = TestData.lottery(start = now - 3 * day, end = now - day)
        assertTrue(waitlistHint(closed, now).startsWith("No one joined"))
        assertTrue(waitlistHint(TestData.lottery().copy(status = LotteryStatus.DRAWN), now).startsWith("No one joined"))
        assertTrue(waitlistHint(TestData.lottery().copy(closedAt = now - 1), now).startsWith("No one joined"))
    }
}
