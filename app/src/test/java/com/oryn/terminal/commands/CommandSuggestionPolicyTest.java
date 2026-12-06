package com.oryn.terminal.commands;

import java.time.LocalDate;
import org.junit.Test;

import static org.junit.Assert.*;

public final class CommandSuggestionPolicyTest {
    @Test public void searchStartsAfterTypingAndPrefersWorkspace() {
        var policy = new CommandSuggestionPolicy();
        policy.record("notes", "git log --oneline", 0);
        policy.record("notes", "git log --oneline", 0);
        policy.record("notes", "git log --oneline", 0);
        policy.record("terminal", "git status", 0);
        policy.record("terminal", "git status", 0);
        assertNull(policy.suggest("terminal", ""));
        assertNull(policy.suggest("terminal", "git status"));
        assertEquals("git status", policy.suggest("terminal", "gi"));
        assertEquals("git log --oneline", policy.suggest("new-project", "gi"));
    }

    @Test public void failedExecutionCanBeLearnedButSuccessWinsAtEqualFrequency() {
        var policy = new CommandSuggestionPolicy();
        policy.record("test", "pytest -q", 0);
        policy.record("test", "pytest -q", 0);
        policy.record("test", "pytest tests", 1);
        policy.record("test", "pytest tests", 1);
        assertEquals("pytest -q", policy.suggest("test", "py"));
        assertEquals("pytest tests", policy.suggest("test", "pytest t"));
    }

    @Test public void ignoresPrivateSensitiveAndMultilineInput() {
        var policy = new CommandSuggestionPolicy();
        for (String line : new String[] {
                " curl example.org", "echo first\necho last", "SECRET_KEY=x mytool",
                "curl --header 'Authorization: Bearer synthetic'", "sshpass -p fake ssh user@host",
                "git clone https://user:password@example.org/repo", "history -s git status",
                "echo good\u001b[0m", "echo abcdefghijklmnopqrstuvwxyz1234567890"
        }) {
            assertFalse(line, policy.record("test", line, 0));
        }
        assertNull(policy.suggest("test", "g"));
        assertTrue(policy.record("test", "git status", 0));
        assertNull(policy.suggest("test", "git"));
        assertTrue(policy.record("test", "git status", 0));
        assertEquals("git status", policy.suggest("test", "git"));
        policy.clear();
        assertNull(policy.suggest("test", "git"));
    }

    @Test public void weeklyOfferWaitsForSundayAndIsNotRepeated() {
        LocalDate enabled = LocalDate.of(2026, 12, 3);
        assertNull(CommandSuggestionPolicy.dueWeek(enabled, enabled, null, true));
        LocalDate sunday = enabled.plusDays(3);
        assertEquals(sunday, CommandSuggestionPolicy.dueWeek(sunday, enabled, null, true));
        assertEquals(sunday, CommandSuggestionPolicy.dueWeek(sunday.plusDays(1), enabled, null, true));
        assertNull(CommandSuggestionPolicy.dueWeek(sunday.plusDays(1), enabled, sunday, true));
        assertNull(CommandSuggestionPolicy.dueWeek(sunday, enabled, null, false));
    }
}
