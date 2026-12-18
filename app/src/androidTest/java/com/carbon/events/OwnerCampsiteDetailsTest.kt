/**
 * OwnerCampsiteDetailsTest.kt (Aditya)
 *
 * Purpose: Compose UI (intent) tests for the details an owner gives a campsite in the form:
 * amenities, tags (suggested and their own), the map pin and what the form refuses, including
 * names and locations longer than the server keeps, and a new campsite never saved without a map
 * pin: left unset, it's put where the owner's phone is (shown on the form, and changeable on the
 * map); when the phone's location isn't known the form offers a button to use it, and won't move on
 * until a spot is set (US 02.01.02).
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import android.Manifest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A new owner filling in the campsite form on an in-memory store.
 *
 * @author Aditya Nair
 */
@RunWith(AndroidJUnit4::class)
class OwnerCampsiteDetailsTest {
    @get:Rule(order = 0) val permission: GrantPermissionRule = GrantPermissionRule.grant(
        *listOfNotNull(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS.takeIf { android.os.Build.VERSION.SDK_INT >= 33 },
        ).toTypedArray(),
    )
    @get:Rule(order = 1) val compose = createComposeRule()
    private val clock = FixedClock(NOW)
    private val store = InMemoryEventsStore()
    private val owner = "owner-phone"

    @After fun forgetLocation() = DeviceLocation.set(null)

    private fun launch(location: GeoPoint? = GeoPoint(51.089, -115.358)) {
        DeviceLocation.set(location)
        runBlocking {
            store.saveProfile(UserProfile(owner, "Bow Valley Camping", "hello@bowvalley.ca", activeRole = Role.OWNER))
            store.linkDevice(owner, owner)
        }
        val c = AppContainer.inMemory(owner, clock, store)
        compose.setContent {
            EventsTheme {
                EventsApp(c, showSplash = false, splash = {}, setup = {}, alerts = {},
                    entrant = {},
                    owner = { LocalAppSession.current.let { OwnerShell(it.container, it.requireProfile(), it.profileVm) } },
                    admin = {},
                )
            }
        }
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("owner_campsites")).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
        compose.onNodeWithTag("owner_add").performClick()
    }

    private fun field(tag: String) = compose.onNode(hasSetTextAction() and (hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))))
    private fun tap(tag: String) { compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick) }
    private fun tapText(text: String) { compose.onNodeWithText(text).performSemanticsAction(SemanticsActions.OnClick) }

    private fun save(price: String = "55") {
        tap("form_next")
        field("form_price").performTextInput(price)
        tap("form_save")
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("published_title")).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
    }

    private fun saved() = store.snapshot.campsites.values.single()

    @Test fun form_savesNameLocationAmenitiesAndPrice() {
        launch()
        field("form_name").performTextInput("Bow River Sites")
        field("form_location").performTextInput("Canmore, AB")
        field("form_amenities").performTextInput("Fire pits, potable water")
        save("55")
        val site = saved()
        assertEquals("Bow River Sites", site.name)
        assertEquals("Canmore, AB", site.location)
        assertEquals("Fire pits, potable water", site.amenities)
        assertEquals(55, site.pricePerNight)
        assertEquals("Bow Valley Camping", site.ownerName)
    }

    @Test fun form_savesTheTagsTheOwnerPicks() {
        launch()
        field("form_name").performTextInput("Bow River Sites")
        field("form_location").performTextInput("Canmore, AB")
        tapText("Lakeside")
        tapText("Fire pits")
        save()
        assertEquals(setOf("Lakeside", "Fire pits"), saved().tags.toSet())
    }

    @Test fun form_tappingATagAgain_takesItOff() {
        launch()
        field("form_name").performTextInput("Bow River Sites")
        field("form_location").performTextInput("Canmore, AB")
        tapText("Lakeside")
        tapText("Fire pits")
        tapText("Lakeside")
        save()
        assertEquals(listOf("Fire pits"), saved().tags)
    }

    @Test fun form_savesATagTheOwnerTypes() {
        launch()
        field("form_name").performTextInput("Bow River Sites")
        field("form_location").performTextInput("Canmore, AB")
        tap("form_add_tag")
        compose.onAllNodes(hasSetTextAction()).onLast().performTextInput("Canoe launch") // the "Your own tag" field
        tapText("Add")
        compose.onNodeWithText("Canoe launch").assertExists()
        save()
        assertTrue("Canoe launch" in saved().tags)
    }

    @Test fun form_offersTheMapPinAndThePhoto() {
        launch()
        compose.onNodeWithTag("form_map").assertExists()
        compose.onNodeWithTag("form_photo").assertExists()
    }

    @Test fun form_stopsTheNameAndLocation_atWhatTheServerKeeps() {
        launch()
        field("form_name").performTextInput("N".repeat(100))
        field("form_location").performTextInput("L".repeat(150))
        field("form_name").assert(hasText("N".repeat(CampsiteValidator.MAX_NAME)))
        field("form_location").assert(hasText("L".repeat(CampsiteValidator.MAX_LOCATION)))
    }

    @Test fun aNewCampsite_startsWhereThePhoneIs_andIsSavedThere() {
        launch()
        compose.onNode(hasText("Your location", substring = true) and hasAnyAncestor(hasTestTag("form_map")), useUnmergedTree = true).assertExists()
        field("form_name").performTextInput("Bow River Sites")
        field("form_location").performTextInput("Canmore, AB")
        save()
        assertEquals(51.089, saved().latitude!!, 1e-9)
        assertEquals(-115.358, saved().longitude!!, 1e-9)
    }

    @Test fun withoutThePhonesLocation_theFormOffersToUseIt() {
        launch(location = null)
        compose.onNodeWithTag("form_use_location").assertExists()
    }

    @Test fun withoutAPinOrThePhonesLocation_theFormAsksForASpot_andDoesntMoveOn() {
        launch(location = null)
        field("form_name").performTextInput("Bow River Sites")
        field("form_location").performTextInput("Canmore, AB")
        tap("form_next")
        compose.onNodeWithTag("form_map_error").assertExists()
        compose.onNodeWithTag("form_price").assertDoesNotExist()
        assertTrue(store.snapshot.campsites.isEmpty())
    }

    @Test fun onceTheLocationIsKnown_theFormMovesOn_andSavesThere() {
        launch(location = null)
        field("form_name").performTextInput("Bow River Sites")
        field("form_location").performTextInput("Canmore, AB")
        tap("form_next")
        compose.onNodeWithTag("form_map_error").assertExists()
        DeviceLocation.set(GeoPoint(51.2, -115.6))
        save()
        assertEquals(51.2, saved().latitude!!, 1e-9)
        assertTrue(saved().hasMapLocation)
    }

    @Test fun form_withoutANameOrLocation_doesNotMoveOn() {
        launch()
        tap("form_next")
        compose.onNodeWithTag("form_price").assertDoesNotExist()
        compose.onNodeWithTag("form_name").assertExists()
        assertTrue(store.snapshot.campsites.isEmpty())
    }

    private companion object { const val NOW = 1_792_162_800_000L }
}
