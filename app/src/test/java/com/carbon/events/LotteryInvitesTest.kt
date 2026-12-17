/**
 * LotteryInvitesTest.kt (Suvir)
 *
 * Purpose: Unit tests for the rules in LotteryInvites.kt for sharing a lottery with other owners'
 * campsites (US 02.04.08): which campsites get an invitation, when one is still unanswered or
 * closed, who may accept it, the lottery accepting adds, finding other owners' campsites, and the
 * notices both owners get.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Parks Lodge sharing its "Winter Weekends" lottery at Two Jack with Alpine Co.'s Tunnel Mountain.
 *
 * @author Suvir Duggal
 */
class LotteryInvitesTest {
    private val now = TestData.NOW
    private val twoJack = TestData.campsite()
    private val ownCampsite = TestData.campsite("johnston", "Johnston Canyon")
    private val tunnel = TestData.campsite("tunnel", "Tunnel Mountain", "Banff, AB", owner = "owner-2").copy(ownerName = "Alpine Co")
    private val lake = TestData.campsite("lake", "Lake Louise", "Lake Louise, AB", owner = "owner-3").copy(ownerName = "Glacier Stays")
    private val published = TestData.lottery().copy(name = "Winter Weekends", groupId = "grp-1", bookingStartDay = 20_500L, bookingEndDay = 20_510L, waitlistCap = 40)

    private fun invite(status: InviteStatus = InviteStatus.PENDING) =
        LotteryInvites.forCampsites(published, "grp-1", "Parks Lodge", twoJack, listOf(tunnel), now).single().copy(id = "inv-1", status = status)

    @Test fun invitations_goOnlyToOtherOwnersCampsites_onceEach() {
        val sent = LotteryInvites.forCampsites(published, "grp-1", "Parks Lodge", twoJack, listOf(tunnel, ownCampsite, tunnel, lake), now)
        assertEquals(listOf("tunnel", "lake"), sent.map { it.campsiteId })
    }

    @Test fun anInvitation_carriesTheLotterysSettings() {
        val i = invite()
        assertEquals("grp-1", i.groupId)
        assertEquals("owner-1", i.fromOwnerId)
        assertEquals("Parks Lodge", i.fromOwnerName)
        assertEquals("two-jack", i.fromCampsiteId)
        assertEquals("owner-2", i.toOwnerId)
        assertEquals(published.registrationStart, i.registrationStart)
        assertEquals(published.registrationEnd, i.registrationEnd)
        assertEquals(20_500L, i.bookingStartDay)
        assertEquals(20_510L, i.bookingEndDay)
        assertEquals(published.winnerCount, i.winnerCount)
        assertEquals(40, i.waitlistCap)
        assertEquals("Winter Weekends", i.lotteryName)
        assertEquals(now, i.createdAt)
        assertEquals(InviteStatus.PENDING, i.status)
    }

    @Test fun pendingAndLater_areUnanswered_acceptedAndDeclinedArent() {
        assertTrue(LotteryInvites.isUnanswered(invite(InviteStatus.PENDING)))
        assertTrue(LotteryInvites.isUnanswered(invite(InviteStatus.LATER)))
        assertFalse(LotteryInvites.isUnanswered(invite(InviteStatus.ACCEPTED)))
        assertFalse(LotteryInvites.isUnanswered(invite(InviteStatus.DECLINED)))
    }

    @Test fun anInvitation_closesWhenRegistrationEnds() {
        assertFalse(LotteryInvites.isClosed(invite(), emptyList(), now))
        assertTrue(LotteryInvites.isClosed(invite(), emptyList(), published.registrationEnd))
    }

    @Test fun anInvitation_closesWhenTheHostClosesOrDrawsEarly() {
        assertTrue(LotteryInvites.isClosed(invite(), listOf(published.copy(closedAt = now)), now))
        assertTrue(LotteryInvites.isClosed(invite(), listOf(published.copy(status = LotteryStatus.DRAWN)), now))
        assertFalse("another group's lottery doesn't count", LotteryInvites.isClosed(invite(), listOf(published.copy(groupId = "grp-2", closedAt = now)), now))
    }

    @Test fun theInvitedOwner_mayAcceptWhileItsOpen() = assertNull(LotteryInvites.checkAccept(invite(), "owner-2", tunnel, now))

