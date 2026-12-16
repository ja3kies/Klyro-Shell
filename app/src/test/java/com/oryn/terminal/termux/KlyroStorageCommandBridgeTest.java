package com.oryn.terminal.termux;

import org.junit.Test;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import static org.junit.Assert.*;

public class KlyroStorageCommandBridgeTest {
    @Test(timeout = 10000) public void interruptedHelperReleasesOnlyItsOwnPendingRequest() throws Exception {
        Path home = Files.createTempDirectory("klyro-storage-cancel");
        Path script = home.resolve("helper.sh");
        Files.write(script, KlyroStorageCommandBridge.helperScript().getBytes(StandardCharsets.UTF_8));
        ProcessBuilder builder = new ProcessBuilder("bash", script.toString());
        builder.environment().put("HOME", home.toString());
        Process helper = builder.start();
        Path request = home.resolve(".klyro-control/storage.request");
        try {
            long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(3);
            while (!Files.exists(request) && System.nanoTime() < deadline) Thread.sleep(10);
            assertTrue("Helper did not publish its request", Files.exists(request));
            helper.destroy();
            assertTrue(helper.waitFor(3, java.util.concurrent.TimeUnit.SECONDS));
            assertFalse("Interrupted helper stranded its request", Files.exists(request));
        } finally {
            if (helper.isAlive()) helper.destroyForcibly();
            Files.deleteIfExists(request);
            Files.deleteIfExists(home.resolve(".klyro-control"));
            Files.deleteIfExists(script);
            Files.deleteIfExists(home);
        }
    }

