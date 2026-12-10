package com.oryn.terminal.updates

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

internal data class UpdateTransferResult(val size: Long, val sha256: String)

/** A socket read timeout covers silence, not a transfer that keeps making slow progress. */
internal class UpdateReadDeadline(private val limitNanos: Long, private val now: () -> Long = System::nanoTime) {
    private val started = now()

    fun check() {
        if (Thread.currentThread().isInterrupted) throw UpdateException("Update transfer cancelled")
        if (now() - started >= limitNanos) throw UpdateException("Update transfer timed out. Try again.")
    }
}

/** Hash during the bounded copy, without a second full read of the APK. */
internal fun copyAndHashUpdate(
    input: InputStream, output: OutputStream, maxBytes: Long,
    checkDeadline: () -> Unit = {},
    onProgress: (Long) -> Unit
): UpdateTransferResult {
    require(maxBytes > 0)
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(32 * 1024)
    var total = 0L
    while (true) {
        checkDeadline()
        var count = input.read(buffer)
        checkDeadline()
        if (count < 0) break
        if (count == 0) {
            val byte = input.read()
            checkDeadline()
            if (byte < 0) break
            buffer[0] = byte.toByte()
            count = 1
        }
        total += count
        if (total > maxBytes) throw UpdateException("Download exceeds the size limit")
        output.write(buffer, 0, count)
        digest.update(buffer, 0, count)
        onProgress(total)
    }
    return UpdateTransferResult(total, digest.digest().toHexDigest())
}

/** Verify an existing APK without loading it into memory. */
internal fun sha256(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(32 * 1024)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            digest.update(buffer, 0, count)
        }
    }
    return digest.digest().toHexDigest()
}

internal fun ByteArray.toHexDigest(): String = joinToString("") { "%02x".format(it.toInt() and 0xff) }

/** Only immutable, SHA-256-verified metadata can survive between checks. */
internal class VerifiedManifestCache(private val capacity: Int = 8) {
    init { require(capacity in 1..16) }
    private val entries = LinkedHashMap<String, String>(capacity, 0.75f, true)

    @Synchronized
    fun get(digest: String): String? = entries[digest]

    @Synchronized
    fun verifyAndStore(digest: String, bytes: ByteArray) {
        if (bytes.size > 512 * 1024) throw UpdateException("Update metadata exceeds size limit")
        if (MessageDigest.getInstance("SHA-256").digest(bytes).toHexDigest() != digest) {
            throw UpdateException("Update publication changed. Refresh and retry.", stalePreview = true)
        }
        entries[digest] = bytes.toString(Charsets.UTF_8)
        while (entries.size > capacity) entries.remove(entries.keys.first())
    }
}
