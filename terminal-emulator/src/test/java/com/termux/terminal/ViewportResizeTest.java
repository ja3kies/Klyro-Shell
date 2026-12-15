package com.termux.terminal;

/** Real replay through the same emulator that the Android viewport uses. */
public final class ViewportResizeTest extends TerminalTestCase {
    private void rows() {
        for (int i = 0; i < 30; i++) enterString("ROW_" + i + " ABCDEFGHIJKLMN\r\n");
    }

    private String row(int y) {
        return mTerminal.getScreen().getSelectedText(0, y, mTerminal.mColumns - 1, y);
    }

    public void testHeightChangesKeepSameHistoryLine() {
        withTerminalSized(32, 8);
        rows();
        int anchor = -8;
        String old = row(anchor);
        mTerminal.resize(32, 12);
        int mapped = mTerminal.getScreen().mapViewportAfterResize(anchor);
        assertEquals(old, row(mapped));
        mTerminal.resize(32, 8);
        assertEquals(old, row(mTerminal.getScreen().mapViewportAfterResize(mapped)));
        assertEquals(0, mTerminal.getScreen().mapViewportAfterResize(0));
    }

    public void testLargeFontReflowMapsHistoricalContentInsteadOfKeepingAnIndex() {
        withTerminalSized(32, 8);
        rows();
        int anchor = -8;
        String prefix = row(anchor).substring(0, 7);
        mTerminal.resize(12, 8);
        int mapped = mTerminal.getScreen().mapViewportAfterResize(anchor);
        assertTrue(row(mapped).startsWith(prefix));
        mTerminal.resize(32, 8);
        assertTrue(row(mTerminal.getScreen().mapViewportAfterResize(mapped)).startsWith(prefix));
    }

    public void testSaturatedHistoryClampsToOldestRetainedRow() {
        withTerminalSized(32, 8);
        for (int i = 0; i < 2500; i++) enterString("ABCDEFGHIJKLMNOPQRSTUVWXYZ\r\n");
        int oldest = -mTerminal.getScreen().getActiveTranscriptRows();
        mTerminal.resize(12, 8);
        assertEquals(-mTerminal.getScreen().getActiveTranscriptRows(),
                mTerminal.getScreen().mapViewportAfterResize(oldest));
    }
}
