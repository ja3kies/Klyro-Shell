package com.oryn.terminal.ui

import android.view.KeyEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class KlyroAnchoredMenuUiTest {
    @get:Rule val ui = createComposeRule()

    @Test fun smallAnchorAtLargeTextSupportsScrollSelectionBackAndOutsideTap() {
        val expanded = mutableStateOf(false)
        val selected = mutableStateOf(1)
        val lastLabel = "Fifth motif choice"
        ui.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                MaterialTheme {
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.align(Alignment.TopStart).size(48.dp).testTag("outside"))
                        Box(Modifier.align(Alignment.BottomEnd)) {
                            TextButton(onClick = { expanded.value = true }) { Text("Options") }
                            KlyroAnchoredMenu(
                                title = "Illustration",
                                expanded = expanded.value,
                                onDismissRequest = { expanded.value = false },
                                maxWidth = 180.dp,
                                maxHeight = 144.dp,
                                singleChoice = true
                            ) {
                                for (index in 1..5) {
                                    KlyroMenuChoice(
                                        label = if (index == 5) lastLabel else "Option $index",
                                        selected = selected.value == index,
                                        onClick = { selected.value = index; expanded.value = false }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        fun openMenu() { ui.onNodeWithText("Options").performClick() }
        openMenu()
        ui.onNodeWithText("Option 1").assertIsSelected()
        ui.onNodeWithText(lastLabel).performScrollTo().assertIsDisplayed().performClick()
        ui.runOnIdle { assertEquals(5, selected.value) }

        openMenu()
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        ui.onNodeWithText("Option 1").assertDoesNotExist()
        ui.onNodeWithText("Options").assertIsDisplayed()

        openMenu()
        ui.onNodeWithTag("outside").performTouchInput { click() }
        ui.onNodeWithText("Option 1").assertDoesNotExist()
        ui.onNodeWithText("Options").assertIsDisplayed()
    }
}
