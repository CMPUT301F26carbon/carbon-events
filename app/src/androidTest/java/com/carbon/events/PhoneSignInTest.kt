/*
 * PhoneSignInTest.kt (Rayner)
 *
 * Purpose: Compose UI (intent) tests for signing up and in with a phone number instead of an
 * email: Welcome > Create an Account > Continue with phone number > Your details > Terms > Trust
 * this device, then opening the app again on the same trusted phone (US 01.09.01), and signing
 * in with the phone number on a phone that isn't trusted yet.
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, November 16, 2026). Prompt: "Write
 * a UI (intent) test for signing up with a phone number followed by opening the app again." Reviewed,
 * edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import android.Manifest
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A new person on a phone nobody has used, on an in-memory store. */
@RunWith(AndroidJUnit4::class)
class PhoneSignInTest {
    @get:Rule(order = 0) val permission: GrantPermissionRule = GrantPermissionRule.grant(
        *listOfNotNull(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS.takeIf { android.os.Build.VERSION.SDK_INT >= 33 },
        ).toTypedArray(),
    )
    @get:Rule(order = 1) val compose = createComposeRule()
    private val clock = FixedClock(NOW)
    private val store = InMemoryEventsStore(SampleData.snapshot(NOW))
    private val auth = InMemoryAuth(null)
    private val phone = "pixel-8-test"

    /** Each change of [launches] is a fresh app start on the same phone, with the same saved data. */
    private var launches by mutableIntStateOf(0)

    private fun launch() {
        compose.setContent {
            key(launches) {
                // A new start has new screens and view models; only the saved data and login carry over.
                val screens = remember { object : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() } }
                val c = remember { AppContainer.inMemory(phone, clock, store, auth) }
                CompositionLocalProvider(LocalViewModelStoreOwner provides screens) {
                    EventsTheme {
                        EventsApp(c, showSplash = false, splash = {},
                            setup = { SetupScreen(LocalAppSession.current.profileVm) }, alerts = {},
                            entrant = { LocalAppSession.current.let { EntrantShell(it.container, it.requireProfile(), it.profileVm, null, {}) } },
                            owner = {}, admin = {},
                        )
                    }
                }
            }
        }
        waitFor("welcome")
    }

    private fun waitFor(tag: String) = compose.waitUntil(10_000) {
        compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
    }

    /** Taps a button wherever it sits on the screen. */
    private fun tap(tag: String) { compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick) }

    private fun field(tag: String) = compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(tag)) or (hasSetTextAction() and hasTestTag(tag)))

    private fun signUpWithPhoneNumber(name: String, trust: Boolean = true) {
        tap("welcome_create")
        tap("account_phone")
        field("details_name").performTextInput(name)
        field("details_phone").performTextInput("+1 780 555 0142")
        field("details_password").performTextInput("campfire8")
        field("details_age").performTextInput("24")
        tap("details_continue")
        waitFor("terms_agree")
        tap("terms_agree")
        tap("terms_accept")
        waitFor("trust_yes")
        tap(if (trust) "trust_yes" else "trust_no")
        waitFor("explore")
    }

    @Test fun continueWithPhoneNumber_makesThePhoneRequired_andTheEmailOptional() {
        launch()
        tap("welcome_create")
        tap("account_phone")
        compose.onNodeWithText("Email (optional)").assertExists()
        compose.onNodeWithText("Phone").assertExists()
        compose.onNodeWithText("Phone (optional)").assertDoesNotExist()
        compose.onNodeWithTag("details_password").assertExists()
    }

    @Test fun continueWithEmail_keepsTheSameForm_withThePhoneOptional() {
        launch()
        tap("welcome_create")
        tap("account_email")
        compose.onNodeWithText("Email").assertExists()
        compose.onNodeWithText("Phone (optional)").assertExists()
        compose.onNodeWithText("Email (optional)").assertDoesNotExist()
    }

    @Test fun continueWithPhoneNumber_createsTheProfileAndOpensExplore() {
        launch()
        signUpWithPhoneNumber("Maya Chen")
        compose.onNodeWithTag("explore").assertIsDisplayed()
        val profile = store.snapshot.profiles.values.single { it.name == "Maya Chen" }
        assertEquals(Role.ENTRANT, profile.activeRole)
        assertEquals("", profile.email)
        assertEquals("+1 780 555 0142", profile.phone)
        assertEquals(profile.id, store.snapshot.devices.getValue(phone).userId)
    }

    @Test fun openingTheAppAgain_onTheSameTrustedPhone_goesStraightIn() {
        launch()
        signUpWithPhoneNumber("Maya Chen")
        launches++ // close and open the app
        waitFor("explore")
        compose.onNodeWithTag("welcome").assertDoesNotExist()
        compose.onNodeWithTag("nav_Profile").performClick()
        compose.onNodeWithText("Maya Chen").assertExists()
        assertEquals("no second profile is made", 1, store.snapshot.profiles.values.count { it.name == "Maya Chen" })
    }

    @Test fun signingInWithThePhoneNumber_onAnUntrustedPhone_asksToTrustIt_thenOpensHome() {
        launch()
        signUpWithPhoneNumber("Maya Chen", trust = false)
        auth.signOut()
        waitFor("welcome")
        tap("welcome_sign_in")
        tap("sign_in_switch")
        field("sign_in_phone").performTextInput("780 555 0142")
        field("sign_in_password").performTextInput("campfire8")
        tap("sign_in_submit")
        waitFor("trust_yes")
        compose.onNodeWithTag("explore").assertDoesNotExist()
        tap("trust_yes")
        waitFor("explore")
        val maya = store.snapshot.profiles.values.single { it.name == "Maya Chen" }
        assertEquals(maya.id, store.snapshot.devices.getValue(phone).userId)
    }

    @Test fun detailsWithoutAPhoneNumber_staysOnYourDetails() {
        launch()
        tap("welcome_create")
        tap("account_phone")
        field("details_name").performTextInput("Maya Chen")
        field("details_password").performTextInput("campfire8")
        field("details_age").performTextInput("24")
        tap("details_continue")
        compose.onNodeWithText("Phone number is required").assertExists()
        compose.onNodeWithTag("terms_agree").assertDoesNotExist()
    }

    private companion object { const val NOW = 1_792_162_800_000L }
}
