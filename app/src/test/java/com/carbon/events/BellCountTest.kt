/*
 * BellCountTest.kt (Tausif)
 *
 * Purpose: Unit tests that the red count on the bell (bellBadge in SocialData.kt) goes down as
 * things are read: opening the notifications list clears the app updates (NotificationsViewModel),
 * and opening a conversation clears its messages (ChatViewModel), each only for the person reading.
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, December 2, 2026). Prompt: "Check
 * that the bell's count goes down once things are read." Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import androidx.lifecycle.ViewModelStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** Maya, with two app updates and an unread message from the owner of Two Jack Lakeside. */
@OptIn(ExperimentalCoroutinesApi::class)
class BellCountTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val models = ViewModelStore()
    private val now = TestData.NOW
    private val chat = Chat(Chat.idFor("two-jack", "maya"), "two-jack", "Two Jack Lakeside", "owner-1", "Priya", "maya", "Maya", lotteryKey = "lot-1")
    private fun note(id: String, to: String = "maya") = AppNotification(id, to, NotificationType.MESSAGE, "Gates open at 2 pm", "", "lot-1", "two-jack", now)

    private val store = InMemoryEventsStore(EventsSnapshot(
        campsites = mapOf("two-jack" to TestData.campsite()),
        lotteries = mapOf("lot-1" to TestData.lottery()),
        entries = listOf(WaitlistEntry("lot-1", "maya", "Maya", now - TestData.DAY, EntryStatus.WON)),
        notifications = listOf(note("n1"), note("n2"), note("n3", to = "sam")),
    ))

    @Before fun setUp() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() { models.clear(); Dispatchers.resetMain() }

    private suspend fun bell(user: String = "maya") = bellBadge(buildInbox(user, store.observeChatsFor(user).first(), store.observeNotifications(user).first()))
    private fun container(user: String = "maya") = AppContainer.inMemory(user, FixedClock(now), store)

    @Test fun openingTheNotifications_clearsTheAppUpdatesFromTheBell() = runTest(dispatcher) {
        assertEquals("2", bell())
        val vm = NotificationsViewModel(container()).also { models.put("notes", it) }
        backgroundScope.launch { vm.notifications.collect {} }
        vm.onOpened(vm.notifications.value!!)
        assertNull(bell())
        assertEquals("someone else's stay unread", "1", bell("sam"))
    }

    @Test fun openingAConversation_takesItsMessagesOffTheBell() = runTest(dispatcher) {
        store.sendMessage(chat, "owner-1", "Priya", "Your site is number 14.", now)
        assertEquals("3", bell())
        val vm = ChatViewModel(container(), chat).also { models.put("chat", it) }
        backgroundScope.launch { vm.state.collect {} }
        vm.markRead()
        assertEquals("2", bell())
        assertEquals("the owner's side isn't touched", null, bell("owner-1"))
    }

    @Test fun readingEverything_hidesTheCount() = runTest(dispatcher) {
        store.sendMessage(chat, "owner-1", "Priya", "Your site is number 14.", now)
        val chatVm = ChatViewModel(container(), chat).also { models.put("chat", it) }
        backgroundScope.launch { chatVm.state.collect {} }
        chatVm.markRead()
        val notesVm = NotificationsViewModel(container()).also { models.put("notes", it) }
        backgroundScope.launch { notesVm.notifications.collect {} }
        notesVm.onOpened(notesVm.notifications.value!!)
        assertNull(bell())
    }
}
