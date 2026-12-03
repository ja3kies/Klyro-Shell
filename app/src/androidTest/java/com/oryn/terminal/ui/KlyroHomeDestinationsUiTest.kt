package com.oryn.terminal.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class KlyroHomeDestinationsUiTest {
    @get:Rule val ui = createComposeRule()

    @Test fun destinationsAreVisibleAndEachDispatchesOnlyItsOwnAction() {
        val actions = mutableListOf<String>()
        ui.setContent {
            MaterialTheme {
                KlyroHomeDestinations("Project Birch",
                    { actions += "workspaces" }, { actions += "plugins" }, { actions += "settings" })
            }
        }

        ui.onNodeWithText("Project Birch").assertExists()
        ui.onNodeWithText("Workspaces").performClick()
        ui.onNodeWithText("Plugins").performClick()
        val settings = ui.onNodeWithText("Settings")
        val semantics = settings.fetchSemanticsNode().config
        assertEquals(Role.Button, semantics[SemanticsProperties.Role])
        assertEquals("Open Klyro settings", semantics[SemanticsActions.OnClick].label)
        settings.performClick()

        ui.runOnIdle { assertEquals(listOf("workspaces", "plugins", "settings"), actions) }
    }

    @Test fun largeTypeKeepsSecondaryDestinationsOnTheirOwnRows() {
        ui.setContent {
            val density = Density(LocalDensity.current.density, fontScale = 1.5f)
            CompositionLocalProvider(LocalDensity provides density) {
                MaterialTheme {
                    Box(Modifier.width(360.dp)) {
                        KlyroHomeDestinations("A workspace with a long name", {}, {}, {})
                    }
                }
            }
        }

        val plugins = ui.onNodeWithText("Plugins").fetchSemanticsNode().boundsInRoot
        val settings = ui.onNodeWithText("Settings").fetchSemanticsNode().boundsInRoot
        assertTrue("Secondary destinations must not share a row at large font scale",
            plugins.bottom <= settings.top)
    }
}
