package com.oryn.terminal

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KlyroFileImportDeviceTest {
    @Test fun androidAppSandboxImportsAndPreservesAnExistingArchive() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = Files.createTempDirectory(context.cacheDir.toPath(), "klyro-import-").toFile()
        try {
            val destination = File(root, "imports")
            val firstBytes = byteArrayOf(0x50, 0x4b, 3, 4)
            val secondBytes = byteArrayOf(0x50, 0x4b, 5, 6)
            val first = KlyroFileSafety.importFile(destination, "archive.zip",
                { ByteArrayInputStream(firstBytes) })!!
            val second = KlyroFileSafety.importFile(destination, "archive.zip",
                { ByteArrayInputStream(secondBytes) })!!
            assertArrayEquals(firstBytes, first.readBytes())
            assertArrayEquals(secondBytes, second.readBytes())
            assertEquals(setOf("archive.zip", "1_archive.zip"), destination.list()!!.toSet())
        } finally { root.deleteRecursively() }
    }
}
