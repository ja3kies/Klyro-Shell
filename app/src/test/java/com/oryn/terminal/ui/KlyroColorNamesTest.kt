package com.oryn.terminal.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class KlyroColorNamesTest {
    @Test fun exactNamesAndHexFallbackPreserveArgb() {
        for ((hex, expected) in listOf("#80FFBCD9" to "Cotton Candy",
                "#00FFBCD8" to "#00FFBCD8", "#FF000000" to "Black", "#FFFFBCD8" to "#FFBCD8",
                "#FF663399" to "Rebecca Purple")) {
            val label = KlyroColorNames.label(hex.drop(1).toLong(16).toInt())
            assertEquals(expected, label)
            val saved = KlyroFavoriteColors.save(emptyList(), hex, "")
            val restored = KlyroFavoriteColors.decode(KlyroFavoriteColors.encode(saved)).single()
            assertEquals(expected, restored.label)
            assertEquals("custom:$hex", KlyroFavoriteColors.selectableAccentId(restored))
        }
    }

    @Test fun legacyAliasesAndSelectionSurviveAddingAnAccent() {
        val legacy = KlyroFavoriteColors.decode("#73fdbcd9|Janice")
        val combined = KlyroFavoriteColors.save(legacy, "#FFFFBCD9", "Cotton Candy")
        val restored = KlyroFavoriteColors.decode(KlyroFavoriteColors.encode(combined)).last()
        assertEquals("Janice", restored.label)
        assertEquals("custom:#73FDBCD9", KlyroFavoriteColors.selectableAccentId(restored))
    }
}
