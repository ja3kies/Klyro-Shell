package com.oryn.terminal.ui

import com.oryn.terminal.ui.KlyroAccentPalette.Swatch
import org.junit.Assert.*
import org.junit.Test

class KlyroAccentPaletteTest {
    private val defaults = listOf(
        Swatch("citron", "#FFEBEF7E", "Citron"),
        Swatch("berry", "#FFDB0A71", "Berry")
    )
    private val base = KlyroAccentPalette(defaults, emptyList())

    @Test fun migrationKeepsExplicitNamesButRemovesLegacyApproximation() {
        val result = KlyroAccentPalette.decode(defaults, null,
            "#80FFBCD9|Jiji\n#FFFFBCD8|Near Cotton Candy\n#FFFFBCD7|Near Sunset")
        assertEquals(listOf("Citron", "Berry", "Jiji", "#FFBCD8", "Near Sunset"), result.visible.map { it.label })
        assertEquals("Near Cotton Candy", result.favorites[1].legacyApproximationLabel)
        val firstRestart = KlyroAccentPalette.decode(defaults, null, KlyroFavoriteColors.encode(result.favorites))
        assertEquals(result, firstRestart)
        assertEquals(listOf("#80FFBCD9", "#FFFFBCD8", "#FFFFBCD7"), result.favorites.map { it.hex })

        val saved = result.save("#FFFFBCD8", "Near Cotton Candy")
        val restored = KlyroAccentPalette.decode(defaults, KlyroAccentPalette.encodeVisible(saved.visible),
            KlyroFavoriteColors.encode(saved.favorites))
        assertEquals("Near Cotton Candy", restored.favorites.first().label)
        assertFalse(restored.favorites.first().automatic)
        assertEquals(saved, restored)
    }

    @Test fun savingShowsOneNamedSwatchImmediatelyWithoutReplacingDefaultChoices() {
        val result = base.save("#80FFBCD9", "")
        assertEquals(listOf("Citron", "Berry", "Cotton Candy"), result.visible.map { it.label })
        assertEquals("custom:#80FFBCD9", result.visible.last().id)
        assertEquals("My Pink", result.save("#80FFBCD9", "My Pink").visible.last().label)
        assertEquals(3, result.save("#80FFBCD9", "").visible.size)
    }

    @Test fun defaultsCanBeRenamedEditedAndRemovedWithoutComingBackOnReopen() {
        val named = base.editVisible("citron", "#FFEBEF7E", "My Citron")
        assertEquals(Swatch("citron", "#FFEBEF7E", "My Citron"), named.visible.first())
        val edited = named.editVisible("citron", "#55FEFEFE", null)
            .remove("berry")
        assertEquals(listOf(Swatch("custom:#55FEFEFE", "#55FEFEFE", "My Citron")), edited.visible)
        assertEquals("custom:#55FEFEFE", edited.resolvedAccent("berry"))
        assertEquals(edited, edited.remove("custom:#55FEFEFE"))
        assertEquals(edited, KlyroAccentPalette.decode(defaults, KlyroAccentPalette.encodeVisible(edited.visible), KlyroFavoriteColors.encode(edited.favorites)))
    }

    @Test fun simpleResetKeepsLibrarySeparateAndCompleteResetClearsIt() {
        val custom = base.save("#FFFFBCD9", "")
            .editVisible("berry", "#FFDB0A71", "My Berry")
        val restored = custom.resetVisible(defaults)
        assertEquals(defaults, restored.visible)
        assertEquals(custom.favorites, restored.favorites)
        assertEquals("citron", restored.resolvedAccent("custom:#FFFFBCD9"))
        val restarted = KlyroAccentPalette.decode(defaults, KlyroAccentPalette.encodeVisible(restored.visible),
            KlyroFavoriteColors.encode(restored.favorites))
        assertEquals(restored, restarted)
        assertEquals(custom.visible.last(), restarted.show(restarted.favorites.single()).visible.last())
        assertEquals(base, custom.resetAll(defaults))
    }

    @Test fun replacingAnOriginalColorMakesItsNewValueRetainedAcrossAVisibleReset() {
        val edited = base.editVisible("citron", "#80FFBCD9", "")
        val reset = edited.resetVisible(defaults)
        assertEquals(defaults, reset.visible)
        assertEquals("Cotton Candy", reset.favorites.single().label)
        assertEquals("#80FFBCD9", reset.favorites.single().hex)
        assertEquals(edited.visible.first(), reset.show(reset.favorites.single()).visible.last())
    }

    @Test fun editsOfLinkedSavedColorsAreAtomicAndDoNotDuplicateIdenticalValues() {
        val custom = base.save("#80FFBCD9", "").save("#FFFFBCD8", "Coffee")
        assertEquals(custom, custom.editFavorite("#80FFBCD9", "#FFFFBCD8", ""))
        val edited = custom.editFavorite("#80FFBCD9", "#80FFBCD7", "")
        assertEquals(listOf("Coffee", "#80FFBCD7"), edited.favorites.map { it.label })
        assertEquals(listOf("Citron", "Berry", "#80FFBCD7", "Coffee"), edited.visible.map { it.label })
        val renamed = edited.editVisible("custom:#FFFFBCD8", "#FFFFBCD8", "Peach")
        assertEquals("Peach", renamed.favorites.first().label)
        assertEquals("Peach", renamed.visible.last().label)
        assertEquals(base, renamed.removeFavorite("#FFFFBCD8").removeFavorite("#80FFBCD7"))
    }

    @Test fun hexEntryPreservesOpacityUnlessAlphaIsExplicitlyChanged() {
        assertEquals("#80FFBCD8", editedPaletteHex("#ffbcd8", "#80FFBCD9"))
        assertEquals("#00FFBCD8", editedPaletteHex("00ffbcd8", "#80FFBCD9"))
        assertNull(editedPaletteHex("#ffbd", "#80FFBCD9"))
        assertNull(editedPaletteHex("#ffzzxx", "#80FFBCD9"))
    }
}
