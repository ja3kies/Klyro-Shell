package com.termux.terminal;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class LogicalLineHitTest {
    @Test public void joinsOnlySoftWrappedRowsAndFindsTheTappedCodeUnit() {
        TerminalBuffer buffer = new TerminalBuffer(16, 20, 4);
        put(buffer, 0, "go https://examp");
        put(buffer, 1, "le.test/x");
        put(buffer, 2, "another command");
        buffer.setLineWrap(0);
        TerminalBuffer.LogicalLineHit hit = buffer.getLogicalLineHit(2, 1);
        assertEquals("go https://example.test/x", hit.text);
        assertEquals('.', hit.text.charAt(hit.offset));
        assertEquals("another command", buffer.getLogicalLineHit(0, 2).text);
        assertNull(buffer.getLogicalLineHit(15, 1));
    }

    @Test public void mapsWideAndCombiningCellsWithoutCorrectingTheVisibleUrl() {
        TerminalBuffer buffer = new TerminalBuffer(32, 40, 4);
        buffer.setChar(0, 0, 0x754c, TextStyle.NORMAL); // two cells
        buffer.setChar(2, 0, 'e', TextStyle.NORMAL);
        buffer.setChar(2, 0, 0x0301, TextStyle.NORMAL); // combines with e
        String url = "https://example.test";
        for (int i = 0; i < url.length(); i++) buffer.setChar(4 + i, 0, url.charAt(i), TextStyle.NORMAL);
        TerminalBuffer.LogicalLineHit hit = buffer.getLogicalLineHit(4, 0);
        assertEquals(url, hit.text.substring(hit.offset));
        assertEquals(0, buffer.getLogicalLineHit(1, 0).offset);
    }

    @Test public void includesScrollbackAndRejectsOutOfBoundsOrHugeWrappedLines() {
        TerminalBuffer buffer = new TerminalBuffer(24, 200, 80);
        put(buffer, 0, "https://example.test");
        buffer.scrollDownOneLine(0, 80, TextStyle.NORMAL);
        assertEquals("https://example.test", buffer.getLogicalLineHit(0, -1).text);
        assertNull(buffer.getLogicalLineHit(0, -2));
        assertNull(buffer.getLogicalLineHit(24, 0));
        for (int row = 0; row < 70; row++) buffer.setLineWrap(row);
        assertNull(buffer.getLogicalLineHit(0, 5));
    }

    private static void put(TerminalBuffer buffer, int row, String text) {
        for (int i = 0; i < text.length(); i++) buffer.setChar(i, row, text.charAt(i), TextStyle.NORMAL);
    }
}
