/*
 * EmailChangeTest.kt (Tausif)
 *
 * Purpose: Unit tests for changing the sign-in email (ProfileViewModel in ProfileViewModel.kt,
 * US 01.07.03): a new email takes effect straight away, so the person signs in with it from then
 * on; only where Firebase insists on a confirmation link does the profile keep the old email until
 * it's opened; where Firebase wants a fresh sign-in, the person types their password instead of
 * signing out and back in; an email that can't be used saves nothing and says why; a phone-only
 * profile saves its contact email straight away.
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, November 25, 2026). Prompt: "Write
 * tests for changing the sign-in email." Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import androidx.lifecycle.ViewModelStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Adam Kent, who signs in with adam@example.com, moving to a new address. */
@OptIn(ExperimentalCoroutinesApi::class)
class EmailChangeTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val models = ViewModelStore()
    private val store = InMemoryEventsStore()
    private val auth = InMemoryAuth()

    @Before fun setUp() { Dispatchers.setMain(dispatcher) }

    @After fun tearDown() { models.clear(); Dispatchers.resetMain() }

    /** Adam signed up with [email] and open on his trusted phone. */
    private suspend fun TestScope.open(email: String = "adam@example.com", login: AuthRepository = auth): ProfileViewModel {
        val account = auth.signUp(email, "campfire8")
        val adam = UserProfile("adam", "Adam Kent", email, authUid = account.uid, createdAt = TestData.NOW)
        store.saveProfile(adam); store.trustDevice(TrustedDevice("adam-phone", "adam", "Pixel 8", TestData.NOW))
        val vm = ProfileViewModel(AppContainer.inMemory("adam-phone", FixedClock(TestData.NOW), store, login)).also { models.put("adam", it) }
        backgroundScope.launch { vm.state.collect {} }
        assertTrue(vm.state.value is ProfileState.Ready)
        vm.startEditing(adam)
        return vm
    }

    private fun saved() = store.snapshot.profiles.getValue("adam")

    @Test fun aNewEmail_takesEffectStraightAway() = runTest(dispatcher) {
        val vm = open()
        vm.onNameChange("Adam K."); vm.onEmailChange("adam.kent@example.com")
        vm.save()
        assertTrue(vm.saved.value)
        assertEquals("Adam K.", saved().name)
        assertEquals("adam.kent@example.com", saved().email)
        assertNull("no link to open", vm.pendingEmail.value)
    }

    @Test fun afterChangingIt_thePersonSignsInWithTheNewEmail_notTheOldOne() = runTest(dispatcher) {
        val vm = open()
        vm.onEmailChange("adam.kent@example.com")
        vm.save()
        auth.signOut()
        assertEquals(saved().authUid, auth.signIn("adam.kent@example.com", "campfire8").uid)
        auth.signOut()
        assertTrue(runCatching { auth.signIn("adam@example.com", "campfire8") }.isFailure)
    }

    @Test fun aLoginStillReportingTheOldEmail_doesntUndoTheChange() = runTest(dispatcher) {
        val account = auth.signUp("adam@example.com", "campfire8")
        val stale = object : AuthRepository by auth {
            override fun observeAccount(): Flow<AuthAccount?> = flowOf(account)
        }
        val adam = UserProfile("adam", "Adam Kent", "adam@example.com", authUid = account.uid, createdAt = TestData.NOW)
        store.saveProfile(adam); store.trustDevice(TrustedDevice("adam-phone", "adam", "Pixel 8", TestData.NOW))
        val vm = ProfileViewModel(AppContainer.inMemory("adam-phone", FixedClock(TestData.NOW), store, stale)).also { models.put("adam", it) }
        backgroundScope.launch { vm.state.collect {} }
        vm.startEditing(adam)
        vm.onEmailChange("adam.kent@example.com")
        vm.save()
        assertEquals("adam.kent@example.com", saved().email)
    }

    @Test fun whereFirebaseWantsALink_theNewEmailWaitsForIt_andThePersonKeepsSigningInWithTheOldOne() = runTest(dispatcher) {
        auth.emailChangeNeedsLink = true
        val vm = open()
        vm.onNameChange("Adam K."); vm.onEmailChange("adam.kent@example.com")
        vm.save()
        assertTrue(vm.saved.value)
        assertEquals("Adam K.", saved().name)
        assertEquals("adam@example.com", saved().email)
        assertEquals("adam.kent@example.com", vm.pendingEmail.value)
    }

    @Test fun openingTheLink_movesTheProfileToTheNewEmail() = runTest(dispatcher) {
        auth.emailChangeNeedsLink = true
        val vm = open()
        vm.onEmailChange("adam.kent@example.com")
        vm.save()
        auth.openEmailChangeLink()
        assertEquals("adam.kent@example.com", saved().email)
        assertNull(vm.pendingEmail.value)
        assertFalse(auth.signIn("adam.kent@example.com", "campfire8").uid.isBlank())
    }

    @Test fun anEmailSomeoneElseUses_savesNothing_andSaysWhy() = runTest(dispatcher) {
        auth.signUp("sam@example.com", "campfire8")
        val vm = open()
        vm.onNameChange("Adam K."); vm.onEmailChange("sam@example.com")
        vm.save()
        assertEquals(AuthError.EMAIL_TAKEN.message, vm.form.value.message)
        assertEquals("Adam Kent", saved().name)
        assertEquals("adam@example.com", saved().email)
        assertNull(vm.pendingEmail.value)
    }

    /** A login Firebase calls stale: it won't change the email until the password is confirmed. */
    private fun staleLogin() = object : AuthRepository by auth {
        var confirmed = false
        override suspend fun confirmPassword(password: String) { auth.confirmPassword(password); confirmed = true }
        override suspend fun changeEmail(newEmail: String): Boolean =
            if (confirmed) auth.changeEmail(newEmail) else throw AuthException(AuthError.SIGN_IN_AGAIN)
    }

    @Test fun whenFirebaseWantsAFreshSignIn_itAsksForThePassword_insteadOfSigningOut() = runTest(dispatcher) {
        val vm = open(login = staleLogin())
        vm.onEmailChange("adam.kent@example.com")
        vm.save()
        assertTrue(vm.form.value.askPassword)
        assertNull("no sign-out message", vm.form.value.message)
        assertEquals("adam@example.com", saved().email)
    }

    @Test fun withThePasswordConfirmed_theNewEmailIsSaved() = runTest(dispatcher) {
        val vm = open(login = staleLogin())
        vm.onEmailChange("adam.kent@example.com")
        vm.save()
        vm.save(password = "campfire8")
        assertEquals("adam.kent@example.com", saved().email)
        assertFalse(vm.form.value.askPassword)
        assertTrue(vm.saved.value)
    }

    @Test fun aWrongPassword_savesNothing_andSaysSo() = runTest(dispatcher) {
        val vm = open(login = staleLogin())
        vm.onEmailChange("adam.kent@example.com")
        vm.save()
        vm.save(password = "wrong-one")
        assertEquals(AuthError.WRONG_PASSWORD.message, vm.form.value.message)
        assertTrue("still asks", vm.form.value.askPassword)
        assertEquals("adam@example.com", saved().email)
    }

    @Test fun aProfileOutOfStepWithItsLogin_followsTheSignInEmail() = runTest(dispatcher) {
        val account = auth.signUp("adam@example.com", "campfire8")
        store.saveProfile(UserProfile("adam", "Adam Kent", "old@example.com", authUid = account.uid, createdAt = TestData.NOW))
        store.trustDevice(TrustedDevice("adam-phone", "adam", "Pixel 8", TestData.NOW))
        val vm = ProfileViewModel(AppContainer.inMemory("adam-phone", FixedClock(TestData.NOW), store, auth)).also { models.put("adam", it) }
        backgroundScope.launch { vm.state.collect {} }
        assertEquals("adam@example.com", saved().email)
    }

    @Test fun aPhoneOnlyProfile_savesItsContactEmailStraightAway() = runTest(dispatcher) {
        val maya = UserProfile("maya", "Maya Chen", "", createdAt = TestData.NOW)
        store.saveProfile(maya); store.trustDevice(TrustedDevice("maya", "maya", "Pixel 8", TestData.NOW))
        val vm = ProfileViewModel(AppContainer.inMemory("maya", FixedClock(TestData.NOW), store)).also { models.put("maya", it) }
        backgroundScope.launch { vm.state.collect {} }
        vm.startEditing(maya)
        vm.onEmailChange("maya@example.com")
        vm.save()
        assertEquals("maya@example.com", store.snapshot.profiles.getValue("maya").email)
        assertNull(vm.pendingEmail.value)
    }
}
