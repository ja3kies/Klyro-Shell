package com.oryn.terminal.termux;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;

import static org.junit.Assert.*;

public class MagiskRuntimeLocatorTest {
    @Rule public final TemporaryFolder tmp = new TemporaryFolder();

    @Test public void prefersModernDebugRamdiskAndValidatesMagiskApplets() throws Exception {
        File root = tmp.newFolder("filesystem");
        File debugRamdisk = new File(root, "debug_ramdisk");
        createMagiskRuntime(debugRamdisk);
        createMagiskRuntime(new File(root, "sbin"));
        createMagiskRuntime(new File(new File(root, "dev"), "random-magisk-runtime"));

        assertEquals(debugRamdisk.getCanonicalPath(), MagiskRuntimeLocator.findMagiskTmp(root));
    }

    @Test public void fallsBackToLegacySbinWhenDebugRamdiskIsMissing() throws Exception {
        File root = tmp.newFolder("filesystem");
        File sbin = new File(root, "sbin");
        createMagiskRuntime(sbin);

        assertEquals(sbin.getCanonicalPath(), MagiskRuntimeLocator.findMagiskTmp(root));
    }

    @Test public void discoversRandomMagiskRuntimeUnderDev() throws Exception {
        File root = tmp.newFolder("filesystem");
        File runtime = new File(new File(root, "dev"), "magisk_tmp_7f31");
        createMagiskRuntime(runtime);

        assertEquals(runtime.getCanonicalPath(), MagiskRuntimeLocator.findMagiskTmp(root));
    }

    @Test public void ignoresUnrelatedDevDirectories() throws Exception {
        File root = tmp.newFolder("filesystem");
        File unrelated = new File(new File(root, "dev"), "block");
        Files.createDirectories(unrelated.toPath());
        marker(new File(unrelated, "magisk"), true);
        marker(new File(unrelated, "su"), true);

        assertNull(MagiskRuntimeLocator.findMagiskTmp(root));
    }

    @Test public void resolvesSystemSuAliasToItsMagiskRuntime() throws Exception {
        File root = tmp.newFolder("filesystem");
        File runtime = new File(root, "debug_ramdisk");
        createMagiskRuntime(runtime);
        File systemBin = new File(root, "system/bin");
        Files.createDirectories(systemBin.toPath());
        Files.createSymbolicLink(new File(systemBin, "su").toPath(),
                new File(runtime, "su").toPath());

        assertEquals(runtime.getCanonicalPath(), MagiskRuntimeLocator.findMagiskTmp(root));
    }

    @Test public void ignoresUnrelatedSystemSuExecutable() throws Exception {
        File root = tmp.newFolder("filesystem");
        File systemBin = new File(root, "system/bin");
        Files.createDirectories(systemBin.toPath());
        marker(new File(systemBin, "su"), true);

        assertNull(MagiskRuntimeLocator.findMagiskTmp(root));
    }

    @Test public void rejectsIncompleteOrNonExecutableMagiskRuntime() throws Exception {
        File root = tmp.newFolder("filesystem");
        File debugRamdisk = new File(root, "debug_ramdisk");
        Files.createDirectories(new File(debugRamdisk, ".magisk").toPath());
        marker(new File(debugRamdisk, "magisk"), false);
        marker(new File(debugRamdisk, "su"), false);

        assertNull(MagiskRuntimeLocator.findMagiskTmp(root));
    }

    private static void createMagiskRuntime(File directory) throws Exception {
        Files.createDirectories(new File(directory, ".magisk").toPath());
        marker(new File(directory, "magisk"), true);
        marker(new File(directory, "su"), true);
    }

    private static void marker(File file, boolean executable) throws Exception {
        Files.write(file.toPath(), new byte[]{1});
        if (executable) assertTrue(file.setExecutable(true));
    }
}
