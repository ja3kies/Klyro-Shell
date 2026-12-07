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
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class KlyroAccentRotationUiTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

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
                ui.onAllNodes(hasTestTag("appearance-accent-rotation"))
                    .fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
            }
            ui.onNodeWithTag("appearance-accent-rotation").performClick()
            ui.onNodeWithText("Every hour").assertIsNotEnabled()
            ui.onNode(hasText("Off") and hasAnyAncestor(isPopup())).assertIsEnabled()
            ui.runOnUiThread {
                prefs.edit().putString("custom_favorites",
                    "#FFFFBCD9|Cotton Candy\n#FF44AA66|Mint").commit()
            }
            ui.onNodeWithText("Every hour").assertIsEnabled().performClick()
            ui.onNodeWithTag("appearance-accent-rotation").assertExists().performClick()
            ui.onNode(hasText("Every hour") and hasAnyAncestor(isPopup())).assertIsSelected()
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
