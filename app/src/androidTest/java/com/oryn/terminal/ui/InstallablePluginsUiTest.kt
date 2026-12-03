package com.oryn.terminal.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsSelected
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

    @Test fun catalogOnlyInstallsWhileTerminalAppearanceAppliesAndRestores() = withFreshPacks { prefs ->
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val appTheme = context.getSharedPreferences("klyro_ui_theme", 0).all
        val showCatalog = mutableStateOf(true)
        ui.setContent {
            MaterialTheme {
                if (showCatalog.value) KlyroInstallablePluginsPage(KlyroWorkspaceReport("Example", 1, 0)) {}
                else KlyroTerminalThemeSettings()
            }
        }
        ui.onNodeWithTag("klyro_plugin_catalog").performScrollToNode(hasText("Blue Hour"))
        ui.onNodeWithText("Blue Hour").performClick()
        ui.onNodeWithText("Install").performClick()
        ui.waitUntil(10_000) { prefs.getString("installed", "")?.contains("blue-hour") == true }
        org.junit.Assert.assertNull(prefs.getString("theme", null))
        ui.onNodeWithText("Blue Hour").performClick()
        ui.onNodeWithText("Apply").assertDoesNotExist()
        ui.onNodeWithText("Restore previous").assertDoesNotExist()
        ui.onNodeWithText("Close").performClick()

        ui.runOnIdle { showCatalog.value = false }
        ui.onNodeWithTag("terminal-theme-picker").performClick()
        ui.onNodeWithTag("terminal-theme-default").assertIsSelected()
        ui.onNodeWithTag("terminal-theme-choice-campfire").assertDoesNotExist()
        ui.onNodeWithTag("terminal-theme-choice-blue-hour").performClick()
        ui.waitUntil(10_000) { prefs.getString("theme", null) == "blue-hour" }
        ui.onNodeWithTag("terminal-theme-picker").performClick()
        ui.onNodeWithTag("terminal-theme-choice-blue-hour").assertIsSelected()
        ui.onNodeWithTag("terminal-theme-default").performClick()
        ui.waitUntil(10_000) { prefs.getString("theme", null) == null }
        org.junit.Assert.assertEquals(appTheme, context.getSharedPreferences("klyro_ui_theme", 0).all)
    }

    @Test fun settingsShortcutBrowsesOnlyThemesAndNeverAppliesOnInstall() = withFreshPacks { prefs ->
        ui.setContent { MaterialTheme { KlyroTerminalThemeSettings() } }
        ui.onNodeWithTag("terminal-theme-picker").performClick()
        ui.onNodeWithTag("terminal-theme-default").assertIsSelected()
        ui.onNodeWithTag("terminal-theme-choice-blue-hour").assertDoesNotExist()
        ui.onNodeWithText("Close").performClick()
        ui.onNodeWithTag("terminal-theme-browse").performClick()
        ui.onNodeWithTag("terminal-theme-catalog").performScrollToNode(hasText("Pitch Cyan"))
        ui.onNodeWithTag("terminal-theme-catalog-pitch-cyan").performClick()
        ui.onNodeWithTag("terminal-theme-install-pitch-cyan").assertIsDisplayed().performClick()
        ui.waitUntil(10_000) { prefs.getString("installed", "")?.contains("pitch-cyan") == true }
        org.junit.Assert.assertNull(prefs.getString("theme", null))
        ui.onNodeWithText("Apply").assertDoesNotExist()
        ui.onNodeWithText("Back to themes").performClick()
        ui.onNodeWithTag("terminal-theme-catalog").assertIsDisplayed()
        ui.onNodeWithText("Close").performClick()
        ui.onNodeWithTag("terminal-theme-picker").performClick()
        ui.onNodeWithTag("terminal-theme-choice-pitch-cyan").assertIsDisplayed()
    }

    private fun withFreshPacks(test: (android.content.SharedPreferences) -> Unit) {
        val prefs = InstrumentationRegistry.getInstrumentation().targetContext
            .getSharedPreferences("klyro_terminal_packs", 0)
        val keys = listOf("installed", "theme", "keys", "theme_history", "keys_history")
        val backup = keys.associateWith { prefs.getString(it, null) }
        prefs.edit().apply { keys.forEach { remove(it) } }.commit()
        try {
            test(prefs)
        } finally {
            prefs.edit().apply { backup.forEach { (key, value) -> putString(key, value) } }.commit()
        }
    }
}
