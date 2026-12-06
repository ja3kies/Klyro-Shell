package com.oryn.terminal.ui

import android.content.Intent
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KlyroLauncherIconUiTest {
    @Test fun optingIntoRibbonDoesNotReplaceEitherExistingLauncherChoice() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val before = KlyroBrandChoice.confirmedSelection(context) ?: KlyroBrandChoice.DEFAULT
        val launchers = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setPackage(context.packageName)
        try {
            assertFalse(KlyroBrandChoice.select(context, "not-an-icon"))
            val expected = listOf(
                KlyroBrandChoice.DEFAULT to "com.oryn.terminal.LauncherB",
                KlyroBrandChoice.RIBBON to "com.oryn.terminal.LauncherRibbon",
                KlyroBrandChoice.ALTERNATIVE to "com.oryn.terminal.LauncherA",
                KlyroBrandChoice.DEFAULT to "com.oryn.terminal.LauncherB"
            )
            for ((choice, launcher) in expected) {
                assertTrue("Switch failed: " + choice, KlyroBrandChoice.select(context, choice))
                assertEquals(choice, KlyroBrandChoice.confirmedSelection(context))
                assertEquals(listOf(launcher), context.packageManager.queryIntentActivities(launchers, 0)
                    .map { it.activityInfo.name })
            }
        } finally {
            assertTrue("Restore launcher", KlyroBrandChoice.select(context, before))
        }
    }
}
