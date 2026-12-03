package com.oryn.terminal.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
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
        ui.onNodeWithTag("klyro_plugin_catalog").performScrollToNode(hasText("Workspace report"))
        ui.onNodeWithText("Open report").assertDoesNotExist()
        ui.onNodeWithText("Workspace report").performClick()
        ui.waitUntil(20_000) {
            ui.onAllNodesWithText("Enable").fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText("Enable").performClick()
        ui.waitUntil(20_000) {
            ui.onAllNodesWithText("Enabled").fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText("Workspace report").performClick()
        ui.onNodeWithText("Open report").performClick()
        ui.onNodeWithText("Example").assertIsDisplayed()
        ui.onNodeWithText("Running shells: 2").assertIsDisplayed()
        ui.onNodeWithText("Finished sessions: 1").assertIsDisplayed()
    }

    @Test fun aThemeIsInstalledAppliedAndThenRestoredWithoutChangingAppTheme() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = ctx.getSharedPreferences("klyro_terminal_packs", 0)
        val appTheme = ctx.getSharedPreferences("klyro_ui_theme", 0).all
        prefs.edit().clear().commit()
        try {
            ui.setContent { MaterialTheme { KlyroInstallablePluginsPage(KlyroWorkspaceReport("Example", 0, 0)) {} } }
            ui.onNodeWithText("Blue Hour").performClick()
            ui.onNodeWithText("Install").performClick()
            ui.waitUntil(10_000) { prefs.getString("installed", "")?.contains("blue-hour") == true }
            org.junit.Assert.assertNull(prefs.getString("theme", null))
            ui.onNodeWithText("Blue Hour").performClick()
            ui.onNodeWithText("Apply").performClick()
            ui.waitUntil(10_000) { prefs.getString("theme", null) == "blue-hour" }
            ui.onNodeWithText("Blue Hour").performClick()
            ui.onNodeWithText("Restore previous").performClick()
            ui.waitUntil(10_000) { prefs.getString("theme", null) == null }
            org.junit.Assert.assertEquals(appTheme, ctx.getSharedPreferences("klyro_ui_theme", 0).all)
        } finally {
            prefs.edit().clear().commit()
        }
    }
}
