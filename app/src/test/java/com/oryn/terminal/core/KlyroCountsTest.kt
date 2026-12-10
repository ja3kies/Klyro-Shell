package com.oryn.terminal.core

import org.junit.Assert.assertEquals
import org.junit.Test

class KlyroCountsTest {
    @Test
    fun singularAndPluralUseTheSameNoun() {
        assertEquals("0 files", KlyroCounts.of(0, "file"))
        assertEquals("1 file", KlyroCounts.of(1, "file"))
        assertEquals("2 files", KlyroCounts.of(2, "file"))
    }

    @Test
    fun explicitIrregularPluralIsHonoured() {
        assertEquals("1 entry", KlyroCounts.of(1, "entry", "entries"))
        assertEquals("3 entries", KlyroCounts.of(3, "entry", "entries"))
    }

    @Test
    fun remainingCharacterCopyNeverSaysOneCharacters() {
        assertEquals("0 characters remaining", KlyroCounts.remainingCharacters(0))
        assertEquals("1 character remaining", KlyroCounts.remainingCharacters(1))
        assertEquals("22 characters remaining", KlyroCounts.remainingCharacters(22))
    }
}
