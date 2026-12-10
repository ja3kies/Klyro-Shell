package com.oryn.terminal.ui

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import org.junit.Assert.*
import org.junit.Test

class KlyroTranscriptExportPolicyTest {
    @Test fun writesExactlyTheReviewedTextInUtf8() {
        val content = "klyro ~ $ printf test\nélément 🦊\nLast line  "
        val output = ByteArrayOutputStream()
        KlyroTranscriptExportPolicy.writeUtf8(output, content)
        assertArrayEquals(content.toByteArray(Charsets.UTF_8), output.toByteArray())
    }

    @Test fun rejectsEmptyOrOversizedOutputRatherThanSilentlyTruncating() {
        assertFalse(KlyroTranscriptExportPolicy.canExport(""))
        assertFalse(KlyroTranscriptExportPolicy.canExport(" \n\t"))
        val boundary = "a".repeat(KlyroTranscriptExportPolicy.MAX_UTF16_UNITS)
        assertTrue(KlyroTranscriptExportPolicy.canExport(boundary))
        val output = ByteArrayOutputStream()
        assertThrows(IllegalArgumentException::class.java) {
            KlyroTranscriptExportPolicy.writeUtf8(output, boundary + "b")
        }
        assertEquals(0, output.size())
    }

    @Test fun failedProviderIsNotMistakenForASuccessfulWrite() {
        val provider = object : OutputStream() {
            override fun write(b: Int) { throw IOException("offline") }
        }
        assertThrows(IOException::class.java) {
            KlyroTranscriptExportPolicy.writeUtf8(provider, "terminal output")
        }
    }
}
