/*
 * BasicLoginInviteBookingTest.kt (Suvir)
 *
 * Purpose: Basic unit tests: phone-number logins (any way the number is typed is the same login,
 * and a phone login has no email to change), an invitation put aside to answer later can still be
 * accepted with the spots chosen, and a lottery with 2 spots a night lets 2 winners stay the same
 * night but not a third.
 *
 * AI use: written with AI assistance (November 30, 2026). Prompt: "Write basic tests for phone
 * logins, answering an invitation later, and booking within a lottery's spots." Reviewed, edited
 * and run by Team Carbon.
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

class BasicLoginInviteBookingTest {
    private val now = TestData.NOW
    private val day = TestData.DAY
    private val today = dayOf(now)

    // ---- Phone-number logins ----

    @Test fun aPhoneNumber_isTheSameLogin_howeverItIsTyped() {
        val login = PhoneLogin.emailFor("+1 780 555 0142")
        assertEquals(login, PhoneLogin.emailFor("780-555-0142"))
        assertEquals(login, PhoneLogin.emailFor("(780) 555 0142"))
        assertTrue(PhoneLogin.isPhoneLogin(login))
        assertEquals("a phone login shows no email", "", PhoneLogin.visible(login))
        assertEquals("adam@example.com", PhoneLogin.visible("adam@example.com"))
    }

    @Test fun signingInWithThePhoneNumber_findsTheAccount_andItHasNoEmailToChange() = runTest {
        val auth = InMemoryAuth()
        val made = auth.signUp(PhoneLogin.emailFor("+1 780 555 0142"), "campfire8")
        auth.signOut()
        val back = auth.signIn(PhoneLogin.emailFor("780 555 0142"), "campfire8")
        assertEquals(made.uid, back.uid)
        assertEquals("", back.email)
        assertFalse(auth.changeEmail("new@example.com"))
    }

    // ---- Answering an invitation later ----

    @Test fun anInvitationPutAsideForLater_canStillBeAccepted_withTheSpotsChosen() = runTest {
        val invite = LotteryInvite(
            "inv-1", "grp-1", "parks", "Parks Lodge", "two-jack", "Two Jack Lakeside", "whistlers", "Whistlers Hollow", "jasper",
            now - day, now + 3 * day, today + 10, today + 14, 2, null, lotteryName = "Summer Weekends",
        )
        val store = InMemoryEventsStore(EventsSnapshot(
            campsites = mapOf("whistlers" to TestData.campsite("whistlers", "Whistlers Hollow", owner = "jasper")), invites = listOf(invite),
        ))
        store.postponeInvite("inv-1", "jasper", now)
        assertEquals(InviteStatus.LATER, store.observeInvitesTo("jasper").first().single().status)
        val id = store.answerInvite("inv-1", "jasper", true, now, spots = 3)!!
        assertEquals(InviteStatus.ACCEPTED, store.observeInvitesTo("jasper").first().single().status)
        assertEquals(3, store.observeLottery(id).first()!!.spots)
    }

    // ---- Booking within a lottery's spots ----

    @Test fun twoSpotsANight_letTwoWinnersStayTheSameNight_butNotAThird() = runTest {
        val lot = TestData.lottery().copy(status = LotteryStatus.DRAWN, drawnAt = now, bookingStartDay = today + 5, bookingEndDay = today + 15, spots = 2)
        fun won(id: String) = WaitlistEntry(lot.id, id, id, now - day, EntryStatus.WON, wonAt = now)
        val store = InMemoryEventsStore(EventsSnapshot(lotteries = mapOf(lot.id to lot), entries = listOf(won("maya"), won("sam"), won("lee"))))
        store.bookDates(lot.id, "maya", today + 6, today + 8, now)
        store.bookDates(lot.id, "sam", today + 7, today + 9, now)
        val third = runCatching { store.bookDates(lot.id, "lee", today + 7, today + 8, now) }.exceptionOrNull()
        assertEquals(BookingError.TAKEN, (third as BookingException).error)
        // A night only one of them takes still has room.
        store.bookDates(lot.id, "lee", today + 8, today + 9, now)
    }
}
