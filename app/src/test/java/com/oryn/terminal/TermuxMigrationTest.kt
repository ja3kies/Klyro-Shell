package com.oryn.terminal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class TermuxMigrationTest {

    @Test
    fun import_tar_skipsTraversalAndLinks_andImportsSafeFile() {
        val root = Files.createTempDirectory("klyro-mig").toFile()
        try {
            val tar = tar(
                tarEntry("home/ok.txt", "hello".toByteArray(), type = '0'),
                tarEntry("../evil.txt", "bad".toByteArray(), type = '0'),
                tarEntry("/abs.txt", "bad".toByteArray(), type = '0'),
                tarEntry("home/link", byteArrayOf(), type = '2', linkName = "/etc/passwd"),
                tarEntry("home/hard", byteArrayOf(), type = '1', linkName = "ok.txt"),
                tarEntry("home/dev", byteArrayOf(), type = '3'),
                tarEntry("home/.ssh/config", "Host *".toByteArray(), type = '0'),
            )
            val report = TermuxMigration.importArchive(ByteArrayInputStream(tar), "backup.tar", root)
            assertTrue(File(root, "ok.txt").isFile)
            assertEquals("hello", File(root, "ok.txt").readText())
            assertTrue(File(root, ".ssh/config").isFile)
            assertFalse(File(root, "../evil.txt").exists())
            assertFalse(File(root.parentFile, "evil.txt").exists())
            assertFalse(File(root, "abs.txt").exists())
            assertFalse(File(root, "link").exists())
            assertFalse(File(root, "hard").exists())
            assertFalse(File(root, "dev").exists())
            assertEquals(2, report.importedFiles)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun import_tar_doesNotOverwriteExistingFile() {
        val root = Files.createTempDirectory("klyro-mig").toFile()
        try {
            File(root, "keep.txt").writeText("original")
            val tar = tar(tarEntry("home/keep.txt", "new".toByteArray(), type = '0'))
            TermuxMigration.importArchive(ByteArrayInputStream(tar), "backup.tar", root)
            assertEquals("original", File(root, "keep.txt").readText())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun import_zip_skipsTraversalAndSymlink() {
        val root = Files.createTempDirectory("klyro-mig").toFile()
        try {
            val archive = zipBytes { zos ->
                addZipEntry(zos, "home/ok.sh", "#!/bin/sh\necho hi\n".toByteArray())
                addZipEntry(zos, "../evil.txt", "bad".toByteArray())
                addZipSymlink(zos, "home/link", "/etc/passwd")
            }
            val report = TermuxMigration.importArchive(ByteArrayInputStream(archive), "backup.zip", root)
            assertTrue(File(root, "ok.sh").isFile)
            // Must never escape root and must never create a symlink.
            assertFalse(File(root.parentFile, "evil.txt").exists())
            val link = File(root, "link").toPath()
            assertFalse(Files.isSymbolicLink(link))
            // If platform preserved unix attrs, entry is skipped; otherwise it may be imported as a plain file.
            assertTrue(report.importedFiles >= 1)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test(expected = java.io.IOException::class)
    fun import_tar_rejectsMalformedSize() {
        val root = Files.createTempDirectory("klyro-mig").toFile()
        try {
            val block = ByteArray(512)
            writeString(block, 0, 100, "home/bad.txt")
            writeString(block, 100, 8, "0000644")
            writeString(block, 124, 12, "999999999999") // malformed/overflow octal
            block[156] = '0'.code.toByte()
            writeString(block, 257, 6, "ustar\u0000")
            writeString(block, 263, 2, "00")
            for (i in 148 until 156) block[i] = ' '.code.toByte()
            var sum = 0; for (b in block) sum += (b.toInt() and 0xff)
            val chk = sum.toString(8).padStart(6, '0') + "\u0000 "
            writeString(block, 148, 8, chk)
            val out = ByteArrayOutputStream()
            out.write(block)
            out.write(ByteArray(512))
            out.write(ByteArray(1024))
            TermuxMigration.importArchive(ByteArrayInputStream(out.toByteArray()), "bad.tar", root)
        } finally {
            root.deleteRecursively()
        }
    }

    private fun tar(vararg entries: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        entries.forEach { out.write(it) }
        out.write(ByteArray(1024)) // end marker
        return out.toByteArray()
    }

    private fun tarEntry(name: String, data: ByteArray, type: Char, linkName: String = "", mode: Int = 0x1A4): ByteArray {
        val block = ByteArray(512)
        writeString(block, 0, 100, name)
        writeOctal(block, 100, 8, mode.toLong())
        writeOctal(block, 108, 8, 1000)
        writeOctal(block, 116, 8, 1000)
        writeOctal(block, 124, 12, data.size.toLong())
        writeOctal(block, 136, 12, 0)
        for (i in 148 until 156) block[i] = ' '.code.toByte()
        block[156] = type.code.toByte()
        writeString(block, 157, 100, linkName)
        writeString(block, 257, 6, "ustar\u0000")
        writeString(block, 263, 2, "00")
        var sum = 0
        for (b in block) sum += (b.toInt() and 0xff)
        val chk = sum.toString(8).padStart(6, '0') + "\u0000 "
        writeString(block, 148, 8, chk)
        val out = ByteArrayOutputStream()
        out.write(block)
        out.write(data)
        val pad = (512 - (data.size % 512)) % 512
        if (pad > 0) out.write(ByteArray(pad))
        return out.toByteArray()
    }

    private fun zipBytes(build: (ZipOutputStream) -> Unit): ByteArray {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zos -> build(zos) }
        return bos.toByteArray()
    }

    private fun addZipEntry(zos: ZipOutputStream, name: String, data: ByteArray) {
        val e = ZipEntry(name)
        zos.putNextEntry(e)
        zos.write(data)
        zos.closeEntry()
    }

    private fun addZipSymlink(zos: ZipOutputStream, name: String, target: String) {
        val e = ZipEntry(name)
        runCatching {
            e.javaClass.getMethod("setExternalAttributes", Long::class.javaPrimitiveType).invoke(e, (0xA1FFL shl 16))
        }
        zos.putNextEntry(e)
        zos.write(target.toByteArray())
        zos.closeEntry()
    }

    private fun writeString(buf: ByteArray, off: Int, len: Int, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        for (i in 0 until minOf(bytes.size, len)) buf[off + i] = bytes[i]
    }

    private fun writeOctal(buf: ByteArray, off: Int, len: Int, value: Long) {
        val s = value.toString(8)
        val padded = s.padStart(len - 1, '0') + "\u0000"
        writeString(buf, off, len, padded)
    }
}
