package com.oryn.terminal.ui

import android.content.Intent
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KlyroLauncherIconUiTest {
    @Test fun eachColorAndMonochromeChoiceEnablesExactlyOneLauncher() {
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
                KlyroBrandChoice.monochrome(KlyroBrandChoice.DEFAULT) to "com.oryn.terminal.LauncherBMono",
                KlyroBrandChoice.monochrome(KlyroBrandChoice.RIBBON) to "com.oryn.terminal.LauncherRibbonMono",
                KlyroBrandChoice.monochrome(KlyroBrandChoice.ALTERNATIVE) to "com.oryn.terminal.LauncherAMono"
            )
            val icons = mutableSetOf<Int>()
            for ((choice, launcher) in expected) {
                assertTrue("Switch failed: " + choice, KlyroBrandChoice.select(context, choice))
                assertEquals(choice, KlyroBrandChoice.confirmedSelection(context))
                val activity = context.packageManager.queryIntentActivities(launchers, 0).single().activityInfo
                assertEquals(launcher, activity.name)
                assertTrue("The launcher needs a distinct adaptive icon", icons.add(activity.icon))
            }
            assertEquals(6, icons.size)
        } finally {
            assertTrue("Restore launcher", KlyroBrandChoice.select(context, before))
        }
    }
}
