package com.oryn.terminal.ssh;

import static org.junit.Assert.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Arrays;
import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;

public class KopaSshProfileTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    @Test public void makesLiteralOpenSshArgumentsAndKeepsInteractiveHostVerification() {
        KopaSshProfile value = KopaSshProfile.create("Office", "host.example", "operator", "2222", "office_ed25519");
        assertArrayEquals(new String[]{"-F", "/dev/null", "-o", "StrictHostKeyChecking=ask", "-o",
            "UserKnownHostsFile=/private-home/.ssh/known_hosts /private-home/.ssh/known_hosts2", "-p", "2222",
            "-l", "operator", "-o", "IdentitiesOnly=yes", "-i", "/private-home/.ssh/office_ed25519",
            "--", "host.example"}, value.arguments("/private-home"));
        assertArrayEquals(new String[]{"-F", "/dev/null", "-o", "StrictHostKeyChecking=ask", "-o",
            "UserKnownHostsFile=/private-home/.ssh/known_hosts /private-home/.ssh/known_hosts2", "-p", "22",
            "-l", "operator", "--", "2001:db8::1"},
            KopaSshProfile.create("Lab", "[2001:db8::1]", "operator", "22", null).arguments("/private-home"));
    }

    @Test public void rejectsOptionsCommandsAndOutOfRangeValues() {
        for (String host : Arrays.asList("-V", "name;echo", "ssh://example.org", "user@example.org", "x y",
                "example.org\n", "localhost:22", "255.0.0.999", "2001:db8::zz", "fe80::1%wlan0")) {
            assertThrows(host, IllegalArgumentException.class, () -> KopaSshProfile.create("Lab", host, "u", "22", null));
        }
        for (String name : Arrays.asList("../key", ".","../../a", "path/key", "id.pub", "authorized_keys", "known_hosts", "config", "%h")) {
            assertThrows(name, IllegalArgumentException.class, () -> KopaSshProfile.create("Lab", "host", "u", "22", name));
        }
        assertThrows(IllegalArgumentException.class, () -> KopaSshProfile.create("Lab", "host", "-x", "22", null));
        assertThrows(IllegalArgumentException.class, () -> KopaSshProfile.create("Lab", "host", "u", "65536", null));
        assertThrows(IllegalArgumentException.class, () -> KopaSshProfile.create("Lab", "host", "u", "0", null));
    }

    @Test public void offersOnlyRegularPrivateRestrictedKeysAndRevalidatesChangedSelection() throws Exception {
        Path home = tmp.newFolder("private-home").toPath();
        Path outside = Files.createFile(tmp.getRoot().toPath().resolve("outside-key"),
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        Path ssh = Files.createDirectory(home.resolve(".ssh"));
        Path key = Files.createFile(ssh.resolve("office"), PosixFilePermissions.asFileAttribute(
                PosixFilePermissions.fromString("rw-------")));
        Files.write(key, new byte[]{1});
        Files.createFile(ssh.resolve("public.pub"));
        Files.createFile(ssh.resolve("unsafe"), PosixFilePermissions.asFileAttribute(
                PosixFilePermissions.fromString("rw-r--r--")));
        Files.write(ssh.resolve("unsafe"), new byte[]{1});
        Files.createSymbolicLink(ssh.resolve("alias"), outside);
        Files.createDirectory(ssh.resolve("folder"));
        assertEquals(Arrays.asList("office"), KopaSshProfile.privateKeyNames(home));
        assertTrue(KopaSshProfile.isPrivateKey(home, "office"));
        Files.setPosixFilePermissions(key, PosixFilePermissions.fromString("rw-r--r--"));
        assertFalse(KopaSshProfile.isPrivateKey(home, "office"));
        Files.move(ssh, home.resolve("stash"));
        Files.createSymbolicLink(ssh, home.resolve("stash"));
        assertTrue(KopaSshProfile.privateKeyNames(home).isEmpty());
    }
}
