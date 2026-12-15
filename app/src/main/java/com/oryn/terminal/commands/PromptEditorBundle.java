package com.oryn.terminal.commands;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Verifies the pinned APK asset before unpacking it in a fresh app-owned staging directory. */
final class PromptEditorBundle {
    static final String ASSET = "prompt-editor/ble-1529427.zip";
    private static final String SHA256 = "5f11b181e006ca3c3d2102287ec86337137cf84416ef9a65c0940753420cada0";
    private static final int ARCHIVE_BYTES = 668710;
    private static final int ENTRY_COUNT = 22;
    private static final int EXTRACTED_BYTES = 2653167;

    private PromptEditorBundle() {}

    // Caller owns the private parent and may activate staging only on success.
    static void extract(InputStream asset, Path staging) throws IOException {
        Objects.requireNonNull(asset);
        byte[] raw = new byte[ARCHIVE_BYTES];
        var input = new DataInputStream(asset);
        input.readFully(raw);
        if (input.read() != -1 || !SHA256.equals(sha256(raw))) {
            throw new IOException("Prompt editor asset differs from the verified bundle");
        }
        Files.createDirectory(staging);
        Files.createDirectory(staging.resolve("lib"));
        Files.createDirectory(staging.resolve("licenses"));
        try (var zip = new ZipInputStream(new ByteArrayInputStream(raw))) {
            byte[] buffer = new byte[8192];
            int count = 0;
            int expanded = 0;
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null; zip.closeEntry()) {
                String name = entry.getName();
                if (entry.isDirectory() || ++count > ENTRY_COUNT ||
                        !(name.equals("ble.sh") || name.equals("licenses/LICENSE.md") ||
                                name.matches("lib/[a-z0-9._-]+\\.(?:sh|txt)"))) {
                    throw new IOException("Unexpected prompt editor entry");
                }
                try (var output = Files.newOutputStream(staging.resolve(name),
                        StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
                    for (int length; (length = zip.read(buffer)) != -1;) {
                        expanded += length;
                        if (expanded > EXTRACTED_BYTES) throw new IOException("Prompt editor asset exceeds its limit");
                        output.write(buffer, 0, length);
                    }
                }
            }
            if (count != ENTRY_COUNT || expanded != EXTRACTED_BYTES ||
                    !Files.isRegularFile(staging.resolve("ble.sh")) ||
                    !Files.isRegularFile(staging.resolve("lib/core-complete.sh")) ||
                    !Files.isRegularFile(staging.resolve("licenses/LICENSE.md"))) {
                throw new IOException("Incomplete prompt editor bundle");
            }
        }
    }

    private static String sha256(byte[] input) throws IOException {
        try {
            var result = new StringBuilder(64);
            for (byte b : MessageDigest.getInstance("SHA-256").digest(input)) {
                result.append(Character.forDigit((b & 0xFF) >>> 4, 16));
                result.append(Character.forDigit(b & 0xF, 16));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IOException("SHA-256 unavailable", e);
        }
    }
}
