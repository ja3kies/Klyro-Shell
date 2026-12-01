package com.oryn.terminal.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Pinned commands must be reachable from an always-visible, labelled switch. */
class KlyroKeyboardModeSwitchUiTest {
    @get:Rule val ui = createComposeRule()

    private fun render() {
        ui.setContent {
            var pinnedVisible by mutableStateOf(false)
            KlyroKeyboardModeSwitch(
                pinnedVisible = pinnedVisible,
                onToggle = { pinnedVisible = !pinnedVisible }
            )
        }
    }

    @Test fun switchNamesTheCurrentPageAndExposesSelection() {
        render()
        ui.onNodeWithTag("terminal-keyboard-mode-switch").assertIsNotSelected()
        ui.onNodeWithText("Keys").assertExists()
        ui.onNodeWithContentDescription("Keyboard page: Terminal keys")
            .assertIsNotSelected()
            .performClick()
        ui.onNodeWithText("Pinned").assertExists()
        ui.onNodeWithContentDescription("Keyboard page: Pinned commands")
            .assertIsSelected()
            .performClick()
        ui.onNodeWithText("Keys").assertExists()
    }

    @Test fun switchMeetsTheMinimumTouchTargetWithoutTinyDots() {
        render()
        val height = ui.onNodeWithTag("terminal-keyboard-mode-switch")
            .fetchSemanticsNode().boundsInRoot.height
        assertTrue("switch height was ${height}px", height >= 48.dp.value * ui.density.density)
    }

    @Test fun largeFontKeepsVisiblePageLabelAndAccessibleAction() {
        ui.setContent {
            val density = LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                LocalDensity provides Density(density.density, 2f)
            ) {
                KlyroKeyboardModeSwitch(pinnedVisible = true, onToggle = {})
            }
        }

        ui.onNodeWithText("Pinned").assertExists()
        ui.onNodeWithContentDescription("Keyboard page: Pinned commands").assertIsSelected()
    }
}
