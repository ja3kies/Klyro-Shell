package com.oryn.terminal.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class KlyroAccentRotationUiTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    private val rotationRow = "appearance-accent-rotation"
    private val hourlyChoice = hasText("Every hour") and hasAnyAncestor(isPopup())

    private fun openRotationMenu() {
        ui.onNodeWithTag(rotationRow).performClick()
        // The modal opens a separate Android window. Wait for its own semantics;
        // the host can lose focus before the Popup has attached its Compose root.
        ui.waitUntil(10_000) {
            ui.onAllNodes(hourlyChoice).fetchSemanticsNodes(atLeastOneRootRequired = false).size == 1
        }
    }

    @Test fun requiresTwoSavedColorsAndArmsWithoutChangingAccent() {
        val prefs = ui.activity.getSharedPreferences("klyro_ui_theme", Context.MODE_PRIVATE)
        val store = KlyroAccentRotationPreferences(ui.activity)
        val originalRotation = store.read()
        val originalFavorites = prefs.getString("custom_favorites", null)
        val originalAccent = prefs.getString("accent_id", null)
        try {
            ui.runOnUiThread {
                store.setCadence(AccentRotationCadence.OFF)
                prefs.edit().putString("custom_favorites", "#FFFFBCD9|Cotton Candy").commit()
            }
            ui.setContent { MaterialTheme { KlyroAccentRotationSetting(store) } }
            // The emulator can still be attaching the window when the first touch is queued.
            ui.waitUntil(10_000) {
                ui.onAllNodes(hasTestTag(rotationRow))
                    .fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
            }
            openRotationMenu()
            ui.onNode(hourlyChoice).assertIsNotEnabled()
            ui.onNode(hasText("Off") and hasAnyAncestor(isPopup())).assertIsEnabled()
            ui.runOnUiThread {
                prefs.edit().putString("custom_favorites",
                    "#FFFFBCD9|Cotton Candy\n#FF44AA66|Mint").commit()
            }
            ui.onNode(hourlyChoice).assertIsEnabled().performClick()
            ui.waitUntil(10_000) {
                ui.onAllNodes(hasTestTag(rotationRow)).fetchSemanticsNodes(atLeastOneRootRequired = false).size == 1 &&
                    ui.onAllNodes(isPopup()).fetchSemanticsNodes(atLeastOneRootRequired = false).isEmpty()
            }
            openRotationMenu()
            ui.onNode(hourlyChoice).assertIsSelected()
            ui.onNode(hasText("Off") and hasAnyAncestor(isPopup())).assertIsEnabled().performClick()
            ui.onNode(isPopup()).assertDoesNotExist()
            org.junit.Assert.assertEquals(originalAccent, prefs.getString("accent_id", null))
        } finally {
            ui.runOnUiThread {
                store.store(originalRotation)
                prefs.edit().putString("custom_favorites", originalFavorites)
                    .putString("accent_id", originalAccent).commit()
            }
        }
    }
}
