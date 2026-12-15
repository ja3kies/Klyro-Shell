package com.oryn.terminal.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KlyroStateMotionTest {
    @get:Rule val ui = createComposeRule()

    @Test fun switchUsesOneAccessibleToggleAndTracksSavedState() {
        var changes = 0
        ui.setContent {
            var checked by remember { mutableStateOf(false) }
            MaterialTheme {
                KlyroAnimatedSwitchRow("Glass key bar", "Use translucent terminal controls.",
                    checked = checked, motionEnabled = false,
                    onCheckedChange = { checked = it; changes++ })
            }
        }
        val toggle = ui.onNode(isToggleable())
        ui.onAllNodes(isToggleable()).assertCountEquals(1)
        toggle.assertIsOff().assertHeightIsAtLeast(48.dp)
        toggle.performClick()
        toggle.assertIsOn()
        toggle.performClick()
        toggle.assertIsOff()
        ui.runOnIdle { assertEquals(2, changes) }
    }

    @SdkSuppress(minSdkVersion = 29)
    @Test fun holdingSwitchDoesNotResizeThumbWithReducedMotion() {
        var changes = 0
        ui.setContent {
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "lime")) {
                MaterialTheme {
                    Surface(color = Color.White) {
                        KlyroAnimatedSwitchRow("Key bar", "Use translucent controls.",
                            checked = false, motionEnabled = false,
                            onCheckedChange = { changes++ })
                    }
                }
            }
        }
        val switch = ui.onNode(isToggleable()).assertIsOff().assertHeightIsAtLeast(48.dp)
        val drawing = ui.onNodeWithTag("klyro-switch-drawing", useUnmergedTree = true)
        fun thumbDiameter(): Int {
            val pixels = drawing.captureToImage().toPixelMap()
            // The off-state ink is dark against a pale track. Ignore ripples and
            // antialiasing by counting only solid-looking pixels through its middle.
            return (0 until pixels.width).count { x -> pixels[x, pixels.height / 2].luminance() < .25f }
        }

        val restingSize = thumbDiameter()
        assertTrue("The dark thumb must be visible", restingSize > 0)
        switch.performTouchInput { down(center) }
        try {
            assertEquals(restingSize, thumbDiameter())
            switch.assertIsOff()
        } finally {
            switch.performTouchInput { cancel() }
        }
        ui.runOnIdle { assertEquals(0, changes) }
    }

    @Test fun keyboardIconStateFollowsDockToggle() {
        ui.setContent {
            var expanded by remember { mutableStateOf(true) }
            MaterialTheme {
                KlyroTerminalKeyDock(expanded, 0, true,
                    onToggle = { expanded = !expanded }, onSelectPage = {}) {}
            }
        }
        val toggle = ui.onNodeWithTag("terminal-dock-toggle")
        toggle.performClick()
        ui.onNodeWithContentDescription("Expand terminal keys").assertExists()
        toggle.performClick()
        ui.onNodeWithContentDescription("Collapse terminal keys").assertExists()
    }
}
