/*
 * ButtonsTest.kt (Aditya)
 *
 * Purpose: Compose UI tests for Buttons.kt: each button runs its action once, a disabled or
 * loading button does nothing, and the red count on a round button sits whole over its edge with
 * the number centred inside it.
 *
 * AI use: written with AI assistance (Claude Opus 5.5, Anthropic, November 20, 2026). Prompt: "Write UI tests for the buttons in Buttons.kt."
 * Reviewed, edited and run by Team Carbon.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.compose.ui.unit.height
import kotlin.math.abs
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ButtonsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun primary_secondary_danger_andLink_eachRunTheirAction() {
        var taps = mutableListOf<String>()
        compose.setContent {
            EventsTheme {
                androidx.compose.foundation.layout.Column {
                    PrimaryButton("Join", { taps += "primary" }, Modifier.testTag("p"))
                    SecondaryButton("Leave", { taps += "secondary" }, Modifier.testTag("s"))
                    DangerButton("Delete", { taps += "danger" }, Modifier.testTag("d"))
                    TextLinkButton("Forgot?", { taps += "link" }, Modifier.testTag("l"))
                }
            }
        }
        listOf("p", "s", "d", "l").forEach { compose.onNodeWithTag(it).performClick() }
        assertEquals(listOf("primary", "secondary", "danger", "link"), taps)
    }

    @Test fun aDisabledButton_doesNothing() {
        var taps = 0
        compose.setContent { EventsTheme { PrimaryButton("Join", { taps++ }, Modifier.testTag("p"), enabled = false) } }
        compose.onNodeWithTag("p").assertIsNotEnabled().performClick()
        assertEquals(0, taps)
    }

    @Test fun aLoadingButton_doesNothing_whileItWorks() {
        var taps = 0
        compose.setContent { EventsTheme { PrimaryButton("Join", { taps++ }, Modifier.testTag("p"), loading = true) } }
        compose.onNodeWithTag("p").performClick()
        assertEquals(0, taps)
    }

    @Test fun glassIconButton_isNamedForScreenReaders_andShowsItsCount() {
        var taps = 0
        compose.setContent { EventsTheme { GlassIconButton(R.drawable.ic_bell, "Notifications", { taps++ }, badgeText = "3") } }
        compose.onNodeWithContentDescription("Notifications").performClick()
        assertEquals(1, taps)
        compose.onNodeWithText("3").assertExists()
    }

    @Test fun glassIconButtonCount_isntCutOffByTheButtonsRoundTapArea() {
        compose.setContent { EventsTheme { androidx.compose.foundation.layout.Box(Modifier.padding(24.dp)) { GlassIconButton(R.drawable.ic_bell, "Notifications", {}, badgeText = "1") } } }
        compose.onNodeWithTag("count_badge").assertIsDisplayed()
        compose.onNode(hasTestTag("count_badge") and hasAnyAncestor(hasClickAction())).assertDoesNotExist()
    }

    @Test fun glassIconButtonCount_overlapsTheCirclesTopRightEdge() {
        compose.setContent { EventsTheme { androidx.compose.foundation.layout.Box(Modifier.padding(24.dp)) { GlassIconButton(R.drawable.ic_bell, "Notifications", {}, badgeText = "1") } } }
        val button = compose.onNode(hasClickAction()).getBoundsInRoot()
        val count = compose.onNodeWithTag("count_badge").getBoundsInRoot()
        assertTrue("reaches past the right edge", count.right > button.right)
        assertTrue("reaches above the top edge", count.top < button.top)
        assertTrue("still overlaps the circle", count.left < button.right && count.bottom > button.top)
    }

    @Test fun countBadge_centresItsNumberInsideTheCircle() {
        compose.setContent { EventsTheme { CountBadge("1") } }
        val circle = compose.onNodeWithTag("count_badge").getBoundsInRoot()
        val number = compose.onNodeWithText("1").getBoundsInRoot()
        assertTrue("inside left and right", number.left >= circle.left && number.right <= circle.right)
        assertTrue("inside top and bottom", number.top >= circle.top && number.bottom <= circle.bottom)
        assertTrue("centred", abs(((number.top + number.bottom) - (circle.top + circle.bottom)).value) <= 2f)
    }

    @Test fun countBadge_staysRound_andTwoDigitsStayInside() {
        compose.setContent { EventsTheme { CountBadge("9+") } }
        val circle = compose.onNodeWithTag("count_badge").getBoundsInRoot()
        val number = compose.onNodeWithText("9+").getBoundsInRoot()
        assertTrue("at least as wide as tall", circle.width >= circle.height)
        assertTrue("$number in $circle", number.left >= circle.left && number.right <= circle.right && number.top >= circle.top && number.bottom <= circle.bottom)
    }

    @Test fun glassIconButton_canBeTappedAnywhereIn48dp() {
        var taps = 0
        compose.setContent { EventsTheme { GlassIconButton(R.drawable.ic_arrow_back, "Back", { taps++ }) } }
        compose.onNodeWithContentDescription("Back").onParent().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        compose.onNode(hasClickAction()).performClick()
        assertEquals(1, taps)
    }
}
