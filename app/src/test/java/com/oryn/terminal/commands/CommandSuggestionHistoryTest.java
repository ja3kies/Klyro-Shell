package com.oryn.terminal.commands;

import java.nio.file.Files;
import java.time.LocalDate;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

public class CommandSuggestionHistoryTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();
    private static final LocalDate SUNDAY = LocalDate.of(2026, 12, 6);

    @Test public void disabledByDefaultAndRestoresAggregatedCounts() throws Exception {
        var path = tmp.getRoot().toPath();
        var history = new CommandSuggestionHistory(path);
        assertFalse(history.recordConfirmed("project", "git status", 0));
        assertNull(history.suggest("project", "git s"));
        history.setEnabled(true, SUNDAY);
        assertTrue(history.recordConfirmed("project", "git status", 0));
        assertTrue(history.recordConfirmed("project", "git status", 1));
        assertFalse(history.recordConfirmed("project", "curl --token test-secret", 0));
        assertEquals("git status", new CommandSuggestionHistory(path).suggest("project", "git s"));
        assertNull(new CommandSuggestionHistory(path).suggest("project", "curl"));
    }

    @Test public void pauseHidesAndDoesNotLearnUntilResumed() throws Exception {
        var history = new CommandSuggestionHistory(tmp.getRoot().toPath());
        history.setEnabled(true, SUNDAY);
        history.recordConfirmed(null, "git status", 0);
        history.recordConfirmed(null, "git status", 0);
        history.setPrivate(true);
        assertNull(history.suggest(null, "git s"));
        assertFalse(history.recordConfirmed(null, "printf hidden", 0));
        assertFalse(history.recordConfirmed(null, "printf hidden", 0));
        assertFalse(history.offerReview(SUNDAY));
        history = new CommandSuggestionHistory(tmp.getRoot().toPath());
        assertNull(history.suggest(null, "git s"));
        assertFalse(history.recordConfirmed(null, "printf hidden", 0));
        history.setPrivate(false);
        assertNull(history.suggest(null, "printf"));
        assertEquals("git status", history.suggest(null, "git s"));
    }

    @Test public void offersOnlyOnceAndClearsOnlySuggestionStore() throws Exception {
        var path = tmp.getRoot().toPath();
        writeUtf8(path.resolve(".bash_history"), "user bash entry");
        var history = new CommandSuggestionHistory(path);
        history.setEnabled(true, SUNDAY);
        assertFalse(history.offerReview(SUNDAY));
        history.recordConfirmed(null, "git status", 0);
        history.recordConfirmed(null, "git status", 0);
        assertTrue(history.offerReview(SUNDAY));
        var reloaded = new CommandSuggestionHistory(path);
        assertFalse(reloaded.offerReview(SUNDAY.plusDays(1)));
        assertTrue(reloaded.offerReview(SUNDAY.plusWeeks(1)));
        reloaded.clear();
        assertNull(new CommandSuggestionHistory(path).suggest(null, "git s"));
        assertEquals("user bash entry", readUtf8(path.resolve(".bash_history")));
    }

    @Test public void failedPrivacySaveStillStopsTheCurrentProcess() throws Exception {
        var path = tmp.getRoot().toPath();
        var history = new CommandSuggestionHistory(path);
        history.setEnabled(true, SUNDAY);
        history.recordConfirmed(null, "git status", 0);
        history.recordConfirmed(null, "git status", 0);
        var target = path.resolve("command-suggestions-v1");
        Files.delete(target);
        Files.createDirectory(target);
        assertThrows(java.io.IOException.class, () -> history.setPrivate(true));
        assertNull(history.suggest(null, "git s"));
        assertFalse(history.recordConfirmed(null, "printf hidden", 0));
    }

    @Test public void dropsAnUncommittedSnapshotAfterRestart() throws Exception {
        var path = tmp.getRoot().toPath();
        var staged = path.resolve("command-suggestions-v1.new");
        writeUtf8(staged, "uncertain data from interrupted save");
        var history = new CommandSuggestionHistory(path);
        assertFalse(Files.exists(staged));
        assertNull(history.suggest(null, "git s"));
    }

    @Test public void corruptStoreFailsClosed() throws Exception {
        var path = tmp.getRoot().toPath();
        writeUtf8(path.resolve("command-suggestions-v1"), "not a valid snapshot");
        var history = new CommandSuggestionHistory(path);
        assertFalse(history.recordConfirmed(null, "git status", 0));
        assertNull(history.suggest(null, "git s"));
    }

    private static java.nio.file.Path writeUtf8(java.nio.file.Path path, String value) throws java.io.IOException {
        return Files.write(path, value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static String readUtf8(java.nio.file.Path path) throws java.io.IOException {
        return new String(Files.readAllBytes(path), java.nio.charset.StandardCharsets.UTF_8);
    }
}
