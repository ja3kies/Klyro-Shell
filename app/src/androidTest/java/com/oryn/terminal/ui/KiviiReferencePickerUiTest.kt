package com.oryn.terminal.ui

import android.graphics.Bitmap
import android.content.Context
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.File

class KiviiReferencePickerUiTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    private val favorites get() = ui.activity.getSharedPreferences("klyro_ui_theme", Context.MODE_PRIVATE)

    @After fun resetSavedColors() {
        favorites.edit().remove("custom_favorites").commit()
    }

    private fun seedSaved(hexes: List<String>) {
        val fixtures = hexes.mapIndexed { index, hex -> KlyroFavoriteColors.Favorite(hex, "Test ${index + 1}") }
        favorites.edit().putString("custom_favorites", KlyroFavoriteColors.encode(fixtures)).commit()
    }

    private fun picker(dark: Boolean = false, color: Int = 0xFF087DDF.toInt(), apply: (String) -> Unit = {}) {
        ui.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(dark, "lime")) {
                    KlyroColorPickerDialog(color, onApply = apply, onDismiss = {})
                }
            }
        }
    }

    private fun capture(appearance: String) {
        val file = File(ui.activity.filesDir, "reference-picker-$appearance.png")
        val image = ui.onNodeWithTag("kivii-reference-picker").assertIsDisplayed()
            .captureToImage().asAndroidBitmap()
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun lightPanelAndOpacityApplyOnlyOnConfirmation() {
        var applied: String? = null
        seedSaved(listOf(
            "#FF377EEA", "#FFDC521C", "#FFA04BF1", "#FFAB31DF",
            "#FFF03957", "#FF30BD75", "#FFDDB21D", "#FFE63B9D",
            "#FFF4AA26", "#FF13A4C4", "#FF39AFA1", "#FF73CC27",
            "#FF1BBCCC", "#FF21B978", "#FFF7495C", "#FFD345ED"
        ))
        picker { applied = it }
        capture("light")
        ui.onNodeWithTag("kivii-picker-plane").assertIsDisplayed()
        ui.onNodeWithContentDescription("Opacity").performSemanticsAction(SemanticsActions.SetProgress) { it(.5f) }
        ui.onNodeWithText("50%").assertIsDisplayed()
        ui.runOnIdle { assertEquals(null, applied) }
        ui.onNodeWithText("Apply").performClick()
        ui.runOnIdle { assertEquals("custom:#80087DDF", applied) }
    }

    @Test fun darkPanelSwitchesFormatsRejectsInvalidRgbAndPreservesExactColor() {
        var applied: String? = null
        seedSaved(listOf(
            "#FF377EEA", "#FFDC521C", "#FFA04BF1", "#FFAB31DF",
            "#FFF03957", "#FF30BD75", "#FFDDB21D", "#FFE63B9D",
            "#FFF4AA26", "#FF13A4C4", "#FF39AFA1", "#FF73CC27",
            "#FF1BBCCC", "#FF21B978", "#FFF7495C", "#FFD345ED"
        ))
        picker(dark = true) { applied = it }
        capture("dark")
        ui.onNodeWithText("Hex").performClick()
        ui.onNodeWithText("RGB").performClick()
        val field = ui.onNodeWithTag("kivii-picker-value")
        field.performScrollTo().performTextReplacement("256, 7, 255")
        ui.onNodeWithText("Apply").assertIsNotEnabled()
        field.performTextReplacement("0, 7, 255")
        ui.onNodeWithText("Apply").assertIsDisplayed().performClick()
        ui.runOnIdle { assertEquals("custom:#FF0007FF", applied) }
    }

    @Test fun saturatedBlueAndNineSavedColorsKeepTheirControlsClear() {
        seedSaved(listOf(
            "#FF00BDEA", "#FFA5FF00", "#FFDFF1A2", "#FF803800", "#FFFF0000",
            "#FF9900FF", "#FFFF0099", "#FF00F2D1", "#FF0007FF"
        ))
        picker(dark = true, color = 0xFF0007FF.toInt())
        ui.onNodeWithTag("kivii-picker-footer").assertIsDisplayed().assertHeightIsAtLeast(60.dp)
        ui.onNodeWithTag("kivii-picker-swatch-#FF0007FF")
            .performScrollTo().assertIsDisplayed().assertIsSelected().assertHeightIsAtLeast(48.dp)
        capture("blue-edge")
    }

    @Test fun anEmptyLibraryDoesNotInventColors() {
        resetSavedColors()
        picker()
        ui.onNodeWithTag("kivii-picker-empty").assertIsDisplayed()
        ui.onNodeWithTag("kivii-picker-swatch-#FF357DED").assertDoesNotExist()
        ui.onNodeWithContentDescription("Opacity").performSemanticsAction(SemanticsActions.SetProgress) { it(.5f) }
        ui.onNodeWithTag("kivii-picker-last-colors").performScrollTo().performClick()
        ui.onNodeWithTag("kivii-reference-picker").assertIsDisplayed()
        ui.onNodeWithTag("kivii-picker-library").assertIsDisplayed()
        ui.onNodeWithTag("kivii-picker-plane").assertDoesNotExist()
        ui.onNodeWithText("Save current color").assertIsDisplayed()
        capture("library")
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        ui.onNodeWithTag("kivii-picker-library").assertDoesNotExist()
        ui.onNodeWithTag("kivii-picker-plane").assertExists()
        ui.onNodeWithText("50%").performScrollTo().assertIsDisplayed()
    }

    @Test fun onlySavedColorsAreShownAndSelectingOneDoesNotCommitIt() {
        seedSaved(listOf("#80443322", "#FF275AC1"))
        var applied: String? = null
        picker { applied = it }
        ui.onNodeWithTag("kivii-picker-swatch-#FF275AC1").assertIsDisplayed()
        ui.onNodeWithTag("kivii-picker-swatch-#FF357DED").assertDoesNotExist()
        ui.onNodeWithTag("kivii-picker-swatch-#80443322").performClick()
        ui.onNodeWithText("50%").assertIsDisplayed()
        ui.runOnIdle { assertEquals(null, applied) }
        ui.onNodeWithText("Apply").performClick()
        ui.runOnIdle { assertEquals("custom:#80443322", applied) }
    }
}
