package com.oryn.terminal.ui

import android.content.Context
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

class KiviiCompactPickerUiTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    private val favorites get() = ui.activity.getSharedPreferences("klyro_ui_theme", Context.MODE_PRIVATE)
    private val automation get() = InstrumentationRegistry.getInstrumentation().uiAutomation

    @After fun resetSavedColors() {
        favorites.edit().remove("custom_favorites").commit()
    }

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command))
            .bufferedReader().use { it.readText() }

    private fun keyboardIsShown(): Boolean =
        Regex("""\bmInputShown\s*=\s*true\b""").containsMatchIn(shell("dumpsys input_method"))

    private fun capture(state: String) {
        val image = requireNotNull(automation.takeScreenshot())
        try {
            File(ui.activity.filesDir, "reference-picker-compact-$state.png")
                .outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally {
            image.recycle()
        }
    }

    @Test fun narrowWindowAt200PercentKeepsSavedColorsAndDraftAfterKeyboardBack() {
        val config = ui.activity.resources.configuration
        assertTrue("Expected Android font scale 2, actual ${config.fontScale}", config.fontScale in 1.99f..2.01f)
        assertTrue("Expected compact window, actual ${config.screenWidthDp} dp", config.screenWidthDp in 300..330)
        assertTrue("Expected short window, actual ${config.screenHeightDp} dp", config.screenHeightDp in 450..560)
        val saved = listOf("#FF00BDEA", "#FFA5FF00", "#FFDFF1A2", "#FF803800", "#FFFF0000",
            "#FF9900FF", "#FFFF0099", "#FF00F2D1", "#FF0007FF")
        assertTrue(favorites.edit().putString("custom_favorites", KlyroFavoriteColors.encode(
            saved.mapIndexed { index, hex -> KlyroFavoriteColors.Favorite(hex, "Test ${index + 1}") }
        )).commit())

        var applied: String? = null
        var dismissed = false
        ui.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(true, "lime")) {
                    KlyroColorPickerDialog(0xFF087DDF.toInt(),
                        onApply = { applied = it }, onDismiss = { dismissed = true })
                }
            }
        }

        ui.onNodeWithTag("kivii-picker-swatch-#FF357DED").assertDoesNotExist()
        val savedBlue = ui.onNodeWithTag("kivii-picker-swatch-#FF0007FF")
        savedBlue.performScrollTo().assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
        savedBlue.assertIsSelected()
        capture("saved")

        val editor = ui.onNodeWithTag("kivii-picker-value")
        editor.performScrollTo().performTouchInput { click() }
        ui.waitUntil(10_000) { keyboardIsShown() }
        editor.performTextReplacement("#123ABC")
        capture("keyboard")
        ui.onNodeWithText("Cancel").assertIsDisplayed()
        ui.onNodeWithText("Apply").assertIsDisplayed()
        ui.runOnIdle { assertEquals(null, applied) }

        shell("input keyevent KEYCODE_BACK")
        ui.waitUntil(10_000) { !keyboardIsShown() }
        ui.onNodeWithTag("kivii-picker-footer").assertIsDisplayed()
        ui.runOnIdle { assertEquals(false, dismissed) }
        capture("back")
        // A visible semantics node can still render only a fragment of the value.
        editor.assertWidthIsAtLeast(190.dp)
        ui.onNodeWithText("Apply").assertIsDisplayed().performClick()
        ui.runOnIdle { assertEquals("custom:#FF123ABC", applied) }
    }
}
