package com.oryn.terminal.ui

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.oryn.terminal.R
import com.oryn.terminal.session.SessionRecoveryStore
import com.oryn.terminal.workspace.KlyroWorkspaceCatalog
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class KopaSavedOutputUiTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()
    private val roots = mutableListOf<java.io.File>()
    private val id = "8d00bd13-7452-43fa-b4d6-0d7b4af1aa92"
    private val name = "Test project"
    private val excerpt = "Visible output from the previous process"

    private fun savedReader(): SessionRecoveryStore {
        val root = Files.createTempDirectory(ui.activity.noBackupFilesDir.toPath(), "kopa-recovery-ui-").toFile()
        roots.add(root)
        assertTrue(SessionRecoveryStore(root).save(id, name, excerpt, false))
        return SessionRecoveryStore(root)
    }

    @After fun deleteFixtures() { roots.forEach { it.deleteRecursively() } }
    private fun label(id: Int) = ui.activity.getString(id)

    private fun openExcerpt() {
        val title = label(R.string.session_recovery_view)
        ui.waitUntil(5_000) { ui.onAllNodesWithText(title).fetchSemanticsNodes().size == 1 }
        ui.onNodeWithText(title).performClick()
        ui.waitUntil(5_000) { ui.onAllNodesWithText(excerpt).fetchSemanticsNodes().size == 1 }
    }

    @Test fun excerptOpensReadOnlyAndNewShellRequiresAnExplicitTap() {
        val reader = savedReader()
        val ready = mutableStateOf(false)
        val requests = mutableListOf<Pair<String, String>>()
        ui.setContent {
            MaterialTheme {
                KlyroSavedTerminalOutput(listOf(KlyroWorkspaceCatalog.Entry(id, name)),
                    canReopen = ready.value, privateStore = reader,
                    onOpenNewShell = { workspaceId, workspaceName -> requests.add(workspaceId to workspaceName) })
            }
        }
        openExcerpt()
        ui.onNodeWithText(excerpt).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(label(R.string.session_recovery_readonly)).assertExists()
        val open = ui.onNodeWithText(label(R.string.session_recovery_reopen))
        open.performScrollTo().assertIsNotEnabled()
        ui.runOnIdle { assertTrue(requests.isEmpty()); ready.value = true }
        open.performScrollTo().performClick()
        ui.runOnIdle { assertEquals(listOf(id to name), requests) }
        assertNotNull(reader.load())
    }

    @Test fun changedWorkspaceNeverOffersToLaunchAnotherWorkspace() {
        val reader = savedReader()
        val requests = mutableListOf<String>()
        ui.setContent {
            MaterialTheme {
                KlyroSavedTerminalOutput(listOf(KlyroWorkspaceCatalog.Entry(id, "Renamed")),
                    canReopen = true, privateStore = reader,
                    onOpenNewShell = { workspaceId, _ -> requests.add(workspaceId) })
            }
        }
        openExcerpt()
        ui.onNodeWithText(label(R.string.session_recovery_workspace_missing)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(label(R.string.session_recovery_reopen)).assertDoesNotExist()
        ui.runOnIdle { assertTrue(requests.isEmpty()) }
        assertNotNull(reader.load())
    }
}
