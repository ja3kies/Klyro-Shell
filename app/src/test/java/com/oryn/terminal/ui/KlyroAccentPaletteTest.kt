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

    @Test fun oldBuiltInLabelMigratesWithoutChangingCustomColorsOrNames() {
        val bank = listOf(Swatch("lime", "#FF0007FF", "Electric blue"))
        val oldFavorite = "#FFBDCC64|My lime"
        fun palette(label: String) = KlyroAccentPalette.decode(
            bank, "lime|$label\ncustom:#FFBDCC64|My lime", oldFavorite
        )
        assertEquals(bank.single(), palette("Lime").visible.first())
        assertEquals("My preset", palette("My preset").visible.first().label)
        val custom = palette("Lime").visible.last()
        assertEquals("custom:#FFBDCC64", custom.id)
        assertEquals("My lime", custom.label)
        assertEquals("#FFBDCC64", palette("Lime").favorites.single().hex)
    }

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

    private val five = listOf(
        Swatch("lime", "#FFBDCC64", "Lime"),
        Swatch("cyan", "#FF00F0FF", "Cyan"),
        Swatch("coral", "#FFF57C41", "Coral"),
        *defaults.toTypedArray()
    )

    @Test fun fullPaletteUsesActualUseOrderNotSaveOrderAndDoesNotEvictAUsedColorFirst() {
        val state = KlyroAccentPalette(five, emptyList())
            .use("lime").use("coral").use("berry").use("citron").use("cyan")
        val saved = state.save("#80FFBCD9", "")
        assertEquals(5, saved.visible.size)
        assertEquals("custom:#80FFBCD9", saved.visible.first().id)
        assertEquals(five.first(), saved.hidden.single())
        assertFalse(saved.recent.contains("custom:#80FFBCD9"))
        val used = saved.use("custom:#80FFBCD9")
        val restored = KlyroAccentPalette.decode(
            five, KlyroAccentPalette.encodeVisible(used.visible), KlyroFavoriteColors.encode(used.favorites),
            KlyroAccentPalette.encodeVisible(used.archived), used.recent.joinToString(","), "custom:#80FFBCD9"
        )
        assertEquals(used, restored)
        val again = restored.show(restored.hidden.single()).use("lime")
        assertEquals("lime", again.recent.first())
        assertEquals(5, again.visible.size)
        assertEquals("Coral", again.hidden.single().label)
    }

    @Test fun replacingFromSavedKeepsTheExactSlotAndTheDisplacedSwatch() {
        val saved = KlyroFavoriteColors.Favorite("#80FFBCD9", "Pink")
        val state = KlyroAccentPalette(five, listOf(saved))
            .use("berry").use("lime").use("cyan")
        val replacement = Swatch.personal(saved)
        val next = state.replaceVisibleWithSaved("cyan", replacement.id)

        assertEquals(listOf("lime", replacement.id, "coral", "citron", "berry"), next.visible.map { it.id })
        assertEquals(listOf(five[1]), next.hidden)
        assertEquals(listOf(saved), next.favorites)
        assertEquals(listOf("lime", "berry"), next.recent)
        assertEquals("lime", next.resolvedAccent("lime"))
        assertEquals(next, next.replaceVisibleWithSaved("lime", "berry"))
        assertEquals(next, next.replaceVisibleWithSaved("missing", "cyan"))
        assertEquals(next, next.replaceVisibleWithSaved("lime", "missing"))

        val back = next.replaceVisibleWithSaved(replacement.id, "cyan")
        assertEquals(five, back.visible)
        assertEquals(listOf(replacement), back.hidden)
    }

    @Test fun migrationOfSevenRetainsAllLabelsAndOpacityWithoutInventingUseHistory() {
        val orchid = Swatch("orchid", "#FFCA5DEC", "My Orchid")
        val older = five + orchid + Swatch("wine", "#FF8D0826", "My Wine")
        val personal = KlyroFavoriteColors.Favorite("#80FFBCD9", "Personal")
        val state = KlyroAccentPalette.decode(
            five, KlyroAccentPalette.encodeVisible(older + Swatch.personal(personal)),
            KlyroFavoriteColors.encode(listOf(personal)), activeId = "custom:#80FFBCD9",
            knownSwatches = older
        )
        assertEquals(5, state.visible.size)
        assertEquals(listOf("custom:#80FFBCD9"), state.recent)
        assertEquals(personal, state.favorites.single())
        assertEquals(older.map { it.label }.toSet() + "Personal",
            (state.visible + state.hidden).map { it.label }.toSet())
    }

    @Test fun rotationDoesNotPromoteHiddenColorsAndDefaultResetDoesNotEraseThem() {
        val saved = KlyroAccentPalette(five, emptyList()).save("#80FFBCD9", "Pink")
        val restored = saved.resetVisible(five)
        assertEquals(restored, restored.use("custom:#80FFBCD9"))
        assertEquals("Pink", restored.hidden.single().label)
        val useVisible = restored.use("berry")
        assertEquals(listOf("berry"), useVisible.recent)
        assertEquals(restored.visible, useVisible.visible)
        assertEquals(restored.hidden, useVisible.hidden)
        assertEquals(KlyroAccentPalette(five, emptyList()), useVisible.resetAll(five))
        assertEquals(listOf("lime", "cyan", "coral", "citron", "berry"), KlyroAccentPalette.DEFAULT_IDS)
    }

    @Test fun hexEntryPreservesOpacityUnlessAlphaIsExplicitlyChanged() {
        assertEquals("#80FFBCD8", editedPaletteHex("#ffbcd8", "#80FFBCD9"))
        assertEquals("#00FFBCD8", editedPaletteHex("00ffbcd8", "#80FFBCD9"))
        assertNull(editedPaletteHex("#ffbd", "#80FFBCD9"))
        assertNull(editedPaletteHex("#ffzzxx", "#80FFBCD9"))
    }
    @Test fun offRailBuiltInsStayAvailableOnFreshInstallAndFullReset() {
        val known = listOf(
            Swatch("lime", "#FFBDCC64", "Lime"), Swatch("cyan", "#FF00F0FF", "Cyan"),
            Swatch("coral", "#FFF57C41", "Coral"), Swatch("orchid", "#FFCA5DEC", "Orchid"),
            Swatch("wine", "#FF8D0826", "Wine")
        ) + defaults
        val firstFive = known.filter { it.id in KlyroAccentPalette.DEFAULT_IDS }
        val extra = known.filterNot { it.id in KlyroAccentPalette.DEFAULT_IDS }
        val fresh = KlyroAccentPalette.decode(firstFive, null, null, knownSwatches = known)
        assertEquals(firstFive, fresh.visible)
        assertEquals(extra, fresh.hidden)
        val saved = fresh.save("#FFFFBCD9", "")
        val reset = saved.resetAll(firstFive, extra)
        assertEquals(firstFive, reset.visible)
        assertEquals(extra, reset.hidden)
        assertTrue(reset.favorites.isEmpty())
    }

}
