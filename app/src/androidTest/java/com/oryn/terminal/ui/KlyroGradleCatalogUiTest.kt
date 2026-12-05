package com.oryn.terminal.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class KlyroGradleCatalogUiTest {
    @get:Rule val ui = createComposeRule()

    @Test fun curatedCardsDoNotSendQueriesUntilTheUserSubmits() {
        val calls = AtomicInteger()
        ui.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    KlyroGradleCatalog {
                        calls.incrementAndGet()
                        assertEquals("viewlint", it)
                        listOf("io.github.dev-vikas-soni.viewlint")
                    }
                }
            }
        }
        ui.onNodeWithTag("gradle-featured-VIEWLINT").assertExists()
        ui.onNodeWithTag("gradle-portal-query").performTextInput("viewlint")
        ui.waitForIdle()
        assertEquals(0, calls.get())
        ui.onNodeWithTag("gradle-portal-submit").performClick()
        ui.waitUntil(5_000) {
            ui.onAllNodesWithTag("gradle-result-io.github.dev-vikas-soni.viewlint").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(1, calls.get())
        ui.onNodeWithTag("gradle-featured-VIEWLINT").assertExists()
    }

    @Test fun portalErrorLeavesTheCuratedCardsAvailable() {
        ui.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    KlyroGradleCatalog { throw IOException("offline") }
                }
            }
        }
        ui.onNodeWithTag("gradle-portal-query").performTextInput("viewlint")
        ui.onNodeWithTag("gradle-portal-submit").performClick()
        ui.waitUntil(5_000) { ui.onAllNodesWithTag("gradle-portal-error").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithTag("gradle-featured-VIEWLINT").assertExists()
    }
}
