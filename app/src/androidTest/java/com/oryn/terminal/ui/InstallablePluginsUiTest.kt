package com.oryn.terminal.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class InstallablePluginsUiTest {
    @get:Rule val ui = createComposeRule()

    @Before fun resetBefore() = resetReport()
    @After fun resetAfter() = resetReport()

    private fun resetReport() {
        InstrumentationRegistry.getInstrumentation().targetContext
            .getSharedPreferences("klyro_native_extensions", 0).edit().remove("workspace-report").commit()
    }

    @Test fun offlineModuleUsesRealWorkspaceCounts() {
        ui.setContent { MaterialTheme { KlyroInstallablePluginsPage(KlyroWorkspaceReport("Example", 3, 1)) {} } }
        ui.onAllNodes(hasSetTextAction())[0].performTextInput("Workspace report")
        ui.onNodeWithTag("klyro_plugin_catalog").performScrollToNode(hasText("Details"))
        ui.onNodeWithText("Open report").assertDoesNotExist()
        ui.onNodeWithText("Details").performClick()
        ui.waitUntil(20_000) {
            ui.onAllNodesWithText("Enable").fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText("Enable").performClick()
        ui.waitUntil(20_000) {
            ui.onAllNodesWithText("Open report").fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText("Open report").performClick()
        ui.onNodeWithText("Example").assertIsDisplayed()
        ui.onNodeWithText("Running shells: 2").assertIsDisplayed()
        ui.onNodeWithText("Finished sessions: 1").assertIsDisplayed()
    }
}
