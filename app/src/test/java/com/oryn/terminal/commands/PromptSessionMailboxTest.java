package com.oryn.terminal.commands;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

public class PromptSessionMailboxTest {
    @Rule public TemporaryFolder root = new TemporaryFolder();

    @Test public void delayedAndCrossSessionEventsCannotRepopulateClearedSuggestions() throws Exception {
        Path folder = root.getRoot().toPath();
        var history = new CommandSuggestionHistory(folder);
        history.setEnabled(true, LocalDate.of(2026, 12, 6));
        try (var first = new PromptSessionMailbox(folder, "A", history);
             var second = new PromptSessionMailbox(folder, "B", history)) {
            String epoch = snapshot(first).get(0);
            record(second, epoch, "ls -lah", false);
            record(first, epoch, "ls -lah", true);
            record(first, epoch, "ls -lah", true);
            assertEquals("ls -lah", snapshot(first).get(2));
            assertEquals(List.of(), snapshot(second).subList(2, snapshot(second).size()));
            second.refresh();
            assertEquals("ls -lah", snapshot(second).get(2));

            history.clear();
            first.invalidate();
            second.invalidate();
            assertEquals(2, snapshot(first).size());
            record(first, epoch, "ls -lah", false);
            assertFalse(first.consume());
            history.setPrivate(true);
            second.invalidate();
            assertEquals(List.of("-"), snapshot(second));
        }
    }

    @Test public void neverFollowsLinkedEventOrReadsAnUnboundedRecord() throws Exception {
        Path folder = root.getRoot().toPath();
        var history = new CommandSuggestionHistory(folder);
        history.setEnabled(true, LocalDate.of(2026, 12, 6));
        try (var box = new PromptSessionMailbox(folder, "A", history)) {
            Path untouched = writeUtf8(folder.resolve("untouched"), "untouched");
            Files.createSymbolicLink(box.directory.resolve(PromptSessionMailbox.EVENT), untouched);
            assertFalse(box.consume());
            assertEquals("untouched", readUtf8(untouched));

            writeUtf8(box.directory.resolve(PromptSessionMailbox.EVENT),
                    snapshot(box).get(0) + "\n0\n" + "a".repeat(9000) + "\n");
            assertFalse(box.consume());
            assertEquals(2, snapshot(box).size());
        }
    }

    private static List<String> snapshot(PromptSessionMailbox box) throws Exception {
        return Files.readAllLines(box.directory.resolve(PromptSessionMailbox.SNAPSHOT));
    }

    private static void record(PromptSessionMailbox box, String epoch, String line, boolean expected) throws Exception {
        writeUtf8(box.directory.resolve(PromptSessionMailbox.EVENT), epoch + "\n2\n" + line + "\n");
        assertEquals(expected, box.consume());
    }

    private static java.nio.file.Path writeUtf8(java.nio.file.Path path, String value) throws java.io.IOException {
        return Files.write(path, value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static String readUtf8(java.nio.file.Path path) throws java.io.IOException {
        return new String(Files.readAllBytes(path), java.nio.charset.StandardCharsets.UTF_8);
    }
}
