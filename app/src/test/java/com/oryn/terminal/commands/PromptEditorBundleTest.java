package com.oryn.terminal.commands;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

public class PromptEditorBundleTest {
    @Rule public TemporaryFolder root = new TemporaryFolder();

    @Test public void extractsTheSignedAssetAndPreservesItsLicense() throws Exception {
        byte[] bytes = readAsset();
        Path staged = root.getRoot().toPath().resolve("editor");
        PromptEditorBundle.extract(new ByteArrayInputStream(bytes), staged);
        assertEquals(1462774, Files.size(staged.resolve("ble.sh")));
        assertTrue(Files.isRegularFile(staged.resolve("lib/core-complete.sh")));
        assertTrue(readUtf8(staged.resolve("licenses/LICENSE.md")).contains("K. Murase"));
        assertThrows(IOException.class, () -> PromptEditorBundle.extract(new ByteArrayInputStream(bytes), staged));
    }

    @Test public void doesNotWriteAnythingForCorruptOrTruncatedAssets() throws Exception {
        byte[] bytes = readAsset();
        byte[] truncated = java.util.Arrays.copyOf(bytes, bytes.length - 1);
        bytes[100] ^= 1;
        Path staged = root.getRoot().toPath().resolve("editor");
        assertThrows(IOException.class, () -> PromptEditorBundle.extract(new ByteArrayInputStream(bytes), staged));
        assertThrows(IOException.class, () -> PromptEditorBundle.extract(new ByteArrayInputStream(truncated), staged));
        assertFalse(Files.exists(staged));
    }

    private static byte[] readAsset() throws IOException {
        Path path = Path.of("src/main/assets", PromptEditorBundle.ASSET);
        if (!Files.isRegularFile(path)) path = Path.of("app/src/main/assets", PromptEditorBundle.ASSET);
        return Files.readAllBytes(path);
    }

    private static String readUtf8(java.nio.file.Path path) throws java.io.IOException {
        return new String(Files.readAllBytes(path), java.nio.charset.StandardCharsets.UTF_8);
    }
}
