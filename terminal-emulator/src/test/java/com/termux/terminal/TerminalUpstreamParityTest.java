package com.termux.terminal;

import junit.framework.TestCase;

import static android.view.KeyEvent.KEYCODE_PAGE_DOWN;
import static android.view.KeyEvent.KEYCODE_PAGE_UP;

public final class TerminalUpstreamParityTest extends TestCase {

    public void testTerminalCapabilityQueriesReturnCorrectPageKeys() {
        assertEquals("\033[5~", KeyHandler.getCodeFromTermcap("kP", false, false));
        assertEquals("\033[6~", KeyHandler.getCodeFromTermcap("kN", false, false));
    }

    public void testPageKeysTransmitModifiersAndPreservePlainKeys() {
        assertEquals("\033[5~", KeyHandler.getCode(KEYCODE_PAGE_UP, 0, false, false));
        assertEquals("\033[6~", KeyHandler.getCode(KEYCODE_PAGE_DOWN, 0, false, false));
        assertEquals("\033[5;5~", KeyHandler.getCode(KEYCODE_PAGE_UP,
                KeyHandler.KEYMOD_CTRL, false, false));
        assertEquals("\033[6;4~", KeyHandler.getCode(KEYCODE_PAGE_DOWN,
                KeyHandler.KEYMOD_SHIFT | KeyHandler.KEYMOD_ALT, false, false));
    }

    public void testClearToRightEdgeDropsWrapButPartialAndNonBlankWritesDoNot() {
        TerminalBuffer buffer = new TerminalBuffer(8, 8, 3);
        buffer.setLineWrap(0);
        buffer.setLineWrap(1);
        buffer.setLineWrap(2);

        buffer.blockSet(2, 0, 3, 1, ' ', TextStyle.NORMAL);
        assertTrue(buffer.getLineWrap(0));
        buffer.blockSet(2, 0, 6, 1, 'x', TextStyle.NORMAL);
        assertTrue(buffer.getLineWrap(0));
        buffer.blockSet(8, 0, 0, 1, ' ', TextStyle.NORMAL);
        assertTrue(buffer.getLineWrap(0));

        buffer.blockSet(2, 0, 6, 2, ' ', TextStyle.NORMAL);
        assertFalse(buffer.getLineWrap(0));
        assertFalse(buffer.getLineWrap(1));
        assertTrue(buffer.getLineWrap(2));
    }
}
