/*
 * BasicSpotsAndPageTest.kt (Suvir)
 *
 * Purpose: Basic unit tests: a lottery over two campsites saves each campsite's own spots a
 * night, and the lottery page's button follows the lottery (opens later, waitlist full, won).
 *
 * AI use: written with AI assistance (November 30, 2026). Prompt: "Write basic tests for spots
 * per campsite and the lottery page's button." Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import androidx.lifecycle.ViewModelStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BasicSpotsAndPageTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val models = ViewModelStore()
    private val now = TestData.NOW
    private val day = TestData.DAY
    private val today = dayOf(now)

    @Before fun setUp() { Dispatchers.setMain(dispatcher) }

    @After fun tearDown() { models.clear(); Dispatchers.resetMain() }

    // ---- Spots per campsite ----

    @Test fun aLotteryOverTwoCampsites_savesEachCampsitesOwnSpots() = runTest(dispatcher) {
        val store = InMemoryEventsStore(EventsSnapshot(campsites = mapOf(
            "two-jack" to TestData.campsite("two-jack", "Two Jack Lakeside", owner = "parks"),
            "tunnel" to TestData.campsite("tunnel", "Tunnel Mountain", owner = "parks"),
        )))
        val vm = CreateLotteryViewModel(AppContainer.inMemory("parks", FixedClock(now), store), null, null)
        models.put("vm", vm)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        vm.select("two-jack"); vm.select("tunnel")
        vm.setName("Summer Weekends")
        vm.setStart(now); vm.setEnd(now + 3 * day); vm.setBooking(today + 10, today + 14)
        vm.setSpots("two-jack", 4); vm.setSpots("tunnel", 2)
        vm.publish { }
        val saved = store.snapshot.lotteries.values.associate { it.campsiteId to it.spots }
        assertEquals(mapOf("two-jack" to 4, "tunnel" to 2), saved)
    }

    // ---- The lottery page's button ----

    private val lot = TestData.lottery(start = now + day, end = now + 3 * day, cap = 2)

    @Test fun beforeItOpens_theButtonSaysWhenItOpens() {
        assertEquals(LotteryAction.UPCOMING, lotteryAction(lot, null, now))
    }

    @Test fun aFullWaitlist_cantBeJoined() {
        val full = lot.copy(registrationStart = now - day, entrantCount = 2)
        assertEquals(LotteryAction.FULL, lotteryAction(full, null, now))
    }

    @Test fun aWinner_isAskedToBookTheirDates() {
        val drawn = lot.copy(status = LotteryStatus.DRAWN, drawnAt = now)
        val won = WaitlistEntry(lot.id, "me", "Me", now - day, EntryStatus.WON)
        assertEquals(LotteryAction.WON, lotteryAction(drawn, won, now))
    }
}
