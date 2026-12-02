package com.oryn.terminal.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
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
