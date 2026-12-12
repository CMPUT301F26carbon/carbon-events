/*
 * OwnerNoticeTargetTest.kt (Tausif)
 *
 * Purpose: Unit tests for where tapping one of the owner's notifications goes (ownerNoticeTarget
 * in Owner.kt): a notice about one of their lotteries opens that lottery, one about one of their
 * campsites opens that campsite, an invitation or an answer about another owner's campsite opens
 * Lotteries where invitations are handled, and a warning stays on the list.
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, December 2, 2026). Prompt: "Write
 * tests for where the owner's notifications lead." Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Parks Lodge, who owns Two Jack Lakeside and its lottery lot-two-jack. */
class OwnerNoticeTargetTest {
    private val now = TestData.NOW
    private val myCampsites = setOf("two-jack")
    private val myLotteries = setOf("two-jack/lot-1")
    private fun note(lotteryId: String, campsiteId: String, type: NotificationType = NotificationType.MESSAGE) =
        AppNotification("n", "owner-1", type, "Title", "Body", lotteryId, campsiteId, now)
    private fun target(n: AppNotification) = ownerNoticeTarget(n, myCampsites, myLotteries)

    @Test fun aNoticeAboutTheirLottery_opensThatLottery() =
        assertEquals(OwnerNoticeTarget.Lottery("two-jack/lot-1"), target(note("two-jack/lot-1", "two-jack")))

    @Test fun aNoticeAboutTheirCampsite_opensThatCampsite() =
        assertEquals(OwnerNoticeTarget.Campsite("two-jack"), target(note("", "two-jack")))

    @Test fun anInvitationToAnotherOwnersLottery_opensLotteries() =
        assertEquals(OwnerNoticeTarget.Lotteries, target(note("", "banff-hollow")))

    @Test fun anAnswerAboutAnotherOwnersCampsite_opensLotteries() =
        assertEquals(OwnerNoticeTarget.Lotteries, target(note("banff-hollow/lot-9", "banff-hollow")))

    @Test fun aWarning_staysOnTheList() = assertNull(target(note("", "", NotificationType.WARNING)))
}
