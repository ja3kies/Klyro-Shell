package com.oryn.terminal.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.File

class KiviiModalHierarchyUiTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    private fun capture(name: String) {
        ui.waitForIdle()
        val shot = requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            File(ui.activity.filesDir, "modal-hierarchy-$name.png").outputStream()
                .use { check(shot.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally {
            shot.recycle()
        }
    }

    @Test fun primaryQuietAndDestructiveActionsRetainDistinctOutcomes() {
        var confirmed = 0
        ui.setContent {
            var step by remember { mutableStateOf(0) }
            MaterialTheme {
                CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(true, "custom:#FF0007FF")) {
                    when (step) {
                        0 -> KlyroDialog(
                            title = { Text("Save color?") },
                            text = { Text("The color will be available in your library.") },
                            onDismissRequest = { step = 1 },
                            confirmButton = { KlyroModalPrimaryButton(onClick = { step = 1 }) { Text("Save color") } },
                            dismissButton = { KlyroModalQuietButton(onClick = { step = 1 }) { Text("Cancel") } }
                        )
                        1 -> KlyroCloseSessionDialog("Demo", true, onDismiss = { step = 2 },
                            onConfirm = { confirmed++; step = 3 })
                        2 -> KlyroCloseSessionDialog("Demo", false, onDismiss = { step = 3 },
                            onConfirm = { confirmed++; step = 3 })
                        else -> Unit
                    }
                }
            }
        }
        ui.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).assertIsDisplayed()
        ui.onNodeWithText("Save color").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        ui.onNodeWithText("Cancel").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        capture("primary")
        ui.onNodeWithText("Save color").performClick()
        ui.onNodeWithText("Stops the shell and its running commands. Other sessions stay open.").assertIsDisplayed()
        ui.onNodeWithText("Close session").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        ui.onNodeWithText("Keep session").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        capture("danger")
        ui.onNodeWithText("Keep session").performClick()
        ui.runOnIdle { assertEquals(0, confirmed) }
        ui.onNodeWithText("Clears this session’s retained output. Other sessions stay open.").assertIsDisplayed()
        ui.onNodeWithText("Close session").performClick()
        ui.runOnIdle { assertEquals(1, confirmed) }
    }
}
