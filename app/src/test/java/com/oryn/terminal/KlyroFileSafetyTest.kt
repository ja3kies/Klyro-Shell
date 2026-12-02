package com.oryn.terminal

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardOpenOption.TRUNCATE_EXISTING
import java.nio.file.StandardOpenOption.WRITE
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Test

class KlyroFileSafetyTest {
    @Test fun namesAreNormalizedWithoutTraversal() {
        assertEquals("danger.txt", KlyroFileSafety.safeName("../danger.txt"))
        assertEquals("danger.txt", KlyroFileSafety.safeName("C:\\temp\\danger.txt"))
        assertEquals("imported-file", KlyroFileSafety.safeName("..."))
        assertEquals("a b.txt", KlyroFileSafety.safeName("a b.txt"))
        assertEquals(".gitignore", KlyroFileSafety.safeName(".gitignore"))
        assertEquals("café 😀.txt", KlyroFileSafety.safeName("café 😀.txt"))
        assertEquals("bad_name.txt", KlyroFileSafety.safeName("bad\u202ename.txt"))
        assertFalse(KlyroFileSafety.safeName("x".repeat(79) + "😀").last().isHighSurrogate())
        assertEquals(80, KlyroFileSafety.safeName("x".repeat(180)).length)
    }

    @Test fun boundedCollisionsAndExistingLinksNotReused() {
        val dir = Files.createTempDirectory("klyro-test-").toFile()
        try {
            File(dir, "safe.txt").writeText("do not overwrite")
            assertEquals("1_safe.txt",
                KlyroFileSafety.availableName(dir, "safe.txt").name)
        } finally {
            dir.listFiles()?.forEach { it.delete() }
            dir.delete()
        }
    }

    @Test fun destinationRejectsSymlinks() {
        val dir = Files.createTempDirectory("klyro-dir-")
        val link = dir.resolve("alias")
        try {
            Files.createSymbolicLink(link, dir)
            try {
                KlyroFileSafety.verifyDestination(link.toFile())
                fail("must reject symlink")
            } catch (expected: IOException) {
                assertTrue(expected.message!!.contains("symbolic link"))
            }
        } finally {
            Files.deleteIfExists(link)
            Files.deleteIfExists(dir)
        }
    }

    @Test fun exportRejectsSymlinkAndOutsidePrivateHome() {
        val home = Files.createTempDirectory("klyro-home-")
        val outside = Files.createTempFile("klyro-other-", ".txt")
        val dir = home.resolve("imports")
        Files.createDirectories(dir)
        val link = dir.resolve("klyro-export.txt")
        try {
            Files.write(outside, "secret".toByteArray())
            Files.createSymbolicLink(link, outside)
            try {
                KlyroFileSafety.verifyExportSource(home.toFile(), link.toFile())
                fail("must not export through symlink")
            } catch (expected: IOException) {
                assertTrue(expected.message!!.contains("private"))
            }
            try {
                KlyroFileSafety.verifyExportSource(home.toFile(), outside.toFile())
                fail("must not export outside home")
            } catch (expected: IOException) {
                assertTrue(expected.message!!.contains("private"))
            }
        } finally {
            Files.deleteIfExists(link)
            Files.deleteIfExists(dir)
            Files.deleteIfExists(home)
            Files.deleteIfExists(outside)
        }
    }

    @Test fun exportSelectsArbitraryPrivateFilesAndRejectsTraversal() {
        val home = Files.createTempDirectory("klyro-export-").toFile()
        val project = File(home, "project é").apply { mkdir() }
        val source = File(project, "archive 😀.zip").apply { writeBytes(byteArrayOf(0, 1, 2, 3)) }
        try {
            assertEquals(source, KlyroFileSafety.exportFile(home, "project é/archive 😀.zip"))
            for (path in listOf("../outside", "/etc/passwd", "", "invalid\u0000name")) {
                try {
                    KlyroFileSafety.exportFile(home, path)
                    fail("Unsafe export path accepted: $path")
                } catch (expected: IOException) { }
            }
        } finally { source.delete(); project.delete(); home.delete() }
    }

