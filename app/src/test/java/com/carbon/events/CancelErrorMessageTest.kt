/**
 * CancelErrorMessageTest.kt (Vaibhav)
 *
 * Purpose: Unit tests for the message a guest gets when cancelling doesn't go through: a booking
 * that changed in the meantime gets its own wording, and other failures keep the app's usual
 * message (US 01.07.01).
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * @author Vaibhav Baswala
 */
class CancelErrorMessageTest {
    @Test fun aBookingThatIsNoLongerWon_saysItChanged() {
        assertEquals(CANCEL_CHANGED_MESSAGE, BookingException(BookingError.NOT_A_WINNER).cancelMessage())
    }

    @Test fun aWrappedChange_saysItChangedToo() {
        assertEquals(CANCEL_CHANGED_MESSAGE, RuntimeException("transaction failed", BookingException(BookingError.NOT_A_WINNER)).cancelMessage())
    }

    @Test fun otherFailures_keepTheUsualMessage() {
        val e = IllegalStateException("boom")
        assertEquals(e.userMessage(), e.cancelMessage())
    }
}
