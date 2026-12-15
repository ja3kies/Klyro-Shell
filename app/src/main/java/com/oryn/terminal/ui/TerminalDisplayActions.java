package com.oryn.terminal.ui;

import com.termux.terminal.TerminalEmulator;
import com.termux.terminal.TerminalSession;

/** History is ours; the viewport, edit buffer and escape parser belong to the running program. */
public final class TerminalDisplayActions {
    private TerminalDisplayActions() {}
    public enum ClearResult { SCREEN_AND_SCROLLBACK, SCROLLBACK_ONLY, UNAVAILABLE }

    public static ClearResult clearSafely(TerminalSession session) {
        return clearSafely(session, false);
    }

    public static ClearResult clearSafely(TerminalSession session, boolean shellForeground) {
        if (session == null || !session.isRunning()) return ClearResult.UNAVAILABLE;
        return clearEmulator(session.getEmulator(), shellForeground);
    }

    static ClearResult clearEmulator(TerminalEmulator emulator) {
        return clearEmulator(emulator, false);
    }

    static ClearResult clearEmulator(TerminalEmulator emulator, boolean shellForeground) {
        if (emulator == null || emulator.isAlternateBufferActive()) return ClearResult.UNAVAILABLE;
        if (shellForeground) {
            emulator.clearDisplayKeepingCursorLine();
            return ClearResult.SCREEN_AND_SCROLLBACK;
        }
        // Never feed synthetic CSI into a parser that may be halfway through real PTY output.
        emulator.getScreen().clearTranscript();
        return ClearResult.SCROLLBACK_ONLY;
    }

    public static boolean clear(TerminalSession session) {
        return clearSafely(session) != ClearResult.UNAVAILABLE;
    }
}
