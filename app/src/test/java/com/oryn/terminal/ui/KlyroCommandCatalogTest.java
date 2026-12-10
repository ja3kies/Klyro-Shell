package com.oryn.terminal.ui;

import org.junit.Test;
import java.util.HashSet;
import java.util.Set;
import static org.junit.Assert.*;

public class KlyroCommandCatalogTest {
    @Test public void searchFindsShellAndPackageCommands() {
        assertEquals("pwd", KlyroCommandCatalog.search("pwd").get(0).command);
        assertEquals("pkg install", KlyroCommandCatalog.search("pkg install").get(0).command);
        assertEquals("termux-setup-storage",
                KlyroCommandCatalog.search("setup-storage").get(0).command);
        assertEquals("klyro-info", KlyroCommandCatalog.safeInsertion(
                KlyroCommandCatalog.search("termux-info").get(0)));
    }

    @Test public void noDuplicateCommandsOrInjectedNewlines() {
        Set<String> unique = new HashSet<>();
        for (KlyroCommandCatalog.Entry entry : KlyroCommandCatalog.all()) {
            assertTrue("duplicate command " + entry.command, unique.add(entry.command));
            assertEquals(entry.insertable, !KlyroCommandCatalog.safeInsertion(entry).isEmpty());
            assertFalse(KlyroCommandCatalog.safeInsertion(entry).contains("\n"));
            assertFalse(KlyroCommandCatalog.safeInsertion(entry).contains("\r"));
        }
    }

    @Test public void storageUsesNamespacedKlyroBridgeWithoutImplicitExecution() {
        KlyroCommandCatalog.Entry storage = KlyroCommandCatalog.search("termux-setup-storage").get(0);
        assertTrue(storage.insertable);
        assertEquals("klyro-setup-storage", KlyroCommandCatalog.safeInsertion(storage));
        assertTrue(storage.note.contains("Without arguments or with --shared, requests Android shared storage permission"));
        assertTrue(storage.note.contains("--shared"));
        assertTrue(storage.note.contains("--folder"));
        assertTrue(storage.note.contains("No command is run until you press Enter."));
        assertFalse(storage.insertion.contains("\n"));
    }

    @Test public void exitAndUpgradeOnlyInsertWithoutEnter() {
        assertEquals("exit", KlyroCommandCatalog.safeInsertion(KlyroCommandCatalog.search("exit").get(0)));
        assertEquals("pkg upgrade",
                KlyroCommandCatalog.safeInsertion(KlyroCommandCatalog.search("pkg upgrade").get(0)));
        assertTrue(KlyroCommandCatalog.search("pkg upgrade").get(0).caution);
    }

    @Test public void installedStateChecksPrivatePrefixOnly() throws Exception {
        java.nio.file.Path root = java.nio.file.Files.createTempDirectory("klyro-catalog-test");
        java.nio.file.Path bin = java.nio.file.Files.createDirectory(root.resolve("bin"));
        try {
            java.nio.file.Files.createFile(bin.resolve("pkg"));
            KlyroCommandCatalog.Entry pkg = KlyroCommandCatalog.search("pkg upgrade").get(0);
            KlyroCommandCatalog.Entry git = KlyroCommandCatalog.search("git status").get(0);
            KlyroCommandCatalog.Entry pwd = KlyroCommandCatalog.search("pwd").get(0);
            KlyroCommandCatalog.Entry storage = KlyroCommandCatalog.search("setup-storage").get(0);
            assertTrue(KlyroCommandCatalog.isInstalled(pkg, root.toFile()));
            assertFalse(KlyroCommandCatalog.isInstalled(git, root.toFile()));
            assertTrue(KlyroCommandCatalog.isInstalled(pwd, root.toFile()));
            assertFalse(KlyroCommandCatalog.isInstalled(storage, root.toFile()));
            java.nio.file.Files.createFile(bin.resolve("klyro-setup-storage"));
            assertTrue(KlyroCommandCatalog.isInstalled(storage, root.toFile()));
            assertFalse(KlyroCommandCatalog.isInstalled(pkg, null));
        } finally {
            java.nio.file.Files.deleteIfExists(bin.resolve("pkg"));
            java.nio.file.Files.deleteIfExists(bin.resolve("klyro-setup-storage"));
            java.nio.file.Files.deleteIfExists(bin);
            java.nio.file.Files.deleteIfExists(root);
        }
    }

    @Test public void boundedQueriesAndCategories() {
        assertTrue(KlyroCommandCatalog.search("nonexistent-xyz").isEmpty());
        assertTrue(KlyroCommandCatalog.search("x".repeat(97)).isEmpty());
        assertFalse(KlyroCommandCatalog.search("bash built-ins").isEmpty());
    }

    @Test public void commandAvailabilityRejectsDirectoriesAndDanglingLinks() throws Exception {
        java.nio.file.Path root = java.nio.file.Files.createTempDirectory("klyro-catalog-invalid");
        java.nio.file.Path bin = java.nio.file.Files.createDirectory(root.resolve("bin"));
        java.nio.file.Path pkg = bin.resolve("pkg");
        KlyroCommandCatalog.Entry entry = KlyroCommandCatalog.search("pkg upgrade").get(0);
        try {
            java.nio.file.Files.createDirectory(pkg);
            assertFalse(KlyroCommandCatalog.isInstalled(entry, root.toFile()));
            java.nio.file.Files.delete(pkg);
            java.nio.file.Files.createSymbolicLink(pkg, bin.resolve("missing-target"));
            assertFalse(KlyroCommandCatalog.isInstalled(entry, root.toFile()));
            java.nio.file.Files.createFile(bin.resolve("missing-target"));
            assertTrue(KlyroCommandCatalog.isInstalled(entry, root.toFile()));
        } finally {
            java.nio.file.Files.deleteIfExists(pkg);
            java.nio.file.Files.deleteIfExists(bin.resolve("missing-target"));
            java.nio.file.Files.deleteIfExists(bin);
            java.nio.file.Files.deleteIfExists(root);
        }
    }

    @Test public void commandSearchCountsUnicodeCodePointsConsistently() {
        String emoji = "\uD83D\uDD27";
        String query = emoji.repeat(KlyroCommandSearch.MAX_QUERY_LENGTH);
        assertTrue(KlyroCommandSearch.matches(query, query, ""));
        assertFalse(KlyroCommandSearch.matches(query + emoji, query + emoji, ""));
    }

    @Test public void searchAcceptsUnicodeWordSeparators() {
        assertTrue(KlyroCommandSearch.matches("git\u00a0status", "git status", ""));
        assertTrue(KlyroCommandSearch.matches("git\u202fstatus", "git status", ""));
        assertTrue(KlyroCommandSearch.matches("\u2003\u00a0", "pwd", ""));
        assertEquals("git status", KlyroCommandCatalog.search("git\u00a0status").get(0).command);
    }

    @Test public void oversizedBlankQueriesDoNotBypassTheBudget() {
        String query = " ".repeat(KlyroCommandSearch.MAX_QUERY_LENGTH + 1);
        assertFalse(KlyroCommandSearch.matches(query, "pwd", ""));
        assertTrue(KlyroCommandCatalog.search(query).isEmpty());
    }
}
