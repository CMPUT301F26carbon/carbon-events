/*
 * MapPickerStartTest.kt (Aditya)
 *
 * Purpose: Unit tests for where the campsite form's map picker opens (mapPickerStart in
 * CampsiteForm.kt): on the campsite's pin when it has one, otherwise where the owner's phone is,
 * otherwise on the picker's Banff default.
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, December 2, 2026). Prompt: "Write
 * tests for the map opening on the phone's location." Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** An owner in Canmore registering a campsite. */
class MapPickerStartTest {
    private val canmore = GeoPoint(51.089, -115.358)

    @Test fun aCampsiteWithAPin_opensOnItsPin() = assertEquals(51.5 to -116.0, mapPickerStart(51.5, -116.0, canmore))

    @Test fun withNoPin_itOpensWhereThePhoneIs() = assertEquals(51.089 to -115.358, mapPickerStart(null, null, canmore))

    @Test fun withNoPinAndNoLocation_itOpensOnTheDefault() = assertNull(mapPickerStart(null, null, null))

    @Test fun aHalfSetPin_countsAsNoPin() = assertEquals(51.089 to -115.358, mapPickerStart(51.5, null, canmore))
}
