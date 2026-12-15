package com.oryn.terminal.commands;

import static org.junit.Assert.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class PromptHistoryEventTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test public void admissionDisabledByDefaultAndAfterPrivacyToggle() throws Exception {
        var history = new CommandSuggestionHistory(temp.getRoot().toPath());
        assertFalse(record(history, "2\ngit log\n"));
        history.setEnabled(true, LocalDate.of(2026, 12, 6));
        assertTrue(record(history, "2\ngit log\n"));
        assertTrue(record(history, "2\ngit log\n"));
        assertEquals("git log", history.suggest("Oryn", "git l"));
        history.setPrivate(true);
        assertFalse(record(history, "0\ngit log\n"));
        assertNull(history.suggest("Oryn", "git l"));
    }

    @Test public void protocolNeverLearnsFromMalformedOrSensitiveRecords() throws Exception {
        var history = new CommandSuggestionHistory(temp.getRoot().toPath());
        history.setEnabled(true, LocalDate.of(2026, 12, 6));
        for (String invalid : new String[] {
                "256\nls -l\n", "00\nls -l\n", "+0\nls -l\n", "0\nls -l", "0\n\n",
                "0\nls -l\nwhoami\n", "0\nprint\u001b[0m\n", "0\n echo hidden\n",
                "0\ncurl --header 'Authorization: secret'\n", "0\n" + "x".repeat(1025) + "\n"
        }) assertFalse(invalid, record(history, invalid));
        assertFalse(PromptHistoryEvent.record(history, "Oryn", new byte[] {'0', '\n', (byte) 0xc3, '\n'}));
        assertNull(history.suggest("Oryn", "ls"));
        assertTrue(record(history, "0\ncat résumé.txt\n"));
        assertTrue(record(history, "0\ncat résumé.txt\n"));
        assertEquals("cat résumé.txt", history.suggest("Oryn", "cat ré"));
    }

    private boolean record(CommandSuggestionHistory history, String text) throws Exception {
        return PromptHistoryEvent.record(history, "Oryn", text.getBytes(StandardCharsets.UTF_8));
    }
}
