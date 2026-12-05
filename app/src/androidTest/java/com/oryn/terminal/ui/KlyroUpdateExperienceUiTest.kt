package com.oryn.terminal.ui

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import com.oryn.terminal.LocalKlyroMotionEnabled
import com.oryn.terminal.R
import com.oryn.terminal.updates.KlyroUpdateCandidate
import com.oryn.terminal.updates.KlyroVersion
import com.oryn.terminal.updates.UpdateChannel
import com.oryn.terminal.updates.UpdateLookup
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class KlyroUpdateExperienceUiTest {
    @get:Rule val compose = createComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(id: Int) = context.getString(id)

    private val build = KlyroUpdateCandidate(
        channel = UpdateChannel.PREVIEW, version = KlyroVersion(20, "0.5.0-dev.20"),
        notes = "- feat: restore the scroll bar — Drag to older output.",
        downloadUrl = "https://github.com/ja3kies/Klyro-Shell/releases/download/preview-latest/klyro-shell.apk",
        expectedDigest = "sha256:" + "a".repeat(64), isArchive = false, artifactSize = 10_000,
        notesScope = "sincePrevious"
    )

    @Test fun releaseNotesAreVisibleBeforeASingleDownloadActionAndHistoryStaysInThePage() {
        val history = mutableStateOf(false)
        var requests = 0
        compose.setContent {
            CompositionLocalProvider(LocalKlyroMotionEnabled provides false) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    KlyroUpdateCenter("0.4.0", UpdateChannel.PREVIEW, UpdateLookup.Available(build),
                        checking = false, downloading = false, verifying = false, installing = false,
                        progress = null, lastChecked = null, downloaded = false, error = null,
                        installMessage = null, stale = false, onChannel = {}, onRefresh = {},
                        onCancel = {}, onAction = { requests++ }, showingHistory = history.value,
                        onHistory = { history.value = true }, releaseHistory = listOf(build.releaseInfo()))
                }
            }
        }
        compose.onNodeWithText(context.getString(R.string.updates_installed_build, "0.4.0"))
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.updates_whats_new, build.version.name))
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Restore the scroll bar").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Drag to older output.").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText(text(R.string.updates_download)).assertCountEquals(1)
        compose.onNodeWithText(text(R.string.updates_download)).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, requests) }
        compose.onNodeWithText(text(R.string.updates_history)).performScrollTo().performClick()
        compose.onNodeWithTag("klyro-update-history").assertExists()
        compose.onAllNodesWithText(text(R.string.updates_download)).assertCountEquals(0)
        compose.onNodeWithText(build.version.name).performScrollTo().performClick()
        compose.onNodeWithText("Restore the scroll bar").performScrollTo().assertIsDisplayed()
    }

    @Test fun partialPreviewRequiresAnotherCheckAndBusyDownloadHasOnlyCancel() {
        val checking = mutableStateOf(false)
        val downloading = mutableStateOf(false)
        val result = mutableStateOf<UpdateLookup>(UpdateLookup.Available(build.copy(partialCheck = true)))
        var refreshes = 0
        var cancellations = 0
        compose.setContent {
            CompositionLocalProvider(LocalKlyroMotionEnabled provides false) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    KlyroUpdateCenter("0.4.0", UpdateChannel.PREVIEW, result.value,
                        checking = checking.value, downloading = downloading.value, verifying = false, installing = false,
                        progress = if (downloading.value) .25f else null, lastChecked = null,
                        downloaded = false, error = null, installMessage = null, stale = false, onChannel = {},
                        onRefresh = { refreshes++ }, onCancel = { cancellations++ }, onAction = {})
                }
            }
        }
        compose.onAllNodesWithText(text(R.string.updates_download)).assertCountEquals(0)
        compose.onNodeWithText(text(R.string.updates_retry)).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, refreshes); downloading.value = true }
        compose.onAllNodesWithText(text(R.string.updates_retry)).assertCountEquals(0)
        compose.onNodeWithText(text(R.string.updates_cancel)).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, cancellations) }
    }
    @Test fun installedNotesRenderInBothThemesAndCanBeDismissed() {
        val theme = mutableStateOf(false)
        val visible = mutableStateOf(true)
        val release = build.releaseInfo().copy(notes = """
            - feat: restore the scroll bar — Drag to older output.
            - fix: open linked workspaces — Return to the right folder.
            - perf: shorten startup — Launch Bash without waiting for diagnostics.
        """.trimIndent())
        compose.setContent {
            CompositionLocalProvider(
                LocalKlyroMotionEnabled provides false,
                LocalKlyroColors provides KlyroColors.create(theme.value, "lime")
            ) {
                if (visible.value) KlyroInstalledUpdateSheet(release, onHistory = {}, onDismiss = { visible.value = false })
            }
        }
        compose.onNodeWithText(context.getString(R.string.updates_whats_new, release.name)).assertIsDisplayed()
        for (dark in listOf(false, true)) {
            compose.runOnIdle { theme.value = dark }
            compose.waitForIdle()
            val name = if (dark) "dark" else "light"
            compose.onNodeWithText(context.getString(R.string.updates_whats_new, release.name))
                .assertIsDisplayed()
            // The modal owns a separate Android window. PixelCopy on the activity's node
            // can return the scrim and the sheet edge instead of the visible content.
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            automation.waitForIdle(500, 5_000)
            val image = checkNotNull(automation.takeScreenshot())
            try {
                context.openFileOutput("update-notes-$name.png", android.content.Context.MODE_PRIVATE).use {
                    check(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally {
                image.recycle()
            }
        }
        compose.onNodeWithText(text(R.string.updates_post_done)).performClick()
        compose.onNodeWithTag("klyro-installed-update-notes").assertDoesNotExist()
    }

}
