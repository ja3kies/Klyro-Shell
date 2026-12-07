package com.oryn.terminal.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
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
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.File

class KiviiReferencePickerUiTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    private fun picker(dark: Boolean = false, apply: (String) -> Unit = {}) {
        ui.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(dark, "lime")) {
                    KlyroColorPickerDialog(0xFF087DDF.toInt(), onApply = apply, onDismiss = {})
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
}
