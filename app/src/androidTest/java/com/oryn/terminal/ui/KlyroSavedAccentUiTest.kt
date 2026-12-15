package com.oryn.terminal.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** Reproduces a saved favorite that offered Edit/Remove but no direct reuse. */
class KlyroSavedAccentUiTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    private val prefs get() = ui.activity.getSharedPreferences("klyro_ui_theme", Context.MODE_PRIVATE)

    @After fun cleanup() {
        prefs.edit().remove("custom_favorites").remove("visible_accents")
            .remove("archived_accents").remove("recent_visible_accents").remove("accent_id")
            .remove("accent_rotation_mode").remove("accent_rotation_remaining")
            .remove("accent_rotation_next").commit()
    }

    @Composable private fun SettingsFixture(accentId: String, onChange: (String) -> Unit) {
        MaterialTheme {
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(false, accentId)) {
                KlyroSettingsSheet(
                    initialSection = "appearance", themeMode = "light", onThemeModeChange = {},
                    accentId = accentId, onAccentIdChange = onChange, fontSizeSp = 14f,
                    fontFamilyId = "system", onFontFamilyChange = {}, onFontChange = {},
                    onResetFont = {}, onResetModifiers = {}, activeModifiers = emptySet(),
                    onSetupStorage = { true }, onImportStorageFolder = { true }, onImportFile = { true }, onExportFile = { true },
                    diagnosticReport = "Fixture", onRecheckEnvironment = {}, onCopyDiagnostic = {},
                    onShareDiagnostic = {}, onDismiss = {}
                )
            }
        }
    }

    private fun openLibrary() {
        ui.onNodeWithContentDescription("Choose custom accent").performScrollTo().performClick()
        ui.onNodeWithTag("kivii-picker-last-colors").performClick()
    }

    private fun scrollToSwatch(description: String) {
        ui.onNodeWithTag("appearance-accent-rail").performScrollTo()
            .performScrollToNode(hasContentDescription(description))
    }

    @Test fun previousReleasePreferencesSurvivePaletteMigrationAndExplicitOffStaysOff() {
        val active = "custom:#FFFFBCD9"
        val other = "custom:#FF44AA66"
        val originalDeadline = System.currentTimeMillis() + 60_000L
        ui.runOnUiThread {
            // Fields emitted by the original rotation build, before recency was introduced.
            prefs.edit().remove("recent_visible_accents")
                .putString("accent_id", active)
                .putString("visible_accents", "$active|Cotton Candy\n$other|Mint")
                .putString("custom_favorites", "#FFFFBCD9|Cotton Candy\n#FF44AA66|Mint")
                .putString("accent_rotation_mode", "THREE_DAYS")
                .putString("accent_rotation_remaining", other)
                .putLong("accent_rotation_next", originalDeadline).commit()

            val migrated = KlyroAccentPalettePreferences(ui.activity)
            assertEquals(listOf(active, other), migrated.state.visible.map { it.id })
            val reloaded = KlyroAccentRotationPreferences(ui.activity)
            assertEquals(KlyroAccentRotation(AccentRotationCadence.THREE_DAYS, listOf(other), originalDeadline),
                reloaded.read())
            assertEquals(active, reloaded.activeAccent())
            assertEquals(listOf(active, other), reloaded.availableIds())
            reloaded.setCadence(AccentRotationCadence.OFF)
            KlyroAccentPalettePreferences(ui.activity)
            assertEquals(AccentRotationCadence.OFF, KlyroAccentRotationPreferences(ui.activity).cadence)
        }
    }

    @Test fun reapplyingTheSameSavedColorKeepsRotationButAnotherColorTurnsItOff() {
        val active = "custom:#FFFFBCD9"
        val other = "custom:#FF44AA66"
        val rotation = KlyroAccentRotation(
            AccentRotationCadence.THREE_DAYS, listOf(other),
            System.currentTimeMillis() + 60_000L
        )
        prefs.edit().putString("accent_id", active)
            .putString("custom_favorites", "#FFFFBCD9|Cotton Candy\n#FF44AA66|Mint").commit()
        val store = KlyroAccentRotationPreferences(ui.activity)
        store.store(rotation)
        val current = mutableStateOf(active)
        ui.setContent { SettingsFixture(current.value) { current.value = it } }

        openLibrary()
        ui.onNodeWithTag("saved-color-use-#FFFFBCD9").performScrollTo().performClick()
        ui.runOnIdle {
            assertEquals(rotation, store.read())
            assertEquals(active, current.value)
        }

        openLibrary()
        ui.onNodeWithTag("saved-color-use-#FF44AA66").performScrollTo().performClick()
        ui.runOnIdle {
            assertEquals(AccentRotationCadence.OFF, store.read().cadence)
            assertEquals(other, current.value)
        }
    }

    @Test fun saveAppearsInFirstPanelAndOnlyFullResetErasesTheLibrary() {
        prefs.edit().remove("visible_accents").remove("custom_favorites").commit()
        val current = mutableStateOf("custom:#FFFFBCD9")
        ui.setContent { SettingsFixture(current.value) { current.value = it } }
        openLibrary()
        ui.onNodeWithText("Save current color").assertIsDisplayed().performClick()
        ui.onNodeWithText("Back").performClick()
        ui.onNodeWithText("Cancel").performClick()
        val saved = ui.onNodeWithContentDescription("Cotton Candy, #FFBCD9")
        scrollToSwatch("Cotton Candy, #FFBCD9")
        saved.assertIsSelected()
        ui.onNodeWithText("Berry").assertDoesNotExist()
        ui.onNodeWithText("Cotton Candy").assertDoesNotExist()

        ui.onNodeWithText("Edit palette").performScrollTo().performClick()
        ui.onNodeWithText("Restore default palette").performScrollTo().performClick()
        saved.assertDoesNotExist()
        ui.runOnIdle { assertEquals("lime", current.value) }
        openLibrary()
        ui.onNodeWithTag("saved-color-use-#FFFFBCD9").performScrollTo().performClick()
        scrollToSwatch("Cotton Candy, #FFBCD9")
        saved.assertIsSelected()

        openLibrary()
        ui.onNodeWithText("Reset all colors").performScrollTo().performClick()
        ui.onNodeWithText("Cancel").performClick()
        ui.onNodeWithTag("saved-color-use-#FFFFBCD9").assertExists()
        ui.onNodeWithText("Reset all colors").performScrollTo().performClick()
        ui.onNodeWithText("Reset all colors?").assertExists()
        ui.onNodeWithText("Reset all colors").performClick()
        saved.assertDoesNotExist()
        openLibrary()
        ui.onNodeWithTag("saved-color-use-#FFFFBCD9").assertDoesNotExist()
    }

    @Test fun aDisplacedSwatchInCustomAppliesAndReturnsToTheFiveSlots() {
        val known = KlyroAccentPalettePreferences(ui.activity)
        prefs.edit()
            .putString("visible_accents", KlyroAccentPalette.encodeVisible(known.defaults))
            .putString("recent_visible_accents", "lime,cyan,coral,citron,berry")
            .putString("archived_accents", "")
            .putString("custom_favorites", "").commit()
        val current = mutableStateOf("custom:#FFFFBCD9")
        ui.setContent { SettingsFixture(current.value) { current.value = it } }
        openLibrary()
        ui.onNodeWithText("Save current color").assertIsDisplayed().performClick()
        ui.onNodeWithTag("archived-color-use-berry").performScrollTo().performClick()
        scrollToSwatch("Berry accent")
        ui.onNodeWithContentDescription("Berry accent").assertIsSelected()
        ui.runOnIdle {
            assertEquals("berry", current.value)
            val state = KlyroAccentPalettePreferences(ui.activity).state
            assertEquals(5, state.visible.size)
            assertEquals("berry", state.recent.first())
            assertEquals("custom:#FFFFBCD9", state.hidden.single().id)
        }
    }

    @Test fun defaultSwatchRenamesWithoutChangingHexThenRemovesWithFallback() {
        prefs.edit().remove("visible_accents").remove("custom_favorites").commit()
        val current = mutableStateOf("berry")
        ui.setContent { SettingsFixture(current.value) { current.value = it } }
        ui.onNodeWithText("Edit palette").performScrollTo().performClick()
        scrollToSwatch("Edit Berry")
        ui.onNodeWithContentDescription("Edit Berry").performClick()
        ui.onNodeWithText("Color name").performTextReplacement("My Berry")
        ui.onNodeWithText("Save").performClick()
        ui.runOnIdle {
            assertEquals("berry", current.value)
            val palette = KlyroAccentPalettePreferences(ui.activity).state
            assertEquals("#FFDB0A71", palette.visible.first { it.id == "berry" }.hex)
        }
        scrollToSwatch("Edit My Berry")
        ui.onNodeWithContentDescription("Edit My Berry").performClick()
        ui.onNodeWithText("Remove").performScrollTo().performClick()
        ui.onNodeWithText("Remove color?").assertExists()
        ui.onNodeWithText("Remove").performClick()
        ui.onNodeWithContentDescription("Edit My Berry").assertDoesNotExist()
        ui.runOnIdle { assertEquals("lime", current.value) }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test fun editingSwatchOffersOnlyHiddenColorsAndReplacesThatExactSlot() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ui.enableAccessibilityChecks()
        }
        val known = KlyroAccentPalettePreferences(ui.activity)
        val savedId = "custom:#804488CC"
        prefs.edit()
            .putString("visible_accents", KlyroAccentPalette.encodeVisible(known.defaults))
            .putString("recent_visible_accents", "berry,lime")
            .putString("archived_accents", "")
            .putString("custom_favorites", "#804488CC|Ocean").commit()
        val current = mutableStateOf("berry")
        ui.setContent { SettingsFixture(current.value) { current.value = it } }
        ui.onNodeWithText("Edit palette").performScrollTo().performClick()
        scrollToSwatch("Edit Berry")
        ui.onNodeWithContentDescription("Edit Berry").performClick()
        ui.onNodeWithTag("accent-edit-dialog").assertExists()
        ui.onNodeWithText("Replace with a saved color").assertExists()
        ui.onNodeWithTag("accent-edit-use-lime").assertDoesNotExist()
        ui.onNodeWithTag("accent-edit-delete").performScrollTo().performClick()
        ui.onNodeWithText("Remove color?").assertExists()
        ui.onNodeWithText("Cancel").performClick()
        ui.onNodeWithTag("accent-edit-use-$savedId").performScrollTo().performClick()
        ui.onNodeWithTag("accent-edit-dialog").assertDoesNotExist()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ui.onNodeWithTag("appearance-accent-rail").tryPerformAccessibilityChecks()
        }
        ui.runOnIdle {
            assertEquals(savedId, current.value)
            val palette = KlyroAccentPalettePreferences(ui.activity).state
            assertEquals(known.defaults.map { if (it.id == "berry") savedId else it.id },
                palette.visible.map { it.id })
            assertEquals("berry", palette.hidden.single().id)
            assertEquals(savedId, palette.recent.first())
        }
    }

    @Test fun tappingSavedSwatchAppliesExactArgbAndClosesPicker() {
        prefs.edit().putString("custom_favorites",
            "#804488CC|Ocean\n#FFBDCC64|Lime").commit()
        val applied = mutableStateOf<String?>(null)
        val visible = mutableStateOf(true)
        ui.setContent {
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(true, applied.value)) {
                if (visible.value) KlyroColorPickerDialog(
                    initialArgb = AndroidColor.parseColor("#FFBDCC64"),
                    onApply = { applied.value = it; visible.value = false },
                    onDismiss = { visible.value = false }
                )
            }
        }
        ui.onNodeWithTag("kivii-picker-last-colors").performClick()
        ui.onNodeWithTag("saved-color-use-#804488CC").performClick()
        ui.waitForIdle()
        ui.runOnIdle {
            assertEquals("custom:#804488CC", applied.value)
            assertFalse(visible.value)
            assertEquals(2, KlyroFavoriteColors.decode(
                prefs.getString("custom_favorites", null)).size)
        }
    }

    @Test fun compactPickerKeepsSaveReachableWhileEditingTheName() {
        prefs.edit().remove("custom_favorites").remove("visible_accents")
            .remove("archived_accents").remove("recent_visible_accents").commit()
        ui.setContent {
            val compact = Configuration(LocalConfiguration.current).apply { screenHeightDp = 360 }
            CompositionLocalProvider(
                LocalConfiguration provides compact,
                LocalKlyroColors provides KlyroColors.create(false, "lime")
            ) {
                MaterialTheme {
                    KlyroColorPickerDialog(AndroidColor.parseColor("#FF4488CC"),
                        onApply = {}, onDismiss = {})
                }
            }
        }
        ui.onNodeWithTag("kivii-picker-last-colors").performScrollTo().performClick()
        ui.onNodeWithTag("klyro-accent-favorite-name").performScrollTo().performClick()
        ui.onNodeWithTag("klyro-accent-favorite-name").performTextReplacement("Océan")
        // The confirmation belongs to the dialog footer, not the scrollable body.
        ui.onNodeWithText("Save current color").assertIsDisplayed().performTouchInput { click() }
        ui.runOnIdle {
            assertEquals("Océan", KlyroFavoriteColors.decode(
                prefs.getString("custom_favorites", null)).single { it.hex == "#FF4488CC" }.label)
        }
    }

    @Test fun editingFavoriteDoesNotApplyItUntilConfirmed() {
        prefs.edit().putString("custom_favorites", "#FF3377AA|Ocean").commit()
        val applied = mutableStateOf<String?>(null)
        ui.setContent {
            CompositionLocalProvider(LocalKlyroColors provides KlyroColors.create(true, "lime")) {
                KlyroColorPickerDialog(AndroidColor.parseColor("#FFBDCC64"),
                    onApply = { applied.value = it }, onDismiss = {})
            }
        }
        ui.onNodeWithTag("kivii-picker-last-colors").performClick()
        ui.onNodeWithTag("kivii-picker-library").assertIsDisplayed()
        ui.onNodeWithContentDescription("Edit Ocean").assertIsDisplayed()
        val instrument = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
        val image = requireNotNull(instrument.uiAutomation.takeScreenshot())
        try {
            java.io.File(instrument.targetContext.filesDir, "reference-picker-library-populated.png")
                .outputStream().use { check(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)) }
        } finally {
            image.recycle()
        }
        ui.onNodeWithContentDescription("Edit Ocean").performClick()
        ui.waitForIdle()
        ui.runOnIdle { assertNull(applied.value) }
        ui.onNodeWithText("Edit color").assertExists()
        ui.onNodeWithText("Color name").performTextReplacement("Tide")
        ui.onNodeWithText("Save").performClick()
        ui.onNodeWithTag("kivii-picker-library").assertIsDisplayed()
        ui.onNodeWithContentDescription("Edit Tide").assertExists()
        ui.onNodeWithContentDescription("Remove saved color Tide").performClick()
        ui.onNodeWithText("Remove saved color?").assertIsDisplayed()
        ui.onNodeWithText("Cancel").performClick()
        ui.onNodeWithText("Tide").assertExists()
        ui.onNodeWithContentDescription("Remove saved color Tide").performClick()
        ui.onNodeWithText("Remove").performClick()
        ui.onNodeWithTag("saved-color-use-#FF3377AA").assertDoesNotExist()
        ui.runOnIdle {
            assertNull(applied.value)
            assertFalse(KlyroFavoriteColors.decode(prefs.getString("custom_favorites", null))
                .any { it.hex == "#FF3377AA" })
        }
    }
}
