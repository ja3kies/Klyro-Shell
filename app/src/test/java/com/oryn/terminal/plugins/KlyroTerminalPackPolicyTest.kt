package com.oryn.terminal.plugins

import org.junit.Assert.*
import org.junit.Test

class KlyroTerminalPackPolicyTest {
    @Test fun installationDoesNotApplyAndUninstalledPacksCannotBeApplied() {
        val empty = KlyroTerminalPackState()
        assertEquals(empty, empty.apply("campfire"))
        val installed = empty.install("campfire")
        assertTrue("campfire" in installed.installed)
        assertNull(installed.theme)
        assertEquals("campfire", installed.apply("campfire").theme)
    }

    @Test fun themeAndKeysRestoreIndependentlyAndDoNotLoseTheirDefault() {
        val equipped = KlyroTerminalPackState().install("campfire").install("blue-hour").install("navigation")
            .apply("campfire").apply("navigation").apply("blue-hour")
        assertEquals("blue-hour", equipped.theme)
        assertEquals(1, equipped.restore(TerminalPackKind.THEME).themeHistory.size)
        val restored = equipped.restore(TerminalPackKind.THEME)
        assertEquals("campfire", restored.theme)
        assertEquals("navigation", restored.keys)
        assertNull(restored.restore(TerminalPackKind.THEME).theme)
        assertEquals("campfire", restored.restore(TerminalPackKind.KEYS).theme)
        assertNull(restored.restore(TerminalPackKind.KEYS).keys)
    }

    @Test fun terminalAppearanceOffersOnlyInstalledThemesAndTheDefault() {
        val installed = KlyroTerminalPackState().install("navigation").install("pitch-cyan")
            .apply("navigation")
        assertEquals(installed, installed.selectTheme("navigation"))
        assertEquals(installed, installed.selectTheme("blue-hour"))
        val selected = installed.selectTheme("pitch-cyan")
        assertEquals("pitch-cyan", selected.theme)
        assertEquals("navigation", selected.keys)
        val defaultTheme = selected.selectTheme(null)
        assertNull(defaultTheme.theme)
        assertEquals(selected.installed, defaultTheme.installed)
        assertEquals("navigation", defaultTheme.keys)
        assertEquals("pitch-cyan", defaultTheme.restore(TerminalPackKind.THEME).theme)
        assertEquals(defaultTheme, defaultTheme.selectTheme(null))
    }

    @Test fun keyProfilesPreserveEveryExistingKeyExactlyOnce() {
        val baseline = KlyroTerminalPacks.keyRows(null).flatten()
        for (profile in listOf("navigation", "editing")) {
            val rows = KlyroTerminalPacks.keyRows(profile)
            assertEquals(listOf(7, 7), rows.map { it.size })
            assertEquals(baseline.toSet(), rows.flatten().toSet())
            assertNotEquals(baseline, rows.flatten())
        }
    }
}
