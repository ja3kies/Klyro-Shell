package com.oryn.terminal.ui

import org.junit.Assert.*
import org.junit.Test

class KlyroHexInputTest {
    @Test fun normalizesAsciiHexInputAndRejectsNonAsciiDigits() {
        assertEquals("#00F0FF", KlyroHexInput.sanitize("#00f0ff"))
        assertEquals("#12ABEF", KlyroHexInput.sanitize("#12abefZZ"))
        assertEquals("#00AB", KlyroHexInput.sanitize("#0٠0ab"))
        assertFalse(KlyroHexInput.isComplete(KlyroHexInput.sanitize("#0٠0ab")))
        assertTrue(KlyroHexInput.isComplete("#F57C41"))
        assertFalse(KlyroHexInput.isComplete("#FFFFF"))
        assertFalse(KlyroHexInput.isComplete("#000000FF"))
        assertFalse(KlyroHexInput.isComplete("000000"))
    }

    @Test fun keepsCursorAtSanitizedInsertionPoint() {
        val raw = "#FFa233"
        val cursor = KlyroHexInput.cursorOffset(raw, 4)
        assertEquals("#FFAA23", KlyroHexInput.sanitize(raw.replaceRange(cursor, cursor, "A")))
        assertEquals(4, cursor)
    }

    @Test fun cursorOffsetTracksOnlyAcceptedHexDigitsAndClampsToInput() {
        assertEquals(3, KlyroHexInput.cursorOffset("#F?f", 4))
        assertEquals(7, KlyroHexInput.cursorOffset("#1234567", 8))
        assertEquals(1, KlyroHexInput.cursorOffset("#123", -3))
    }
}
