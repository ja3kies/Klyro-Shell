package com.oryn.terminal.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** System Back and the visible Back control must walk the same Settings path. */
class KlyroSettingsBackPolicyTest {

    @Test fun rootBackDismissesTheSheet() {
        assertNull(KlyroSettingsBackPolicy.sectionForBack("home"))
    }

    @Test fun sectionBackReturnsToTheSettingsHome() {
        assertEquals("home", KlyroSettingsBackPolicy.sectionForBack("appearance"))
        assertEquals("home", KlyroSettingsBackPolicy.sectionForBack("keyboard"))
        assertEquals("home", KlyroSettingsBackPolicy.sectionForBack("files"))
        assertEquals("home", KlyroSettingsBackPolicy.sectionForBack("privacy"))
        assertEquals("home", KlyroSettingsBackPolicy.sectionForBack("diagnostics"))
        assertEquals("home", KlyroSettingsBackPolicy.sectionForBack("about"))
        assertEquals("home", KlyroSettingsBackPolicy.sectionForBack("updates"))
    }

    @Test fun freezeReportsBackReturnsToDiagnostics() {
        assertEquals("diagnostics", KlyroSettingsBackPolicy.sectionForBack("freeze"))
    }

    @Test fun launcherIconGalleryBackReturnsToAppearance() {
        assertEquals("appearance", KlyroSettingsBackPolicy.sectionForBack("launcher-icons"))
    }

    @Test fun unknownSectionDoesNotStrandTheUser() {
        assertEquals("home", KlyroSettingsBackPolicy.sectionForBack("not-a-section"))
    }
}
