package com.oryn.terminal.workspace;

import static org.junit.Assert.*;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public final class KopaProjectBackupTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    private static InputStream stream(byte[] bytes) { return new ByteArrayInputStream(bytes); }

    private Path create(String name) throws IOException {
        return temp.newFolder(name).toPath().toRealPath();
    }

    private static List<String> children(Path root) throws IOException {
        try (Stream<Path> paths = Files.list(root)) {
            return paths.map(p -> p.getFileName().toString()).sorted().collect(Collectors.toList());
        }
    }

    @Test public void reviewedSubtreeRoundTripsTextAndNeverTouchesOtherProjects() throws Exception {
        Path home = create("home");
        Path cache = create("cache");
        Path restores = create("restores");
        Path selected = Files.createDirectories(home.resolve("projects/Démo/src"));
        byte[] source = ("a".repeat(8191) + "é\r\n" + "漢").getBytes(StandardCharsets.UTF_8);
        Files.write(selected.resolve("Main.kt"), source);
        Files.write(selected.resolve("Empty.md"), new byte[0]);
        Files.write(Files.createDirectories(home.resolve("projects/Sibling")).resolve("Other.kt"), source);
        Files.write(selected.resolve(".env"), source);
        Files.write(selected.resolve("access-token.txt"), source);
        Files.write(selected.resolve("unsafe.so"), source);
        Files.write(Files.createDirectories(selected.resolve("build")).resolve("Built.kt"), source);
        Path unrelated = Files.write(home.resolve("private.txt"), source);
        Files.createSymbolicLink(selected.resolve("Link.kt"), unrelated);
        Files.createSymbolicLink(selected.resolve("outside"), home);
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        KopaProjectBackup.Preview outgoing = KopaProjectBackup.exportProject(home, "Démo/src", cache, buffer);
        assertEquals(2, outgoing.files.size());
        assertEquals(source.length, outgoing.bytes);
        assertEquals(6, outgoing.skippedEntries);
        KopaProjectBackup.Preview review = KopaProjectBackup.preview(stream(buffer.toByteArray()));
        assertEquals(0, children(restores).size());
        Path result = KopaProjectBackup.restore(stream(buffer.toByteArray()), review, cache, restores, "Démo copied");
        assertArrayEquals(source, Files.readAllBytes(result.resolve("Main.kt")));
        assertEquals(Arrays.asList("Empty.md", "Main.kt"), children(result));
        assertArrayEquals(source, Files.readAllBytes(selected.resolve("Main.kt")));
        assertTrue(children(cache).isEmpty());
    }

    @Test public void refusesTraversalLinkedProjectsAndLinkedParentsWithoutWriting() throws Exception {
        Path home = create("home");
        Path cache = create("cache");
        Path outside = create("outside");
        Files.createDirectory(home.resolve("projects"));
        Files.createSymbolicLink(home.resolve("projects/alias"), outside);
        Files.write(outside.resolve("NotYours.kt"), "private".getBytes(StandardCharsets.UTF_8));
        for (String selection : Arrays.asList("../outside", "/outside", "alias", "alias/code", ".ssh")) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            assertThrows(IOException.class, () -> KopaProjectBackup.exportProject(home, selection, cache, output));
            assertEquals(0, output.size());
            assertTrue(children(cache).isEmpty());
        }
    }

    @Test public void rejectsHostilePathsBeforeAWorkspaceCouldBeWritten() throws Exception {
        for (String path : Arrays.asList("../outside.txt", "/etc/data.txt", "a\\outside.txt", ".ssh/id_rsa.txt",
                "x/.git/inside.txt", "a/../inside.txt", "a//inside.txt", "a./inside.txt", "bad\u202E.txt",
                "secrets/plain.txt", "src/settings.json", "src/keystore.dat", "src/NUL.txt")) {
            byte[] archive = fabricated(1, new String[]{path}, new byte[][]{{'x'}}, new Long[]{1L});
            assertThrows(IOException.class, () -> KopaProjectBackup.preview(stream(archive)));
        }
        byte[] duplicate = fabricated(1, new String[]{"Code/One.kt", "code/Two.kt"},
                new byte[][]{{'x'}, {'y'}}, new Long[]{1L, 1L});
        assertThrows(IOException.class, () -> KopaProjectBackup.preview(stream(duplicate)));
        byte[] normalized = fabricated(1, new String[]{"é.txt", "e\u0301.txt"},
                new byte[][]{{'x'}, {'y'}}, new Long[]{1L, 1L});
        assertThrows(IOException.class, () -> KopaProjectBackup.preview(stream(normalized)));
        for (String[] entries : Arrays.asList(new String[]{"a.txt", "a.txt/b.txt"},
                new String[]{"a.txt/b.txt", "a.txt"})) {
            byte[] conflicting = fabricated(1, entries, new byte[][]{{'x'}, {'y'}}, new Long[]{1L, 1L});
            assertThrows(IOException.class, () -> KopaProjectBackup.preview(stream(conflicting)));
        }
    }

    @Test public void rejectsMissingReviewChangedDocumentsAndExistingTargets() throws Exception {
        Path cache = create("cache");
        Path restores = create("restores");
        byte[] good = file("README.md", new byte[]{'x'});
        KopaProjectBackup.Preview reviewed = KopaProjectBackup.preview(stream(good));
        byte[] changed = file("README.md", new byte[]{'y'});
        assertThrows(IOException.class, () -> KopaProjectBackup.restore(stream(good), null, cache, restores, "New"));
        assertThrows(IOException.class, () -> KopaProjectBackup.restore(stream(changed), reviewed, cache, restores, "New"));
        assertTrue(children(restores).isEmpty());
        Path target = Files.createDirectory(restores.resolve("New"));
        Files.write(target.resolve("README.md"), "original".getBytes(StandardCharsets.UTF_8));
        assertThrows(IOException.class, () -> KopaProjectBackup.restore(stream(good), reviewed, cache, restores, "New"));
        assertEquals("original", new String(Files.readAllBytes(target.resolve("README.md")), StandardCharsets.UTF_8));
        assertEquals(Arrays.asList("New"), children(restores));
        assertTrue(children(cache).isEmpty());
    }

    @Test public void rejectsCorruptTrailingTruncatedAndBinaryPayloadsAndCleansStaging() throws Exception {
        Path cache = create("cache");
        Path restores = create("restores");
        byte[] good = file("README.md", new byte[]{'x'});
        KopaProjectBackup.Preview reviewed = KopaProjectBackup.preview(stream(good));
        byte[] corrupted = good.clone();
        corrupted[corrupted.length - 1] = 'y';
        for (byte[] bytes : Arrays.asList(corrupted, Arrays.copyOf(good, good.length - 1), Arrays.copyOf(good, good.length + 1))) {
            assertThrows(IOException.class, () -> KopaProjectBackup.preview(stream(bytes)));
            assertThrows(IOException.class, () -> KopaProjectBackup.restore(stream(bytes), reviewed, cache, restores, "New"));
        }
        for (byte[] binary : Arrays.asList(new byte[]{1, 0, 'e'}, new byte[]{(byte) 0xC3})) {
            byte[] disguised = file("Text.txt", binary);
            assertThrows(IOException.class, () -> KopaProjectBackup.preview(stream(disguised)));
        }
        assertTrue(children(restores).isEmpty());
        assertTrue(children(cache).isEmpty());
    }

    @Test public void preservesAConflictingLinkAndRejectsAnUnsafeRestoreRoot() throws Exception {
        Path cache = create("cache");
        Path restores = create("restores");
        Path outside = create("external");
        Files.createSymbolicLink(restores.resolve("New"), outside);
        Path fakeRoot = restores.resolve("Alias");
        Files.createSymbolicLink(fakeRoot, outside);
        byte[] archive = file("README.md", new byte[]{'x'});
        KopaProjectBackup.Preview reviewed = KopaProjectBackup.preview(stream(archive));
        assertThrows(IOException.class, () -> KopaProjectBackup.restore(stream(archive), reviewed, cache, restores, "New"));
        assertThrows(IOException.class, () -> KopaProjectBackup.restore(stream(archive), reviewed, cache, fakeRoot, "No"));
        assertTrue(Files.isSymbolicLink(restores.resolve("New")));
        assertTrue(children(outside).isEmpty());
        assertTrue(children(cache).isEmpty());
    }

    @Test public void rejectsUnknownVersionsAndDeclaredByteQuotasBeforeReadingPayload() throws Exception {
        assertThrows(IOException.class, () -> KopaProjectBackup.preview(stream(
                fabricated(999, new String[]{"One.txt"}, new byte[][]{{'x'}}, new Long[]{1L}))));
        assertThrows(IOException.class, () -> KopaProjectBackup.preview(stream(
                fabricated(1, new String[]{"One.txt"}, new byte[][]{{'x'}}, new Long[]{Long.MAX_VALUE}))));
        long limit = 32L * 1024 * 1024;
        assertThrows(IOException.class, () -> KopaProjectBackup.preview(stream(
                fabricated(1, new String[]{"A.txt", "B.txt", "C.txt", "D.txt", "E.txt"},
                        new byte[][]{{},{},{},{},{}}, new Long[]{limit,limit,limit,limit,limit}))));
    }

    @Test public void androidSourcesRoundTripButAreNotACompleteWrapperBackup() throws Exception {
        Path home = create("home");
        Path cache = create("cache");
        Path restores = create("restores");
        Path project = Files.createDirectories(home.resolve("projects/Demo"));
        Files.write(project.resolve("settings.gradle.kts"), "include(\":app\")".getBytes(StandardCharsets.UTF_8));
        Path java = Files.createDirectories(project.resolve("app/src/main/java/demo"));
        byte[] source = "package demo; class App {}".getBytes(StandardCharsets.UTF_8);
        Files.write(java.resolve("App.java"), source);
        Path manifest = Files.write(project.resolve("app/src/main/AndroidManifest.xml"),
                "<manifest />".getBytes(StandardCharsets.UTF_8));
        Path res = Files.createDirectories(project.resolve("app/src/main/res/values-b+fr+CA"));
        byte[] strings = "<resources><string name=\"app_name\">Démo</string></resources>".getBytes(StandardCharsets.UTF_8);
        Files.write(res.resolve("strings.xml"), strings);
        Path wrapper = Files.createDirectories(project.resolve("gradle/wrapper"));
        byte[] catalog = "[versions]\nkotlin = \"2.1.0\"".getBytes(StandardCharsets.UTF_8);
        Files.write(wrapper.getParent().resolve("libs.versions.toml"), catalog);
        Files.write(project.resolve("private.xml"), strings);
        Files.write(wrapper.resolve("gradle-wrapper.properties"), "# checked-in config".getBytes(StandardCharsets.UTF_8));
        Files.write(wrapper.resolve("gradle-wrapper.jar"), new byte[]{'P', 'K'});
        Files.write(project.resolve("gradlew"), "#!/bin/sh".getBytes(StandardCharsets.UTF_8));

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        KopaProjectBackup.Preview outgoing = KopaProjectBackup.exportProject(home, "Demo", cache, output);
        assertEquals(4, outgoing.skippedEntries);
        KopaProjectBackup.Preview reviewed = KopaProjectBackup.preview(stream(output.toByteArray()));
        assertEquals(outgoing.skippedEntries, reviewed.skippedEntries);
        assertEquals(5, reviewed.files.size());
        Path result = KopaProjectBackup.restore(stream(output.toByteArray()), reviewed, cache, restores, "Demo");
        assertArrayEquals(source, Files.readAllBytes(result.resolve("app/src/main/java/demo/App.java")));
        assertArrayEquals(Files.readAllBytes(manifest), Files.readAllBytes(result.resolve("app/src/main/AndroidManifest.xml")));
        assertArrayEquals(strings, Files.readAllBytes(result.resolve("app/src/main/res/values-b+fr+CA/strings.xml")));
        assertArrayEquals(catalog, Files.readAllBytes(result.resolve("gradle/libs.versions.toml")));
        assertFalse(Files.exists(result.resolve("gradle/wrapper/gradle-wrapper.jar")));
        assertFalse(Files.exists(result.resolve("gradle/wrapper/gradle-wrapper.properties")));
        assertFalse(Files.exists(result.resolve("private.xml")));
        assertFalse(Files.exists(result.resolve("gradlew")));
        assertTrue(Files.exists(manifest));
        assertTrue(children(cache).isEmpty());
    }

    @Test public void newPathsRequireV2AndV1RemainsReadable() throws Exception {
        byte[] content = {'x'};
        String path = "app/src/main/AndroidManifest.xml";
        assertThrows(IOException.class, () -> KopaProjectBackup.preview(stream(file(path, content))));
        byte[] v2 = fabricated(2, new String[]{path}, new byte[][]{content}, new Long[]{1L});
        assertEquals(path, KopaProjectBackup.preview(stream(v2)).files.get(0).path);
        byte[] old = file("README.md", content);
        assertEquals("README.md", KopaProjectBackup.preview(stream(old)).files.get(0).path);
        byte[] unknown = fabricated(3, new String[]{"README.md"}, new byte[][]{content}, new Long[]{1L});
        assertThrows(IOException.class, () -> KopaProjectBackup.preview(stream(unknown)));
    }

    @Test public void destinationWriteFailureDoesNotChangeTheSourceAndCleansStaging() throws Exception {
        Path home = create("home");
        Path cache = create("cache");
        byte[] original = new byte[16384];
        Arrays.fill(original, (byte) 'a');
        Path dir = Files.createDirectories(home.resolve("projects/Demo"));
        Path source = Files.write(dir.resolve("Main.kt"), original);
        ByteArrayOutputStream partial = new ByteArrayOutputStream();
        OutputStream failingDestination = new OutputStream() {
            @Override public void write(int value) throws IOException {
                if (partial.size() == 4096) throw new IOException("Destination full");
                partial.write(value);
            }
        };
        IOException failure = assertThrows(IOException.class,
                () -> KopaProjectBackup.exportProject(home, "Demo", cache, failingDestination));
        assertEquals("Destination full", failure.getMessage());
        assertEquals(4096, partial.size());
        try (InputStream truncated = stream(partial.toByteArray())) {
            assertThrows(IOException.class, () -> KopaProjectBackup.preview(truncated));
        }
        assertArrayEquals(original, Files.readAllBytes(source));
        assertTrue(children(cache).isEmpty());
    }

    private static byte[] file(String path, byte[] payload) throws Exception {
        return fabricated(1, new String[]{path}, new byte[][]{payload}, new Long[]{(long) payload.length});
    }

    private static byte[] fabricated(int version, String[] paths, byte[][] payloads, Long[] sizes) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeUTF("KOPA-PROJECT");
        out.writeInt(version);
        out.writeUTF("Original");
        out.writeInt(0);
        out.writeInt(paths.length);
        for (int i = 0; i < paths.length; i++) {
            out.writeUTF(paths[i]);
            out.writeLong(sizes[i]);
            out.write(MessageDigest.getInstance("SHA-256").digest(payloads[i]));
        }
        for (byte[] data : payloads) out.write(data);
        out.flush();
        return bytes.toByteArray();
    }
}