    @Test fun streamingCopyPreservesDataAndCapsSize() {
        val data = "é\n".toByteArray(Charsets.UTF_8)
        val output = ByteArrayOutputStream()
        assertEquals(data.size.toLong(),
            KlyroFileSafety.copyLimited(ByteArrayInputStream(data), output))
        assertArrayEquals(data, output.toByteArray())
        try {
            KlyroFileSafety.copyLimited(
                ByteArrayInputStream(ByteArray(KlyroFileSafety.MAX_FILE_BYTES.toInt() + 1)),
                ByteArrayOutputStream())
            fail("must enforce file size")
        } catch (expected: IOException) {
            assertTrue(expected.message!!.contains("32 MiB"))
        }
    }

    @Test fun invalidAndOversizeSourcesNeverOpenDestination() {
        val home = Files.createTempDirectory("klyro-export-").toFile()
        try {
            RandomAccessFile(File(home, "too-large.zip"), "rw").use {
                it.setLength(KlyroFileSafety.MAX_FILE_BYTES + 1)
            }
            for (path in listOf("missing.zip", "too-large.zip")) {
                assertThrows(KlyroFileSafety.InvalidExportSource::class.java) {
                    KlyroFileSafety.exportTo(home, path, { error("Destination opened for ${path}") })
                }
            }
        } finally {
            home.deleteRecursively()
        }
    }

    @Test fun replacingAnExistingDocumentLeavesOnlyTheExportedBytes() {
        val home = Files.createTempDirectory("klyro-export-").toFile()
        val destination = Files.createTempFile("klyro-document-", ".bin")
        try {
            for (payload in listOf(byteArrayOf(42, 0), byteArrayOf())) {
                File(home, "source").writeBytes(payload)
                Files.write(destination, byteArrayOf(1, 2, 3, 4, 5))
                KlyroFileSafety.exportTo(home, "source", { mode ->
                    // A seekable provider may start at offset zero without truncating for "w".
                    when (mode) {
                        "wt" -> Files.newOutputStream(destination, WRITE, TRUNCATE_EXISTING)
                        "w" -> Files.newOutputStream(destination, WRITE)
                        else -> error("Unsupported mode: $mode")
                    }
                })
                assertArrayEquals(payload, Files.readAllBytes(destination))
            }
        } finally {
            Files.deleteIfExists(destination)
            home.deleteRecursively()
        }
    }

    @Test fun cancelledExportNeverOpensDestination() {
        val home = Files.createTempDirectory("klyro-export-").toFile()
        try {
            File(home, "source").writeText("data")
            var checks = 0
            assertThrows(CancellationException::class.java) {
                KlyroFileSafety.exportTo(home, "source", { error("Destination opened after cancellation") }) {
                    if (++checks == 2) throw CancellationException()
                }
            }
        } finally {
            home.deleteRecursively()
        }
    }

    @Test fun exportReportsProviderCloseFailureEvenIfAllBytesWereWritten() {
        val home = Files.createTempDirectory("klyro-export-").toFile()
        try {
            val data = byteArrayOf(0, 1, -1, 2)
            File(home, "source").writeBytes(data)
            val closeError = IOException("provider could not finish the write")
            val output = object : ByteArrayOutputStream() {
                override fun close() = throw closeError
            }
            val error = assertThrows(IOException::class.java) {
                KlyroFileSafety.exportTo(home, "source", { output })
            }
            assertSame(closeError, error)
            assertArrayEquals(data, output.toByteArray())
        } finally {
            home.deleteRecursively()
        }
    }

    @Test fun importAndExportRejectAnIntermediateSymlinkEvenWhenItPointsInsideHome() {
        val home = Files.createTempDirectory("klyro-safety-").toFile()
        try {
            val target = File(home, "real").apply { mkdir() }
            val direct = File(target, "safe.txt").apply { writeText("data") }
            Files.createSymbolicLink(File(home, "alias").toPath(), target.toPath())
            assertEquals(direct, KlyroFileSafety.exportFile(home, "real/safe.txt"))
            assertThrows(KlyroFileSafety.InvalidExportSource::class.java) {
                KlyroFileSafety.exportFile(home, "alias/safe.txt")
            }
            assertThrows(IOException::class.java) {
                KlyroFileSafety.verifyDestination(File(home, "alias/imports"), home)
            }
            assertFalse(File(target, "imports").exists())
            KlyroFileSafety.verifyDestination(File(home, "real/imports"), home)
            assertTrue(File(target, "imports").isDirectory)
        } finally {
            Files.deleteIfExists(File(home, "alias").toPath())
            home.deleteRecursively()
        }
    }
}
