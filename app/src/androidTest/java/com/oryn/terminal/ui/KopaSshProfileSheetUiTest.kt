package com.oryn.terminal.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.oryn.terminal.ssh.KopaSshProfile
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class KopaSshProfileSheetUiTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()
    private val preferences get() =
        ui.activity.getSharedPreferences("kopa_ssh_profiles", Context.MODE_PRIVATE)

    @After fun reset() { preferences.edit().clear().commit() }

    @Test fun savingAProfileNeverConnectsAndTheExplicitActionUsesTheSelectedHost() {
        reset()
        val requests = mutableListOf<KopaSshProfile>()
        ui.setContent {
            MaterialTheme {
                KopaSshProfileSheet(launching = false, onDismiss = {}, onConnect = { requests.add(it) })
            }
        }
        // Semantics interactions only; this deliberately injects a fake launcher, not a server.
        ui.onNodeWithTag("ssh-add-profile").performClick()
        ui.onNodeWithTag("ssh-profile-name").performScrollTo().performTextReplacement("Build box")
        ui.onNodeWithTag("ssh-profile-host").performScrollTo().performTextReplacement("build.example")
        ui.onNodeWithTag("ssh-profile-user").performScrollTo().performTextReplacement("janice")
        ui.onNodeWithTag("ssh-profile-port").performScrollTo().performTextReplacement("2200")
        ui.onNodeWithTag("ssh-save").performScrollTo().performClick()
        ui.onNodeWithText("janice@build.example · port 2200").assertIsDisplayed()
        ui.runOnIdle {
            assertTrue(requests.isEmpty())
            assertTrue(preferences.getString("profiles", "").orEmpty().contains("build.example"))
        }
        ui.onNodeWithTag("ssh-connect").performClick()
        ui.runOnIdle {
            val request = requests.single()
            assertEquals("Build box", request.name)
            assertEquals("build.example", request.host)
            assertEquals(2200, request.port)
        }
    }
}
