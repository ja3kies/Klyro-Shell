package com.oryn.terminal.ui

import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.ActivityOptionsCompat
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.oryn.terminal.plugins.KlyroDevToolArgumentKind
import com.oryn.terminal.plugins.KlyroDevToolEntry
import com.oryn.terminal.plugins.KlyroDevToolExecution
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** A cancelled confirmation must not consume an argument the user typed. */
class KlyroDevToolsArgumentUiTest {
    @get:Rule val ui = createComposeRule()

    private val entry = KlyroDevToolEntry(
        id = "custom-tool",
        label = "Custom command",
        template = "custom-tool",
        description = "A state-changing command with one argument",
        category = "Custom",
        requiresArgument = true,
        argumentHint = "Value",
        argumentKind = KlyroDevToolArgumentKind.TEXT,
        stateChanging = true,
        execution = KlyroDevToolExecution.CONFIRM_RUN
    )

    @Test fun cancellingConfirmationKeepsTheTypedArgument() {
        ui.setContent {
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "lime")) {
                MaterialTheme {
                    KlyroDevToolsSection(
                        devToolEntries = listOf(entry),
                        availableIds = setOf(entry.id),
                        onInsertCommand = { _, _ -> true },
                        onRunCommand = { _, _ -> true }
                    )
                }
            }
        }

        ui.onNodeWithTag("devtool-entry-custom-tool").performClick()
        ui.onNodeWithTag("devtool-argument-input").performTextInput("release build")
        ui.onNodeWithText("Continue").performClick()
        ui.onNodeWithTag("devtool-confirm-cancel").performClick()

        // The picker stays open with the argument intact, so the user can
        // review or retry without retyping it.
        ui.onNodeWithTag("devtool-argument-input").assertTextContains("release build")
    }

    @Test fun emptyReadFailureShowsOneWorkingRetryAction() {
        var retries = 0
        ui.setContent {
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "lime")) {
                MaterialTheme {
                    KlyroDevToolsSection(
                        devToolEntries = listOf(entry),
                        availableIds = emptySet(),
                        availableOnly = true,
                        readFailed = true,
                        onRetry = { retries++ },
                        onInsertCommand = { _, _ -> true }
                    )
                }
            }
        }

        ui.onAllNodesWithText("Retry", useUnmergedTree = true).assertCountEquals(1)
        ui.onNodeWithText("Retry").performClick()
        ui.runOnIdle { assertEquals(1, retries) }
    }

    @Test fun categoriesFavoritesAndInsertReachIndependentActions() {
        val plain = entry.copy(id = "plain", label = "Inspect status", category = "Inspect",
            template = "pwd", requiresArgument = false, argumentHint = "",
            argumentKind = KlyroDevToolArgumentKind.NONE, stateChanging = false,
            execution = KlyroDevToolExecution.INSERT_ONLY)
        val entries = mutableStateOf(listOf(plain, entry))
        val events = mutableListOf<String>()
        ui.setContent {
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "lime")) {
                MaterialTheme {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        KlyroDevToolsSection(
                            devToolEntries = entries.value, availableIds = setOf(plain.id),
                            workspaceId = "sample", workspaceName = "Sample",
                            onToggleFavorite = { _, scope -> events.add(scope.name) },
                            onInsertCommand = { selected, _ -> events.add("insert:${selected.id}") },
                            onUnavailableFeedback = { events.add("unavailable:${it.id}") }
                        )
                    }
                }
            }
        }
        ui.onNodeWithText("Custom", substring = false).performScrollTo().performClick()
        ui.onNodeWithTag("devtool-entry-custom-tool").performScrollTo().performClick()
        ui.onNodeWithText("All", substring = false).performScrollTo().performClick()
        ui.onNodeWithContentDescription("Favorite Inspect status globally").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Favorite Inspect status in Sample").performScrollTo().performClick()
        ui.onNodeWithTag("devtool-entry-plain").performScrollTo().performClick()
        ui.onNodeWithText("Custom", substring = false).performScrollTo().performClick()
        ui.runOnIdle { entries.value = listOf(plain) }
        ui.onNodeWithTag("devtool-entry-plain").performScrollTo().performClick()
        ui.runOnIdle {
            assertEquals(listOf("unavailable:custom-tool", "GLOBAL", "WORKSPACE", "insert:plain", "insert:plain"), events)
        }
    }

    @Test fun onlyAConfirmedAvailableCommandRuns() {
        val available = mutableStateOf(setOf(entry.id))
        val runs = mutableListOf<String?>()
        ui.setContent {
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "lime")) {
                MaterialTheme {
                    KlyroDevToolsSection(listOf(entry), available.value,
                        onInsertCommand = { _, _ -> false },
                        onRunCommand = { _, value -> runs.add(value) })
                }
            }
        }
        ui.onNodeWithTag("devtool-entry-custom-tool").performClick()
        ui.onNodeWithText("Continue").assertIsNotEnabled()
        ui.onNodeWithTag("devtool-argument-input").performTextInput("reviewed value")
        ui.onNodeWithText("Continue").performClick()
        ui.runOnIdle { available.value = emptySet(); assertEquals(emptyList<String>(), runs) }
        ui.onNodeWithText("Run command").assertIsNotEnabled()
        ui.onNodeWithTag("devtool-confirm-cancel").performClick()
        ui.runOnIdle { available.value = setOf(entry.id) }
        ui.onNodeWithText("Continue").performClick()
        ui.onNodeWithText("Run command").performClick()
        ui.runOnIdle { assertEquals(listOf("reviewed value"), runs) }
    }

    @Test fun importAndExportLaunchTheRightPickerAndIgnoreCancellation() {
        val launches = mutableListOf<String>()
        val callbacks = mutableListOf<String>()
        val uri = Uri.parse("content://example.invalid/manifest.json")
        var cancel = false
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>,
                    input: I, options: ActivityOptionsCompat?) {
                    launches += when (contract) {
                        is ActivityResultContracts.OpenDocument -> "open"
                        is ActivityResultContracts.CreateDocument -> "create:$input"
                        else -> error("Unexpected document picker")
                    }
                    dispatchResult(requestCode, if (cancel) null else uri)
                }
            }
        }
        ui.setContent {
            CompositionLocalProvider(
                LocalKlyroColors provides KlyroColors.create(false, "lime"),
                LocalActivityResultRegistryOwner provides owner
            ) {
                MaterialTheme {
                    KlyroDevToolsSection(emptyList(), emptySet(), onInsertCommand = { _, _ -> false },
                        onImportManifest = { callbacks += "import:$it" },
                        onExportManifest = { callbacks += "export:$it" })
                }
            }
        }
        ui.onNodeWithText("Import").performClick()
        ui.onNodeWithText("Export").performClick()
        ui.runOnIdle { cancel = true }
        ui.onNodeWithText("Import").performClick()
        ui.runOnIdle {
            assertEquals(listOf("open", "create:klyro-devtools.json", "open"), launches)
            assertEquals(listOf("import:$uri", "export:$uri"), callbacks)
        }
    }

    @Test fun emptyFilterResetAndArgumentCancelDoNotRunCommands() {
        val filtered = mutableStateOf(true)
        ui.setContent {
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, "lime")) {
                MaterialTheme {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        KlyroDevToolsSection(
                            if (filtered.value) emptyList() else listOf(entry), setOf(entry.id),
                            onInsertCommand = { _, _ -> error("Unexpected insert") },
                            onRunCommand = { _, _ -> error("Unexpected execution") },
                            onClearFilters = { filtered.value = false }
                        )
                    }
                }
            }
        }
        ui.onNodeWithText("Clear filters").performScrollTo().performClick()
        ui.onNodeWithTag("devtool-entry-custom-tool").performScrollTo().performClick()
        ui.onNodeWithTag("devtool-argument-input").performScrollTo().performTextInput("discarded")
        ui.onNodeWithText("Cancel").performScrollTo().performClick()
        ui.onNodeWithTag("devtool-argument-input").assertDoesNotExist()
    }
}