    @Test fun anotherOwner_cantAccept() = assertEquals("This invitation is for another owner.", LotteryInvites.checkAccept(invite(), "owner-3", tunnel, now))

    @Test fun anAnsweredInvitation_cantBeAcceptedAgain() =
        assertEquals("This invitation has already been answered.", LotteryInvites.checkAccept(invite(InviteStatus.DECLINED), "owner-2", tunnel, now))

    @Test fun aClosedInvitation_cantBeAccepted() =
        assertEquals(LotteryInvites.CLOSED, LotteryInvites.checkAccept(invite(), "owner-2", tunnel, published.registrationEnd + 1))

    @Test fun aRemovedOrSoldCampsite_cantBeAccepted() {
        assertEquals("That campsite is no longer yours.", LotteryInvites.checkAccept(invite(), "owner-2", null, now))
        assertEquals("That campsite is no longer yours.", LotteryInvites.checkAccept(invite(), "owner-2", tunnel.copy(ownerId = "owner-9"), now))
    }

    @Test fun accepting_addsALotteryForTheInvitedCampsite_hostedByTheInviter() {
        val lot = LotteryInvites.lotteryFor(invite(), spots = 3)
        assertEquals("tunnel", lot.campsiteId)
        assertEquals("Tunnel Mountain", lot.campsiteName)
        assertEquals("owner-2", lot.ownerId)
        assertEquals("owner-1", lot.hostId)
        assertEquals("grp-1", lot.groupId)
        assertEquals("Winter Weekends", lot.name)
        assertEquals(published.registrationEnd, lot.registrationEnd)
        assertEquals(40, lot.waitlistCap)
        assertEquals(3, lot.spots)
    }

    @Test fun aLotteryFromAnInvitation_hasAtLeastOneSpot() = assertEquals(1, LotteryInvites.lotteryFor(invite(), spots = 0).spots)

    @Test fun searchingOtherOwners_findsByNamePlaceOrOwner_butNeverYourOwn() {
        val all = listOf(twoJack, ownCampsite, tunnel, lake)
        assertEquals(listOf("tunnel"), LotteryInvites.searchOthers(all, "owner-1", "tunnel").map { it.id })
        assertEquals(listOf("lake"), LotteryInvites.searchOthers(all, "owner-1", "glacier").map { it.id })
        assertTrue(LotteryInvites.searchOthers(all, "owner-1", "two jack").isEmpty())
        assertTrue(LotteryInvites.searchOthers(all, "owner-1", "  ").isEmpty())
        assertEquals(1, LotteryInvites.searchOthers(all, "owner-1", "banff", limit = 1).size)
    }

    @Test fun theInvitedOwner_isToldWhoInvitedThem_andWhenItCloses() {
        val n = LotteryInvites.invitedNotice(invite(), now)
        assertEquals("owner-2", n.recipientId)
        assertEquals("Parks Lodge invited Tunnel Mountain to a shared lottery", n.title)
        assertTrue(n.body, n.body.contains("Two Jack Lakeside") && n.body.contains(formatDay(published.registrationEnd)))
        assertEquals("two-jack", n.campsiteId)
        assertEquals(now, n.createdAt)
    }

    @Test fun anUnnamedInviter_isCalledAnOwner() =
        assertTrue(LotteryInvites.invitedNotice(invite().copy(fromOwnerName = ""), now).title.startsWith("An owner invited"))

    @Test fun theInviter_isToldWhenTheyAccept() {
        val n = LotteryInvites.answeredNotice(invite(InviteStatus.ACCEPTED).copy(lotteryId = "lot-9"), accepted = true, now)
        assertEquals("owner-1", n.recipientId)
        assertEquals("Tunnel Mountain joined your lottery", n.title)
        assertEquals("lot-9", n.lotteryId)
        assertEquals("tunnel", n.campsiteId)
    }

    @Test fun theInviter_isToldWhenTheyDecline() {
        val n = LotteryInvites.answeredNotice(invite(InviteStatus.DECLINED), accepted = false, now)
        assertEquals("Tunnel Mountain declined your lottery", n.title)
        assertTrue(n.body.contains("goes ahead without it"))
    }
}
