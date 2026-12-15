package com.oryn.terminal.updates

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

class KlyroUpdateTransferTest {
    @get:Rule val files = TemporaryFolder()

    @Test fun fileHashMatchesKnownEmptyAndMultiBufferDigests() {
        val file = files.newFile("update.apk")
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", sha256(file))
        val bytes = ByteArray(100_003) { (it * 31).toByte() }
        file.writeBytes(bytes)
        assertEquals(hash(bytes), sha256(file))
    }

    private fun hash(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).toHexDigest()

    @Test fun streamHashMatchesWholePayloadAcrossBufferBoundaries() {
        val bytes = ByteArray(100_003) { (it * 31).toByte() }
        val out = ByteArrayOutputStream()
        val progress = mutableListOf<Long>()
        val result = copyAndHashUpdate(ByteArrayInputStream(bytes), out, bytes.size.toLong()) {
            progress.add(it)
        }
        assertArrayEquals(bytes, out.toByteArray())
        assertEquals(bytes.size.toLong(), result.size)
        assertEquals(hash(bytes), result.sha256)
        assertEquals(result.size, progress.last())
        assertTrue(progress.zipWithNext().all { (a, b) -> b > a })
    }

    @Test fun oversizedTransferNeverWritesTheOverflowingChunk() {
        val out = ByteArrayOutputStream()
        try {
            copyAndHashUpdate(ByteArrayInputStream(ByteArray(20)), out, 19) {}
            fail("Expected size rejection")
        } catch (failure: UpdateException) {
            assertEquals(0, out.size())
        }
    }

    @Test fun deadlineStopsBeforeWritingBytesThatArriveLate() {
        var ticks = 0L
        val deadline = UpdateReadDeadline(5L) { ticks }
        val out = ByteArrayOutputStream()
        val input = object : ByteArrayInputStream(byteArrayOf(1, 2)) {
            override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
                return super.read(bytes, offset, length).also { ticks = 5L }
            }
        }
        try {
            copyAndHashUpdate(input, out, maxBytes = 20, checkDeadline = deadline::check) {
                fail("Expired bytes cannot report progress")
            }
            fail("Expected transfer deadline")
        } catch (failure: UpdateException) {
            assertTrue(failure.message.orEmpty().contains("timed out"))
            assertEquals(0, out.size())
        }
    }

    @Test fun cacheRejectsChangedPublicationAndNeverStoresIt() {
        val cache = VerifiedManifestCache()
        val old = "{}".toByteArray()
        val changed = "{ }".toByteArray()
        val key = hash(old)
        try {
            cache.verifyAndStore(key, changed)
            fail("Expected digest rejection")
        } catch (failure: UpdateException) {
            assertTrue(failure.stalePreview)
            assertNull(cache.get(key))
        }
        cache.verifyAndStore(key, old)
        assertEquals("{}", cache.get(key))
        assertNull(cache.get(hash(changed)))
    }

    @Test fun cacheIsBoundedAndEvictsLeastRecentlyUsedManifest() {
        val cache = VerifiedManifestCache(2)
        val a = "a".toByteArray()
        val b = "b".toByteArray()
        val c = "c".toByteArray()
        cache.verifyAndStore(hash(a), a)
        cache.verifyAndStore(hash(b), b)
        assertEquals("a", cache.get(hash(a)))
        cache.verifyAndStore(hash(c), c)
        assertNull(cache.get(hash(b)))
        assertEquals("a", cache.get(hash(a)))
        assertEquals("c", cache.get(hash(c)))
    }
}
