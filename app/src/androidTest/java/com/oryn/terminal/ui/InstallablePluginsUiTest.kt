package com.oryn.terminal.ui

import android.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.oryn.terminal.LocalKlyroMotionEnabled
import com.oryn.terminal.plugins.CompanionInventory
import com.oryn.terminal.plugins.CompanionManager
import com.oryn.terminal.plugins.CompanionPackage
import com.oryn.terminal.plugins.KlyroPackageProgress
import com.oryn.terminal.plugins.KlyroPackageIndexPolicy
import com.oryn.terminal.plugins.KlyroPackageSnapshot
import com.oryn.terminal.plugins.PackageIndexStatus
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class InstallablePluginsUiTest {
    @get:Rule val ui = createComposeRule()

    @Before fun resetBefore() = resetReport()
    @After fun resetAfter() = resetReport()

    private fun resetReport() {
        InstrumentationRegistry.getInstrumentation().targetContext
            .getSharedPreferences("klyro_native_extensions", 0).edit().remove("workspace-report").commit()
    }

    @Test fun packageProgressCanBeMinimizedAndReopenedInTheCatalog() {
        try {
            KlyroPackageProgress.begin("OpenJDK 17", refresh = false)
            KlyroPackageProgress.statusLine("dlstatus:4:22.0000:Downloading")
            ui.setContent { MaterialTheme {
                CompositionLocalProvider(LocalKlyroMotionEnabled provides false) {
                    KlyroInstallablePluginsPage(KlyroWorkspaceReport("Example", 0, 0), entryPackage = "openjdk-17") {}
                }
            } }
            ui.onNodeWithText("Installing OpenJDK 17").assertIsDisplayed()
            ui.onNodeWithText("22% of package download").assertIsDisplayed()
            ui.onNodeWithText("Minimize").performClick()
            ui.onNodeWithText("Show progress").assertIsDisplayed().performClick()
            ui.onNodeWithText("Installing OpenJDK 17").assertIsDisplayed()
            ui.runOnIdle { KlyroPackageProgress.statusLine("pmstatus:dpkg-exec:0.0000:Running dpkg") }
            ui.onNodeWithText("Unpacking and installing packages…").assertIsDisplayed()
            ui.onNodeWithText("22% of package download").assertDoesNotExist()
        } finally { KlyroPackageProgress.finish() }
    }

    @Test fun offlineModuleUsesRealWorkspaceCounts() {
        ui.setContent { MaterialTheme { KlyroInstallablePluginsPage(KlyroWorkspaceReport("Example", 3, 1)) {} } }
        ui.onNodeWithTag("klyro_plugin_catalog").performScrollToNode(hasText("Workspace report"))
        ui.onNodeWithText("Open report").assertDoesNotExist()
        ui.onNodeWithText("Workspace report").performClick()
        ui.waitUntil(20_000) {
            ui.onAllNodesWithText("Enable").fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText("Enable").performClick()
        ui.waitUntil(20_000) {
            ui.onAllNodesWithText("Enabled").fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText("Workspace report").performClick()
        ui.onNodeWithText("Open report").performClick()
        ui.onNodeWithText("Example").assertIsDisplayed()
        ui.onNodeWithText("Running shells: 2").assertIsDisplayed()
        ui.onNodeWithText("Finished sessions: 1").assertIsDisplayed()
    }

    @Test fun extensionsUseClearSectionsAndExposeFaithfulInlinePreviews() = withFreshPacks { _ ->
        ui.setContent {
            MaterialTheme {
                Box(Modifier.width(360.dp)) {
                    KlyroInstallablePluginsPage(KlyroWorkspaceReport("Example", 0, 0)) {}
                }
            }
        }
        val catalog = ui.onNodeWithTag("klyro_plugin_catalog")
        catalog.performScrollToNode(hasText("Terminal themes"))
        ui.onNodeWithText("Terminal themes").assertIsDisplayed()
        val rail = scrollToThemeRail()
        val blue = ui.onNodeWithText("Blue Hour").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val campfire = ui.onNodeWithText("Campfire").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertTrue(blue.right <= campfire.left || campfire.right <= blue.left)
        assertInlineCanvas("blue-hour", "#101A2D")
        rail.performScrollToNode(hasText("Parchment"))
        assertInlineCanvas("parchment", "#FFF4DB")
        ui.onNodeWithText("Install").assertDoesNotExist()

        catalog.performScrollToNode(hasText("Keys"))
        ui.onNodeWithText("Keys").performClick()
        catalog.performScrollToNode(hasText("Key profiles"))
        ui.onNodeWithText("Key profiles").assertIsDisplayed()
        catalog.performScrollToNode(hasText("Editing keys"))
        ui.onNodeWithText("Editing keys").assertIsDisplayed()
        ui.onNodeWithText("Blue Hour").assertDoesNotExist()

        catalog.performScrollToNode(hasText("Other"))
        ui.onNodeWithText("Other").performClick()
        catalog.performScrollToNode(hasText("Other extensions"))
        ui.onNodeWithText("Other extensions").assertIsDisplayed()
        catalog.performScrollToNode(hasText("Workspace report"))
        ui.onNodeWithText("Workspace report").assertIsDisplayed()
    }

    @Test fun aiCliPackagesHaveASeparateHeadingAndReusePackageDetails() {
        ui.setContent { MaterialTheme { KlyroInstallablePluginsPage(KlyroWorkspaceReport("Example", 0, 0)) {} } }
        ui.onNodeWithText("AI CLI tools").assertDoesNotExist()
        ui.onNodeWithText("Packages").performClick()
        val catalog = ui.onNodeWithTag("klyro_plugin_catalog")
        catalog.performScrollToNode(hasText("AI CLI tools"))
        ui.onNodeWithText("AI CLI tools").assertIsDisplayed()
        catalog.performScrollToNode(hasText("Codex CLI"))
        ui.onNodeWithText("Codex CLI").performClick()
        ui.onNodeWithText("Installs in Klyro’s private Termux environment.").assertIsDisplayed()
        ui.onNodeWithText("After installing, run codex in the terminal.", substring = true).assertIsDisplayed()
        ui.onNodeWithText("Close").performClick()
        catalog.performScrollToNode(hasText("AIChat"))
        ui.onNodeWithText("AIChat").assertIsDisplayed()
        catalog.performScrollToNode(hasText("Python"))
        ui.onNodeWithText("Python").assertIsDisplayed()
    }

    @Test fun curatedCliSectionsOpenInPackagesAndNeverOfferAnUnverifiedInstall() {
        ui.setContent { MaterialTheme {
            KlyroInstallablePluginsPage(
                KlyroWorkspaceReport("Example", 0, 0),
                readPackageSnapshot = {
                    KlyroPackageSnapshot(PackageIndexStatus.OFFLINE_NO_INDEX, emptyMap(), true)
                }
            ) {}
        } }
        ui.onNodeWithText("Packages").performClick()
        val catalog = ui.onNodeWithTag("klyro_plugin_catalog")
        val section = "cli-section-NAVIGATE"
        catalog.performScrollToNode(hasTestTag(section))
        ui.onNodeWithText("fzf", substring = false).assertDoesNotExist()
        ui.onNodeWithTag(section).performClick()
        catalog.performScrollToNode(hasText("fzf", substring = false))
        ui.onNodeWithText("fzf", substring = false).performClick()
        ui.onNodeWithText("Installs in Klyro’s private Termux environment.").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Install", substring = false).assertDoesNotExist()
        ui.onNodeWithText("Close", substring = false).performClick()
        catalog.performScrollToNode(hasTestTag(section))
        ui.onNodeWithTag(section).performClick()
        ui.onNodeWithText("fzf", substring = false).assertDoesNotExist()
    }

    @Test fun curatedCliSearchFindsTheBinaryNameAndRetainsTheVerifiedInstallGate() {
        val sqlite = KlyroPackageIndexPolicy.indexedCandidate(
            "sqlite", "Candidate: 3.54.1-2",
            "sqlite | 3.54.1-2 | https://packages-cf.termux.dev/apt/termux-main stable/main aarch64 Packages"
        )
        ui.setContent { MaterialTheme {
            KlyroInstallablePluginsPage(
                KlyroWorkspaceReport("Example", 0, 0),
                readPackageSnapshot = {
                    KlyroPackageSnapshot(PackageIndexStatus.CURRENT, emptyMap(), true)
                },
                readPackageCandidate = { _, id -> sqlite.takeIf { id == "sqlite" } }
            ) {}
        } }
        ui.onNodeWithText("Packages").performClick()
        val catalog = ui.onNodeWithTag("klyro_plugin_catalog")
        catalog.performScrollToNode(hasTestTag("plugin-catalog-search"))
        ui.onNodeWithTag("plugin-catalog-search").performTextReplacement("sqlite3 database")
        catalog.performScrollToNode(hasText("SQLite", substring = false))
        ui.onNodeWithText("SQLite", substring = false).performClick()
        ui.waitUntil(10_000) {
            ui.onAllNodesWithText("Install", substring = false).fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText("Install", substring = false).assertIsEnabled()
        ui.onNodeWithText("Installs in Klyro’s private Termux environment.").performScrollTo().assertIsDisplayed()
    }

    @Test fun figCraftMcpIsAnOfflineGuideNotAnInstalledPackage() {
        var opened: String? = null
        val docs = object : UriHandler {
            override fun openUri(uri: String) { opened = uri }
        }
        ui.setContent { MaterialTheme {
            CompositionLocalProvider(LocalUriHandler provides docs) {
                KlyroInstallablePluginsPage(
                    KlyroWorkspaceReport("Example", 0, 0),
                    readPackageSnapshot = {
                        KlyroPackageSnapshot(PackageIndexStatus.OFFLINE_NO_INDEX, emptyMap(), true)
                    }
                ) {}
            }
        } }
        ui.onNodeWithText("Packages").performClick()
        val catalog = ui.onNodeWithTag("klyro_plugin_catalog")
        catalog.performScrollToNode(hasTestTag("plugin-catalog-search"))
        ui.onNodeWithTag("plugin-catalog-search").performTextReplacement("mcp figcraft")
        catalog.performScrollToNode(hasText("MCP servers"))
        catalog.performScrollToNode(hasText("FigCraft MCP", substring = false))
        ui.onNodeWithText("FigCraft MCP", substring = false).performClick()
        ui.onNodeWithText("Kivii does not install or start this server on Android.", substring = true)
            .performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("codex mcp add figcraft -- figcraft-cli mcp").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Copy command").performScrollTo().assertIsEnabled().performClick()
        ui.onNodeWithText("Command copied.").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Official docs").performScrollTo().performClick()
        ui.runOnIdle {
            org.junit.Assert.assertEquals("https://craft.wiki/apps/connect-ai/codex-chatgpt/", opened)
        }
        ui.onNodeWithText("Install", substring = false).assertDoesNotExist()
        ui.onNodeWithText("Close", substring = false).performScrollTo().performClick()
        catalog.performScrollToNode(hasTestTag("plugin-catalog-installed"))
        ui.onNodeWithTag("plugin-catalog-installed").performClick()
        ui.onNodeWithText("FigCraft MCP", substring = false).assertDoesNotExist()
    }

    @Test fun aiGuidesAndProvidersNeverOfferAFalseInstall() {
        ui.setContent { MaterialTheme { KlyroInstallablePluginsPage(KlyroWorkspaceReport("Example", 0, 0)) {} } }
        ui.onNodeWithText("Packages").performClick()
        val catalog = ui.onNodeWithTag("klyro_plugin_catalog")
        catalog.performScrollToNode(hasText("Antigravity CLI"))
        ui.onNodeWithText("Antigravity CLI").performClick()
        ui.onNodeWithText("Official docs").assertIsDisplayed()
        ui.onNodeWithText("Install").assertDoesNotExist()
        ui.onNodeWithText("Close").performClick()
        catalog.performScrollToNode(hasText("OpenRouter"))
        ui.onNodeWithText("OpenRouter").performClick()
        ui.onNodeWithText("Official docs").assertIsDisplayed()
        ui.onNodeWithText("Install").assertDoesNotExist()
        ui.onNodeWithText("View AIChat").performClick()
        ui.onNodeWithText("Installs in Klyro’s private Termux environment.").assertIsDisplayed()
    }

    @Test fun installedAndSearchFiltersKeepOnlyMatchingThemePreviews() = withFreshPacks { prefs ->
        prefs.edit().putString("installed", "blue-hour,navigation").commit()
        ui.setContent { MaterialTheme { KlyroInstallablePluginsPage(KlyroWorkspaceReport("Example", 0, 0)) {} } }
        ui.onNodeWithTag("plugin-catalog-installed").performClick()
        val catalog = ui.onNodeWithTag("klyro_plugin_catalog")
        catalog.performScrollToNode(hasText("Find extensions"))
        ui.onNodeWithTag("plugin-catalog-search").performTextReplacement("blue")
        scrollToThemeRail().performScrollToNode(hasText("Blue Hour"))
        assertInlineCanvas("blue-hour", "#101A2D")
        ui.onNodeWithText("Key profiles").assertDoesNotExist()
        ui.onNodeWithText("Campfire").assertDoesNotExist()
    }

    @Test fun clearFiltersRecoversInstalledThemesWithoutLeavingInstalled() = withFreshPacks { prefs ->
        prefs.edit().putString("installed", "blue-hour").commit()
        ui.setContent { MaterialTheme { KlyroInstallablePluginsPage(KlyroWorkspaceReport("Example", 0, 0)) {} } }
        ui.onNodeWithTag("plugin-catalog-installed").performClick()
        val catalog = ui.onNodeWithTag("klyro_plugin_catalog")
        catalog.performScrollToNode(hasText("Keys"))
        ui.onNodeWithText("Keys").performClick()
        catalog.performScrollToNode(hasText("Clear filters"))
        ui.onNodeWithText("Clear filters").assertIsDisplayed().performClick()
        scrollToThemeRail().performScrollToNode(hasText("Blue Hour"))
        assertInlineCanvas("blue-hour", "#101A2D")
        ui.onNodeWithText("Campfire").assertDoesNotExist()
    }

    @Test fun failedPackageReadCanBeRetriedLocallyWithoutOfferingIndexRefresh() {
        val reads = java.util.concurrent.atomic.AtomicInteger()
        ui.setContent {
            MaterialTheme {
                KlyroInstallablePluginsPage(
                    KlyroWorkspaceReport("Example", 0, 0),
                    readPackageSnapshot = {
                        if (reads.incrementAndGet() == 1) throw java.io.IOException("Test fixture")
                        com.oryn.terminal.plugins.KlyroPackageSnapshot(
                            com.oryn.terminal.plugins.PackageIndexStatus.OFFLINE_INDEX, emptyMap(), true
                        )
                    }
                ) {}
            }
        }
        ui.onNodeWithText("Packages").performClick()
        ui.waitUntil(5_000) { ui.onAllNodesWithText("Check again").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Refresh index").assertDoesNotExist()
        ui.onNodeWithText("Check again").assertIsDisplayed().performClick()
        ui.waitUntil(5_000) {
            ui.onAllNodesWithText("Offline. Search the local package index.").fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText("Check again").assertDoesNotExist()
        ui.onNodeWithText("Refresh index").assertDoesNotExist()
        org.junit.Assert.assertEquals(2, reads.get())
    }

    @Test fun updatingInstalledPackagesRequiresAnExplicitTap() {
        val writes = java.util.concurrent.atomic.AtomicInteger()
        ui.setContent { MaterialTheme {
            KlyroInstallablePluginsPage(
                KlyroWorkspaceReport("Example", 0, 0),
                readPackageSnapshot = {
                    com.oryn.terminal.plugins.KlyroPackageSnapshot(
                        com.oryn.terminal.plugins.PackageIndexStatus.CURRENT, mapOf("git" to "1.0"), true
                    )
                },
                updateInstalledPackages = { writes.incrementAndGet(); 1 }
            ) {}
        } }
        ui.onNodeWithText("Packages").performClick()
        ui.onNodeWithTag("plugin-update-all-installed").assertDoesNotExist()
        ui.onNodeWithTag("plugin-catalog-installed").performClick()
        ui.waitUntil(5_000) {
            ui.onAllNodesWithText("Update all").fetchSemanticsNodes().isNotEmpty()
        }
        org.junit.Assert.assertEquals(0, writes.get())
        ui.onNodeWithTag("plugin-update-all-installed").assertIsDisplayed().performClick()
        ui.waitUntil(5_000) { writes.get() == 1 }
        ui.onNodeWithTag("klyro_plugin_catalog").performScrollToNode(hasText("1 package updated."))
        ui.onNodeWithText("1 package updated.").assertIsDisplayed()
    }

    @Test fun installedToolsAreGroupedByManagerWithoutChangingAnything() {
        val reads = java.util.concurrent.atomic.AtomicInteger()
        ui.setContent { MaterialTheme {
            KlyroInstallablePluginsPage(
                KlyroWorkspaceReport("Example", 0, 0),
                readPackageSnapshot = {
                    com.oryn.terminal.plugins.KlyroPackageSnapshot(
                        com.oryn.terminal.plugins.PackageIndexStatus.CURRENT, mapOf("git" to "1.0"), true
                    )
                },
                readCompanionInventory = {
                    reads.incrementAndGet()
                    listOf(
                        CompanionInventory(CompanionManager.NPM, listOf(CompanionPackage("prettier", "3.5.0"))),
                        CompanionInventory(CompanionManager.PIP, listOf(CompanionPackage("rich", "14.1.0")))
                    )
                }
            ) {}
        } }
        ui.onNodeWithText("Packages").performClick()
        org.junit.Assert.assertEquals(0, reads.get())
        ui.onNodeWithTag("plugin-catalog-installed").performClick()
        val catalog = ui.onNodeWithTag("klyro_plugin_catalog")
        // The IO callback can finish before Compose applies its result. Wait for the
        // actual section, which may be below the current lazy-list viewport.
        ui.waitUntil(timeoutMillis = 10_000) {
            try {
                catalog.performScrollToNode(hasText("npm · Global packages"))
                true
            } catch (_: AssertionError) {
                false
            }
        }
        org.junit.Assert.assertEquals(1, reads.get())
        ui.onNodeWithText("npm · Global packages").assertIsDisplayed()
        catalog.performScrollToNode(hasText("prettier"))
        ui.onNodeWithText("prettier").assertIsDisplayed()
        catalog.performScrollToNode(hasText("pip · Default Python"))
        ui.onNodeWithText("pip · Default Python").assertIsDisplayed()
        catalog.performScrollToNode(hasText("rich"))
        ui.onNodeWithText("rich").assertIsDisplayed()
        catalog.performScrollToNode(hasText("APT packages"))
        ui.onNodeWithText("APT packages").assertIsDisplayed()
    }

    private fun scrollToThemeRail(): androidx.compose.ui.test.SemanticsNodeInteraction {
        ui.onNodeWithTag("klyro_plugin_catalog").performScrollToNode(hasTestTag("terminal-theme-carousel"))
        return ui.onNodeWithTag("terminal-theme-carousel").assertIsDisplayed()
    }

    private fun assertInlineCanvas(id: String, background: String) {
        val preview = ui.onNodeWithTag("terminal-theme-inline-$id", useUnmergedTree = true)
        val pixels = preview.assertIsDisplayed().captureToImage().toPixelMap()
        org.junit.Assert.assertEquals(Color.parseColor(background), pixels[pixels.width * 3 / 4, pixels.height / 2].toArgb())
    }

    @Test fun catalogOnlyInstallsWhileTerminalAppearanceAppliesAndRestores() = withFreshPacks { prefs ->
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val appTheme = context.getSharedPreferences("klyro_ui_theme", 0).all
        val showCatalog = mutableStateOf(true)
        ui.setContent {
            MaterialTheme {
                if (showCatalog.value) KlyroInstallablePluginsPage(KlyroWorkspaceReport("Example", 1, 0)) {}
                else KlyroTerminalThemeSettings()
            }
        }
        scrollToThemeRail().performScrollToNode(hasText("Blue Hour"))
        ui.onNodeWithText("Blue Hour").performClick()
        ui.onNodeWithText("Install").performClick()
        ui.waitUntil(10_000) { prefs.getString("installed", "")?.contains("blue-hour") == true }
        org.junit.Assert.assertNull(prefs.getString("theme", null))
        ui.onNodeWithText("Blue Hour").performClick()
        ui.onNodeWithText("Apply").assertDoesNotExist()
        ui.onNodeWithText("Restore previous").assertDoesNotExist()
        ui.onNodeWithText("Close").performClick()

        ui.runOnIdle { showCatalog.value = false }
        ui.onNodeWithTag("terminal-theme-picker").performClick()
        ui.onNodeWithTag("terminal-theme-default").assertIsSelected()
        ui.onNodeWithTag("terminal-theme-choice-campfire").assertDoesNotExist()
        ui.onNodeWithTag("terminal-theme-choice-blue-hour").performClick()
        ui.waitUntil(10_000) { prefs.getString("theme", null) == "blue-hour" }
        ui.onNodeWithTag("terminal-theme-picker").performClick()
        ui.onNodeWithTag("terminal-theme-choice-blue-hour").assertIsSelected()
        ui.onNodeWithTag("terminal-theme-default").performClick()
        ui.waitUntil(10_000) { prefs.getString("theme", null) == null }
        org.junit.Assert.assertEquals(appTheme, context.getSharedPreferences("klyro_ui_theme", 0).all)
    }

    @Test fun settingsOnlyShowsInstalledThemesAndAnInformationalPluginsHint() = withFreshPacks { prefs ->
        ui.setContent { MaterialTheme { KlyroTerminalThemeSettings() } }
        ui.onNodeWithTag("terminal-theme-browse").assertDoesNotExist()
        ui.onNodeWithText("Browse terminal themes").assertDoesNotExist()
        ui.onNodeWithTag("terminal-theme-picker").performClick()
        ui.onNodeWithTag("klyro-modal-sheet").assertExists()
        ui.onNodeWithTag("terminal-theme-default").assertIsSelected()
        ui.onNodeWithTag("terminal-theme-choice-blue-hour").assertDoesNotExist()
        ui.onNodeWithText("No additional themes installed. Find them in Plugins → Extensions → Themes.")
            .assertIsDisplayed()
            .assertHasNoClickAction()
        ui.onNodeWithText("Install").assertDoesNotExist()
        org.junit.Assert.assertNull(prefs.getString("installed", null))
    }

    private fun withFreshPacks(test: (android.content.SharedPreferences) -> Unit) {
        val prefs = InstrumentationRegistry.getInstrumentation().targetContext
            .getSharedPreferences("klyro_terminal_packs", 0)
        val keys = listOf("installed", "theme", "keys", "theme_history", "keys_history")
        val backup = keys.associateWith { prefs.getString(it, null) }
        prefs.edit().apply { keys.forEach { remove(it) } }.commit()
        try {
            test(prefs)
        } finally {
            prefs.edit().apply { backup.forEach { (key, value) -> putString(key, value) } }.commit()
        }
    }
}
