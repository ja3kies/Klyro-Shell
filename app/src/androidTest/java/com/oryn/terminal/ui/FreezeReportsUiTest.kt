package com.oryn.terminal.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.oryn.terminal.diagnostics.FreezeRecorder
import org.junit.*
import org.junit.Assert.*

/** Only own report IDs are created/deleted. Never clears a user's report history. */
class FreezeReportsUiTest {
    @get:Rule val ui = createComposeRule()
    private lateinit var id: String
    private lateinit var store: com.oryn.terminal.diagnostics.FreezeReportStore
    private lateinit var directory: java.io.File
    @Before fun seed() {
        directory = java.nio.file.Files.createTempDirectory(
            InstrumentationRegistry.getInstrumentation().targetContext.cacheDir.toPath(), "freeze-ui-test-").toFile()
        store = com.oryn.terminal.diagnostics.FreezeReportStore(directory)
        id = "${System.currentTimeMillis()}-uitest-${System.nanoTime()}"
        store.write(id, "state=UI_RECOVERED duration_ms=6500")
        ui.setContent {
            MaterialTheme {
                // In the app, reports are a subsection of a scrollable settings surface.
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    FreezeReportsPane(storeProvider = { store })
                }
            }
        }
        ui.waitUntil(5000) { ui.onAllNodesWithTag("freeze-report-$id").fetchSemanticsNodes().isNotEmpty() }
    }
    @After fun removeOwnReport() { directory.walkBottomUp().forEach { it.delete() } }
    @Test fun reportDetailsOpenFromCardAndCloseWithoutDeleting() {
        val details = ui.onNodeWithTag("freeze-details-$id")
        // FreezeReportStore writes the format header before the diagnostic body.
        val body = "KLYRO_FREEZE_V1\nstate=UI_RECOVERED duration_ms=6500"
        details.performScrollTo().assertIsDisplayed().assertHasClickAction().performClick()
        ui.waitUntil(5_000) {
            ui.onAllNodesWithText(body, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText(body, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        details.performScrollTo().assertIsDisplayed().performClick()
        ui.onNodeWithText(body, useUnmergedTree = true).assertDoesNotExist()
        assertTrue(store.list().contains(id))
    }
    @Test fun cancelDeletionPreservesReport() {
        ui.onNodeWithTag("freeze-details-$id").performScrollTo().performClick()
        ui.onNodeWithText("Delete report").performClick()
        ui.onNodeWithText("Keep report").performClick()
        assertTrue(store.list().contains(id))
    }
    @Test fun confirmDeletionRemovesOnlySelectedReport() {
        ui.onNodeWithTag("freeze-details-$id").performScrollTo().performClick()
        ui.onNodeWithText("Delete report").performClick()
        ui.onNode(hasText("Delete report") and hasAnyAncestor(isDialog())).performClick()
        ui.waitUntil(5000) { !store.list().contains(id) }
        assertFalse(store.list().contains(id))
    }
}
