package com.termux.terminal;

/** Exercise the same bounded transcript used by the terminal SELECT button. */
public final class SelectionPaddingTest extends TerminalTestCase {
    public void testSelectionOmitsEmptyScreenRowsAroundCommandButRetainsInternalFormatting() {
        withTerminalSized(32, 24);
        enterString("\r\nklyro ~ $ echo KLYRO_ OK\r\n\r\n  KLYRO_ OK");
        TerminalBuffer.TranscriptText selected = mTerminal.getScreen().getTranscriptTail(4096);
        assertEquals("klyro ~ $ echo KLYRO_ OK\n\n  KLYRO_ OK", selected.text);
        assertFalse(selected.truncated);
    }

    public void testPaddingCannotConsumeSmallBudgetBeforeLatestOutput() {
        withTerminalSized(40, 20);
        enterString("alpha\r\nbeta");
        TerminalBuffer.TranscriptText selected = mTerminal.getScreen().getTranscriptTail(12);
        assertEquals("alpha\nbeta", selected.text);
        assertFalse(selected.truncated);
    }

    public void testAnEmptyGridHasNoSelectableText() {
        withTerminalSized(40, 20);
        TerminalBuffer.TranscriptText selected = mTerminal.getScreen().getTranscriptTail(12);
        assertEquals("", selected.text);
        assertFalse(selected.truncated);
    }

    public void testWrappedOutputPreservesInteriorSpacesAndUnicode() {
        withTerminalSized(6, 12);
        enterString("ab    cd\u754c");
        assertEquals("ab    cd\u754c", mTerminal.getScreen().getTranscriptTail(1024).text);
    }
}
