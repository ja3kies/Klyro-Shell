package com.oryn.terminal.ui

import java.io.OutputStream
import java.io.OutputStreamWriter

internal object KlyroTranscriptExportPolicy {
    const val MAX_UTF16_UNITS = 256 * 1024

    fun canExport(text: String): Boolean =
        text.length <= MAX_UTF16_UNITS && text.isNotBlank()

    /** The caller supplies only the reviewed snapshot and a user-selected destination. */
    fun writeUtf8(output: OutputStream, text: String) {
        require(canExport(text))
        OutputStreamWriter(output, Charsets.UTF_8.newEncoder()).use { it.write(text) }
    }
}
