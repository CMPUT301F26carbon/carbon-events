/*
 * AdminRemovalSequenceTest.kt (Rayner)
 *
 * Purpose: Compose UI (intent) tests for the order of things when an administrator removes a
 * campsite (US 03.01.01) or a profile (US 03.02.01, US 03.07.01) on a slow connection: opening a
 * campsite never says it was already removed while it is still loading, removing one never flashes
 * "Not found" before going back to the list, and leaving the page before the removal finishes
 * doesn't throw the admin out of the tab they moved to; and the "was removed" banner comes into
 * view even when the campsite was far down the list.
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, December 2, 2026). Prompt: "Write
 * tests for the admin removal sequences on a slow connection." Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The sample campsites and Parks Lodge, with an admin whose connection holds things up on cue. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class AdminRemovalSequenceTest {
    @get:Rule val compose = createComposeRule()
    private val now = 1_792_162_800_000L
    private val store = InMemoryEventsStore(SampleData.snapshot(now))
    private val loaded = MutableStateFlow(true)
    private val removalDone = MutableStateFlow(true)

    private val slowCampsites = object : CampsiteRepository by store {
        override fun observeCampsite(id: String): Flow<Campsite?> = loaded.filter { it }.flatMapLatest { store.observeCampsite(id) }
        override suspend fun deleteCampsite(id: String, now: Long) { store.deleteCampsite(id, now); removalDone.first { it } }
    }
    private val slowProfiles = object : ProfileRepository by store {
        override suspend fun removeProfile(profile: UserProfile, now: Long) { store.removeProfile(profile, now); removalDone.first { it } }
    }

    private fun launch() {
        runBlocking {
            store.saveProfile(UserProfile("admin", "Ada Admin", "ada@example.com", activeRole = Role.ADMIN, isAdmin = true))
            store.linkDevice("admin", "admin")
        }
        val c = AppContainer("admin", "This phone", slowProfiles, slowCampsites, store, store, FixedClock(now), usingServer = false, social = store)
        compose.setContent {
            EventsTheme {
                EventsApp(c, showSplash = false, splash = {}, setup = {}, alerts = {}, entrant = {}, owner = {},
                    admin = { LocalAppSession.current.let { AdminShell(it.container, it.requireProfile(), it.profileVm) } })
            }
        }
        waitFor(hasTestTag("admin_campsites"))
    }

    private fun shows(m: SemanticsMatcher) = compose.onAllNodes(m, useUnmergedTree = true).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
    private fun waitFor(m: SemanticsMatcher) = compose.waitUntil(10_000) { shows(m) }
    private fun click(tag: String) = compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
    private val notFound = hasText("already been removed", substring = true)

    private fun openTwoJack() {
        click("campsite_card_two-jack")
    }

    private fun removeTwoJack() {
        openTwoJack()
        waitFor(hasTestTag("admin_remove"))
        click("admin_remove")
        compose.onNodeWithText("Remove").performSemanticsAction(SemanticsActions.OnClick)
    }

    @Test fun opening_aCampsiteStillLoading_neverSaysItWasRemoved() {
        launch()
        loaded.value = false
        openTwoJack()
        compose.waitForIdle()
        assertFalse("says removed while loading", shows(notFound))
        loaded.value = true
        waitFor(hasTestTag("admin_remove"))
        assertFalse(shows(notFound))
    }

    @Test fun removing_neverFlashesNotFound_andGoesBackToTheList() {
        launch()
        removalDone.value = false
        removeTwoJack()
        compose.waitUntil(10_000) { !store.snapshot.campsites.containsKey("two-jack") }
        compose.waitForIdle()
        assertFalse("flashed not found mid-removal", shows(notFound))
        removalDone.value = true
        waitFor(hasTestTag("removed_banner"))
        assertTrue(shows(hasTestTag("admin_campsites")))
    }

    @Test fun leavingBeforeACampsitesRemovalFinishes_keepsTheAdminWhereTheyWent() {
        launch()
        removalDone.value = false
        removeTwoJack()
        compose.waitUntil(10_000) { !store.snapshot.campsites.containsKey("two-jack") }
        compose.onNodeWithContentDescription("Back").performSemanticsAction(SemanticsActions.OnClick)
        waitFor(hasTestTag("admin_campsites"))
        click("nav_Profiles")
        waitFor(hasTestTag("admin_profiles"))
        removalDone.value = true
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        assertTrue("thrown out of Profiles", shows(hasTestTag("admin_profiles")))
    }

    @Test fun leavingBeforeAProfilesRemovalFinishes_keepsTheAdminWhereTheyWent() {
        launch()
        click("nav_Profiles")
        waitFor(hasTestTag("profiles_tab_1"))
        click("profiles_tab_1")
        waitFor(hasTestTag("profile_${SampleData.OWNER_ID}"))
        removalDone.value = false
        click("profile_${SampleData.OWNER_ID}")
        waitFor(hasTestTag("moderate_remove"))
        click("moderate_remove")
        waitFor(hasTestTag("remove_confirm"))
        click("remove_confirm")
        compose.waitUntil(10_000) { store.snapshot.profiles[SampleData.OWNER_ID]?.removed == true }
        compose.onNodeWithContentDescription("Back").performSemanticsAction(SemanticsActions.OnClick)
        waitFor(hasTestTag("admin_profiles"))
        click("nav_Images")
        waitFor(hasTestTag("admin_images"))
        removalDone.value = true
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        assertTrue("thrown out of Images", shows(hasTestTag("admin_images")))
    }

    @Test fun removingACampsiteFarDownTheList_bringsTheRemovedBannerIntoView() {
        launch()
        val last = store.snapshot.campsites.values.maxByOrNull { it.name }!!
        compose.onNodeWithTag("campsite_card_${last.id}").performScrollTo()
        click("campsite_card_${last.id}")
        waitFor(hasTestTag("admin_remove"))
        click("admin_remove")
        compose.onNodeWithText("Remove").performSemanticsAction(SemanticsActions.OnClick)
        waitFor(hasTestTag("removed_banner"))
        compose.onNodeWithTag("removed_banner").assertIsDisplayed()
    }
}
