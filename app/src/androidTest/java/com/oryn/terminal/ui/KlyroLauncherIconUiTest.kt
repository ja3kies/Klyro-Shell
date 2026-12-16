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
            val expected = buildList {
                add(KlyroBrandChoice.DEFAULT to "com.oryn.terminal.LauncherB")
                add(KlyroBrandChoice.RIBBON to "com.oryn.terminal.LauncherRibbon")
                add(KlyroBrandChoice.tinted(KlyroBrandChoice.DEFAULT, KlyroBrandChoice.TINT_PINK) to "com.oryn.terminal.LauncherBPink")
                add(KlyroBrandChoice.tinted(KlyroBrandChoice.DEFAULT, KlyroBrandChoice.TINT_YELLOW) to "com.oryn.terminal.LauncherBYellow")
                add(KlyroBrandChoice.tinted(KlyroBrandChoice.DEFAULT, KlyroBrandChoice.TINT_PURPLE) to "com.oryn.terminal.LauncherBPurple")
                add(KlyroBrandChoice.tinted(KlyroBrandChoice.DEFAULT, KlyroBrandChoice.TINT_GREEN) to "com.oryn.terminal.LauncherBGreen")
                add(KlyroBrandChoice.tinted(KlyroBrandChoice.DEFAULT, KlyroBrandChoice.TINT_MONO) to "com.oryn.terminal.LauncherBMono")
                add(KlyroBrandChoice.tinted(KlyroBrandChoice.RIBBON, KlyroBrandChoice.TINT_PINK) to "com.oryn.terminal.LauncherRibbonPink")
                add(KlyroBrandChoice.tinted(KlyroBrandChoice.RIBBON, KlyroBrandChoice.TINT_YELLOW) to "com.oryn.terminal.LauncherRibbonYellow")
                add(KlyroBrandChoice.tinted(KlyroBrandChoice.RIBBON, KlyroBrandChoice.TINT_PURPLE) to "com.oryn.terminal.LauncherRibbonPurple")
                add(KlyroBrandChoice.tinted(KlyroBrandChoice.RIBBON, KlyroBrandChoice.TINT_GREEN) to "com.oryn.terminal.LauncherRibbonGreen")
                add(KlyroBrandChoice.tinted(KlyroBrandChoice.RIBBON, KlyroBrandChoice.TINT_MONO) to "com.oryn.terminal.LauncherRibbonMono")
            }
            val icons = mutableSetOf<Int>()
            for ((choice, launcher) in expected) {
                assertTrue("Switch failed: " + choice, KlyroBrandChoice.select(context, choice))
                assertEquals(choice, KlyroBrandChoice.confirmedSelection(context))
                val activity = context.packageManager.queryIntentActivities(launchers, 0).single().activityInfo
                assertEquals(launcher, activity.name)
                assertTrue("The launcher needs a distinct adaptive icon", icons.add(activity.icon))
            }
            assertEquals(expected.size, icons.size)
        } finally {
            assertTrue("Restore launcher", KlyroBrandChoice.select(context, before))
        }
    }
}