    @Test(timeout = 20000) public void defaultSharedAndFolderFlagsAllOpenTheScopedPicker() throws Exception {
        for (String mode : new String[] {"", "--shared", "--folder"}) {
            Path home = Files.createTempDirectory("klyro-storage-mode");
            Path script = home.resolve("helper.sh");
            Files.write(script, KlyroStorageCommandBridge.helperScript().getBytes(StandardCharsets.UTF_8));
            ProcessBuilder builder = mode.isEmpty()
                    ? new ProcessBuilder("bash", script.toString())
                    : new ProcessBuilder("bash", script.toString(), mode);
            builder.environment().put("HOME", home.toString());
            builder.redirectErrorStream(true);
            Process helper = builder.start();
            try {
                KlyroStorageCommandBridge bridge = new KlyroStorageCommandBridge(home.toFile());
                String request = null;
                long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(4);
                while (request == null && System.nanoTime() < deadline) {
                    request = bridge.poll();
                    if (request == null) Thread.sleep(25);
                }
                assertNotNull("No request for " + mode, request);
                assertTrue("Plain token expected for " + mode + ": " + request,
                        request.matches("[0-9]{1,12}-[0-9]{1,6}-[0-9]{1,6}"));
                bridge.finish(request, "OK");
                assertTrue(helper.waitFor(4, java.util.concurrent.TimeUnit.SECONDS));
                assertEquals(0, helper.exitValue());
            } finally {
                if (helper.isAlive()) helper.destroyForcibly();
                try (java.util.stream.Stream<Path> walk = Files.walk(home)) {
                    walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                        try { Files.deleteIfExists(p); } catch (IOException ignored) {}
                    });
                }
            }
        }
    }

    @Test public void consumesRequestOnceAndReturnsStatus() throws Exception {
        Path home = Files.createTempDirectory("klyro-home");
        try {
            KlyroStorageCommandBridge bridge = new KlyroStorageCommandBridge(home.toFile());
            assertNull(bridge.poll());
            Path request = home.resolve(".klyro-control/storage.request");
            String token = "1234-234-456";
            Files.write(request, (token + "\n").getBytes(StandardCharsets.UTF_8));
            assertEquals(token, bridge.poll());
            assertNull(bridge.poll());
            bridge.finish(token, "OK");
            String response = new String(Files.readAllBytes(
                    home.resolve(".klyro-control/storage.response." + token)),
                    StandardCharsets.UTF_8);
            assertEquals("OK\n", response);
        } finally {
            try (java.util.stream.Stream<Path> walk = Files.walk(home)) {
                walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                    try { Files.deleteIfExists(p); } catch (IOException ignored) {}
                });
            }
        }
    }

    @Test public void legacySharedPrefixIsAcceptedAsPlainToken() throws Exception {
        Path home = Files.createTempDirectory("klyro-shared");
        KlyroStorageCommandBridge bridge = new KlyroStorageCommandBridge(home.toFile());
        assertNull(bridge.poll());
        Path control = home.resolve(".klyro-control");
        Path request = control.resolve("storage.request");
        // Helpers installed by older builds still prefix requests; poll strips it.
        Files.write(request, "shared:123-4-5\n".getBytes(StandardCharsets.UTF_8));
        assertEquals("123-4-5", bridge.poll());
        assertNull(bridge.poll());
        bridge.finish("123-4-5", "OK");
        assertEquals("OK\n", new String(Files.readAllBytes(control.resolve("storage.response.123-4-5")),
                StandardCharsets.UTF_8));
        Files.write(request, "shared:../../path\n".getBytes(StandardCharsets.UTF_8));
        assertNull(bridge.poll());
    }

    @Test public void rejectsUntrustedTokensAndStatuses() throws Exception {
        Path home = Files.createTempDirectory("klyro-home");
        try {
            KlyroStorageCommandBridge bridge = new KlyroStorageCommandBridge(home.toFile());
            try {
                bridge.finish("../../escape", "OK");
                fail("unsafe token accepted");
            } catch (IOException expected) {}
            try {
                bridge.finish("123-4-5", "PATH=/data/data/secret");
                fail("unsafe status accepted");
            } catch (IOException expected) {}
            try {
                bridge.finish("123-4-5", "SHARED_OK");
                fail("obsolete shared status accepted");
            } catch (IOException expected) {}
            assertNull(bridge.poll()); // Creates the private control directory.
            Path request = home.resolve(".klyro-control/storage.request");
            Files.write(request, "../../escape\n".getBytes(StandardCharsets.UTF_8));
            assertNull(bridge.poll());
        } finally {
            try (java.util.stream.Stream<Path> walk = Files.walk(home)) {
                walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                    try { Files.deleteIfExists(p); } catch (IOException ignored) {}
                });
            }
        }
    }

    @Test public void abandonedRequestsAreReclaimedWithoutDeletingActiveWrites() throws Exception {
        Path home = Files.createTempDirectory("klyro-stale-storage");
        try {
            KlyroStorageCommandBridge bridge = new KlyroStorageCommandBridge(home.toFile());
            assertNull(bridge.poll());
            Path request = home.resolve(".klyro-control/storage.request");
            Files.write(request, new byte[0]);
            assertNull("An in-progress write must be left alone", bridge.poll());
            assertTrue(Files.exists(request));

            Files.setLastModifiedTime(request, java.nio.file.attribute.FileTime.fromMillis(
                    System.currentTimeMillis() - 10_000));
            assertNull(bridge.poll());
            assertFalse("Interrupted empty writes must not block new requests", Files.exists(request));

            Files.write(request, "../../escape\n".getBytes(StandardCharsets.UTF_8));
            Files.setLastModifiedTime(request, java.nio.file.attribute.FileTime.fromMillis(
                    System.currentTimeMillis() - 10_000));
            assertNull(bridge.poll());
            assertFalse("Malformed requests must not remain forever", Files.exists(request));

            Files.write(request, new byte[81]);
            Files.setLastModifiedTime(request, java.nio.file.attribute.FileTime.fromMillis(
                    System.currentTimeMillis() - 10_000));
            assertNull(bridge.poll());
            assertFalse("Oversized requests must be recoverable", Files.exists(request));

            Files.write(request, "1234-234-456\n".getBytes(StandardCharsets.UTF_8));
            Files.setLastModifiedTime(request, java.nio.file.attribute.FileTime.fromMillis(
                    System.currentTimeMillis() - 240_000));
            assertNull("Expired helper must not open an unsolicited picker", bridge.poll());
            assertFalse(Files.exists(request));
        } finally {
            try (java.util.stream.Stream<Path> walk = Files.walk(home)) {
                walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                    try { Files.deleteIfExists(p); } catch (IOException ignored) {}
                });
            }
        }
    }

    @Test public void rejectsSymlinkControlDirectory() throws Exception {
        Path home = Files.createTempDirectory("klyro-home");
        Path external = Files.createTempDirectory("klyro-external");
        try {
            Files.createSymbolicLink(home.resolve(".klyro-control"), external);
            try {
                new KlyroStorageCommandBridge(home.toFile()).poll();
                fail("linked control directory accepted");
            } catch (IOException expected) {}
        } finally {
            Files.deleteIfExists(home.resolve(".klyro-control"));
            Files.deleteIfExists(home);
            Files.deleteIfExists(external);
        }
    }

    @Test public void installsNamespacedExecutableWithoutOverwritingCustomScript() throws Exception {
        Path prefix = Files.createTempDirectory("klyro-prefix");
        Path bin = Files.createDirectory(prefix.resolve("bin"));
        Path target = bin.resolve("klyro-setup-storage");
        try {
            KlyroStorageCommandBridge.installHelper(prefix.toFile());
            assertTrue(Files.isExecutable(target));
            String script = new String(Files.readAllBytes(target), StandardCharsets.UTF_8);
            assertTrue(script.contains("KLYRO_STORAGE_BRIDGE_V1"));
            assertTrue(script.contains("storage.request"));
            assertFalse(script.contains("rm -rf"));
            assertTrue(script.contains("240; i++"));
            Files.write(target, "#!/bin/sh\n# user custom\n".getBytes(StandardCharsets.UTF_8));
            KlyroStorageCommandBridge.installHelper(prefix.toFile());
            assertTrue(new String(Files.readAllBytes(target), StandardCharsets.UTF_8).contains("# user custom"));
        } finally {
            Files.deleteIfExists(target);
            Files.deleteIfExists(bin);
            Files.deleteIfExists(prefix);
        }
    }

    @Test public void onlyGeneratedBashProfilesAreAugmentedOnce() {
        String generated = "# Klyro Shell profile\n";
        String augmented = KlyroStorageCommandBridge.augmentGeneratedProfile(generated);
        assertTrue(augmented.contains("termux-setup-storage()"));
        assertEquals(augmented, KlyroStorageCommandBridge.augmentGeneratedProfile(augmented));
        assertEquals("custom bashrc\n",
                KlyroStorageCommandBridge.augmentGeneratedProfile("custom bashrc\n"));
    }
}
