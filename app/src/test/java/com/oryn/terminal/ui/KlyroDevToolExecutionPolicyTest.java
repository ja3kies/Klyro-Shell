package com.oryn.terminal.ui;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class KlyroDevToolExecutionPolicyTest {
    @Test public void queuesSingleLineCommandOnlyForCurrentReadyTerminal() {
        List<String> sent = new ArrayList<>();
        assertTrue(TerminalActionPolicy.runCommandIfCurrent(1L, 1L, true, "dev-maintain", text -> { sent.add(text); return true; }));
        assertEquals(1, sent.size());
        assertEquals("dev-maintain", sent.get(0));
    }

    @Test public void rejectsStaleSessionUnavailablePromptAndInjectionTransport() {
        List<String> sent = new ArrayList<>();
        java.util.function.Predicate<String> submit = text -> { sent.add(text); return true; };
        assertFalse(TerminalActionPolicy.runCommandIfCurrent(1L, 2L, true, "x", submit));
        assertFalse(TerminalActionPolicy.runCommandIfCurrent(1L, 1L, false, "x", submit));
        assertFalse(TerminalActionPolicy.runCommandIfCurrent(null, 1L, true, "x", submit));
        assertFalse(TerminalActionPolicy.runCommandIfCurrent(1L, 1L, true, "", submit));
        assertFalse(TerminalActionPolicy.runCommandIfCurrent(1L, 1L, true, "x\nrm", submit));
        assertFalse(TerminalActionPolicy.runCommandIfCurrent(1L, 1L, true, "x\rrm", submit));
        assertFalse(TerminalActionPolicy.runCommandIfCurrent(1L, 1L, true, "x\tfoo", submit));
        assertFalse(TerminalActionPolicy.runCommandIfCurrent(1L, 1L, true, null, submit));
        assertTrue(sent.isEmpty());
    }

    @Test public void propagatesTerminalRejectionWithoutClaimingSuccess() {
        assertFalse(TerminalActionPolicy.runCommandIfCurrent(1L, 1L, true, "x", text -> false));
    }
}
