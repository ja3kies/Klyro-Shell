package com.oryn.terminal.ui;

import com.termux.terminal.TerminalEmulator;
import org.junit.Test;

import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/** Exercise the production emulator with a live, isolated Readline process on a Linux PTY. */
public class TerminalClearBashPtyTest {
    @Test public void clearDuringAnUnsubmittedCommandPreservesReadlineAndCanRearm() throws Exception {
        assumeTrue(new File("/usr/bin/script").canExecute() && new File("/bin/bash").canExecute());
        ProcessBuilder builder = new ProcessBuilder("/usr/bin/script", "-qefc",
                "exec env PS1='KLYRO> ' /bin/bash --noprofile --norc -i", "/dev/null").redirectErrorStream(true);
        builder.environment().put("PROMPT_COMMAND", "");
        builder.environment().put("INPUTRC", "/dev/null");
        builder.environment().put("HISTFILE", "/dev/null");
        builder.environment().put("TERM", "xterm-256color");
        TerminalDisplayActionsTest.Output sink = new TerminalDisplayActionsTest.Output();
        TerminalEmulator emulator = new TerminalEmulator(sink, 80, 6, 100, null);
        Process child = builder.start();
        try {
            receive(child, emulator, "KLYRO>");
            assertFalse(TerminalDisplayActions.hasClearableHistory(emulator));
            send(child, "test -t 0 && seq 20\n");
            receive(child, emulator, "20\nKLYRO>");
            send(child, "echo RESULT:$((6");
            receive(child, emulator, "KLYRO> echo RESULT:$((6");
            assertTrue(TerminalDisplayActions.hasClearableHistory(emulator));
            String visible = screen(emulator);
            int row = emulator.getCursorRow(), column = emulator.getCursorCol();
            assertEquals(TerminalDisplayActions.ClearResult.SCROLLBACK_ONLY,
                    TerminalDisplayActions.clearEmulator(emulator));
            assertFalse(TerminalDisplayActions.hasClearableHistory(emulator));
            assertEquals(visible, screen(emulator));
            assertEquals(row, emulator.getCursorRow());
            assertEquals(column, emulator.getCursorCol());
            assertEquals(0, sink.input.size());
            send(child, "*7))\n");
            receive(child, emulator, "RESULT:42\nKLYRO>");
            send(child, "seq 35\n");
            receive(child, emulator, "35\nKLYRO>");
            assertTrue(TerminalDisplayActions.hasClearableHistory(emulator));
            send(child, "exit\n");
            assertTrue(child.waitFor(5, TimeUnit.SECONDS));
            assertEquals(0, child.exitValue());
        } finally {
            child.destroyForcibly();
            child.waitFor(5, TimeUnit.SECONDS);
        }
    }

    private static String screen(TerminalEmulator e) {
        return e.getScreen().getSelectedText(0, 0, e.mColumns - 1, e.mRows - 1, false, false);
    }

    private static void send(Process child, String input) throws Exception {
        child.getOutputStream().write(input.getBytes(StandardCharsets.UTF_8));
        child.getOutputStream().flush();
    }

    private static void receive(Process child, TerminalEmulator e, String expected) throws Exception {
        InputStream input = child.getInputStream();
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        byte[] bytes = new byte[4096];
        while (System.nanoTime() < end) {
            int available = input.available();
            if (available == 0) { Thread.sleep(10); continue; }
            int count = input.read(bytes, 0, Math.min(bytes.length, available));
            if (count < 0) break;
            e.append(bytes, count);
            if (screen(e).contains(expected)) return;
        }
        fail("Timed out waiting for " + expected + " on isolated PTY: " + screen(e));
    }
}
