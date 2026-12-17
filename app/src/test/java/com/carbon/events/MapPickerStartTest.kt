/**
 * MapPickerStartTest.kt (Aditya)
 *
 * Purpose: Unit tests for where the campsite form's map picker opens (mapPickerStart in
 * CampsiteForm.kt): on the campsite's pin when it has one, otherwise where the owner's phone is,
 * otherwise on the picker's Banff default; the pin a new campsite is saved with (newCampsitePin):
 * the one the owner set, else where their phone is, else none, so the owner must set it on the map;
 * and that a new campsite's form asks for location permission as soon as it opens.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * An owner in Canmore registering a campsite.
 *
 * @author Aditya Nair
 */
class MapPickerStartTest {
    private val canmore = GeoPoint(51.089, -115.358)

    @Test fun aCampsiteWithAPin_opensOnItsPin() = assertEquals(51.5 to -116.0, mapPickerStart(51.5, -116.0, canmore))

    @Test fun withNoPin_itOpensWhereThePhoneIs() = assertEquals(51.089 to -115.358, mapPickerStart(null, null, canmore))

    @Test fun withNoPinAndNoLocation_itOpensOnTheDefault() = assertNull(mapPickerStart(null, null, null))

    @Test fun aHalfSetPin_countsAsNoPin() = assertEquals(51.089 to -115.358, mapPickerStart(51.5, null, canmore))

    @Test fun theDefaultPin_isBanff() = assertEquals(51.1784 to -115.5708, DEFAULT_MAP_PIN)

    @Test fun aCampsiteSavedWithAPin_keepsIt() = assertEquals(51.5 to -116.0, newCampsitePin(51.5, -116.0, null))

    @Test fun aCampsiteSavedWithoutAPin_goesWhereThePhoneIs() = assertEquals(51.089 to -115.358, newCampsitePin(null, null, canmore))

    @Test fun aPinTheOwnerSet_beatsThePhonesLocation() = assertEquals(51.5 to -116.0, newCampsitePin(51.5, -116.0, canmore))

    @Test fun aHalfSetPin_isSavedWhereThePhoneIs() = assertEquals(51.089 to -115.358, newCampsitePin(51.5, null, canmore))

    @Test fun withNoPinAndNoLocation_thereIsNoPin_soTheOwnerMustSetOne() = assertNull(newCampsitePin(null, null, null))

    @Test fun aNewCampsitesForm_asksForLocation_whenItsNotAllowedYet() = assertTrue(asksForLocationOnOpen(isNew = true, allowed = false))

    @Test fun itDoesntAsk_whenLocationIsAlreadyAllowed() = assertFalse(asksForLocationOnOpen(isNew = true, allowed = true))

    @Test fun editingACampsite_neverAsks() = assertFalse(asksForLocationOnOpen(isNew = false, allowed = false))
}
