/*
 * JoinNotificationTest.kt (Rayner)
 *
 * Purpose: Unit tests for the notification an entrant gets after joining a lottery's waiting list
 * (LotteryRules.kt, LotteryGroups.kt and the in-memory store, US 01.02.01): it names the lottery
 * and when the draw is, a lottery over several campsites sends one, a join that fails sends none,
 * and it pops up under the lottery-results switch.
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, December 1, 2026). Prompt: "Write
 * tests for the notification sent when someone joins a lottery." Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Maya Chen joining the Two Jack Lakeside lottery, on its own or together with Whistlers Hollow. */
class JoinNotificationTest {
    private val now = TestData.NOW
    private val lot = TestData.lottery()

    private fun store(vararg lotteries: Lottery) = InMemoryEventsStore(EventsSnapshot(
        campsites = mapOf("two-jack" to TestData.campsite(), "whistlers" to TestData.campsite("whistlers", "Whistlers Hollow")),
        lotteries = lotteries.associateBy { it.id },
    ))

    private fun InMemoryEventsStore.notices(id: String = "maya") = snapshot.notifications.filter { it.recipientId == id }

    @Test fun joining_tellsTheEntrantTheyreOnTheWaitingList() = runTest {
        val s = store(lot)
        LotteryGroups.joinAll(s, lot, "maya", "Maya Chen", now)
        val note = s.notices().single()
        assertEquals(NotificationType.JOINED, note.type)
        assertEquals("You joined Two Jack Lakeside", note.title)
        assertTrue(note.body, note.body.contains(formatDayTime(lot.registrationEnd)))
        assertEquals(lot.id, note.lotteryId)
        assertEquals("two-jack", note.campsiteId)
        assertEquals(now, note.createdAt)
        assertFalse(note.read)
        assertEquals(note, s.observeNotifications("maya").first().single())
    }

    @Test fun aLotteryOverSeveralCampsites_sendsOneNotice_withTheLotterysName() = runTest {
        val a = lot.copy(groupId = "grp-1", name = "Rockies long weekend")
        val b = TestData.lottery(id = "lot-2", campsiteId = "whistlers").copy(campsiteName = "Whistlers Hollow", groupId = "grp-1", name = "Rockies long weekend")
        val s = store(a, b)
        LotteryGroups.joinAll(s, a, "maya", "Maya Chen", now)
        assertEquals(2, s.snapshot.entries.count { it.entrantId == "maya" })
        assertEquals("You joined Rockies long weekend", s.notices().single().title)
    }

    @Test fun aJoinThatFails_sendsNothing() = runTest {
        val closed = TestData.lottery(start = now - 3 * TestData.DAY, end = now - TestData.DAY)
        val s = store(closed)
        assertTrue(runCatching { LotteryGroups.joinAll(s, closed, "maya", "Maya Chen", now) }.exceptionOrNull() is WaitlistException)
        assertTrue(s.notices().isEmpty())
    }

    @Test fun joiningTwice_sendsOnlyTheFirstNotice() = runTest {
        val s = store(lot)
        LotteryGroups.joinAll(s, lot, "maya", "Maya Chen", now)
        assertTrue(runCatching { LotteryGroups.joinAll(s, lot, "maya", "Maya Chen", now + 1) }.isFailure)
        assertEquals(1, s.notices().size)
    }

    @Test fun leaving_sendsNothing() = runTest {
        val s = store(lot)
        LotteryGroups.joinAll(s, lot, "maya", "Maya Chen", now)
        LotteryGroups.leaveAll(s, lot, "maya", now + 1)
        assertEquals(listOf(NotificationType.JOINED), s.notices().map { it.type })
    }

    @Test fun itPopsUpUnderTheLotteryResultsSwitch() {
        assertTrue(NotificationPrefs().allows(NotificationType.JOINED))
        assertFalse(NotificationPrefs(results = false).allows(NotificationType.JOINED))
        assertFalse(NotificationPrefs(optOut = true).allows(NotificationType.JOINED))
    }

    @Test fun itIsStoredAsJoined() {
        assertEquals("joined", NotificationType.JOINED.word)
        assertEquals(NotificationType.JOINED, NotificationType.of("joined"))
    }
}
