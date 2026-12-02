package com.termux.terminal;

import org.junit.Test;
import static org.junit.Assert.*;

public class OutputBoundsTest {
    @Test public void smallTranscriptMatchesExistingExtraction() {
        TerminalBuffer b=new TerminalBuffer(20,100,4);
        b.setChar(0,0,'A',TextStyle.NORMAL);
        assertEquals(b.getTranscriptText(),b.getTranscriptTail(1000).text.trim());
        assertFalse(b.getTranscriptTail(1000).truncated);
    }
    private static void assertTailMatchesSelection(TerminalBuffer buffer, int limit) {
        String full = buffer.getSelectedText(0, -buffer.getActiveTranscriptRows(),
                buffer.mColumns, buffer.mScreenRows - 1, true, false);
        int offset = Math.max(0, full.length() - limit);
        if (offset > 0 && Character.isSurrogatePair(full.charAt(offset - 1), full.charAt(offset))) offset++;
        TerminalBuffer.TranscriptText tail = buffer.getTranscriptTail(limit);
        assertEquals(full.length() > limit, tail.truncated);
        assertEquals(full.substring(offset), tail.text);
    }

    @Test public void sparseHistoryFitsTheActualSelectOutputBudget() {
        TerminalBuffer buffer = new TerminalBuffer(96, 30036, 36);
        for (int i = 0; i < 30000; i++) {
            buffer.setChar(0, 35, 'x', TextStyle.NORMAL);
            buffer.scrollDownOneLine(0, 36, TextStyle.NORMAL);
        }
        assertTailMatchesSelection(buffer, 2 * 1024 * 1024);
    }

    @Test public void exactSelectOutputCapKeepsEveryUnitAndMarksOnlyRealLoss() {
        int cap = 2 * 1024 * 1024;
        // Each history row emits 63 characters plus one hard newline.
        int history = cap / 64;
        TerminalBuffer buffer = new TerminalBuffer(64, history + 1, 1);
        for (int row = 0; row < history; row++) {
            buffer.blockSet(0, 0, 63, 1, 'x', TextStyle.NORMAL);
            buffer.scrollDownOneLine(0, 1, TextStyle.NORMAL);
        }
        assertEquals(cap, buffer.getSelectedText(0, -history, 64, 0).length());
        assertTailMatchesSelection(buffer, cap - 1);
        assertTailMatchesSelection(buffer, cap);
        assertTailMatchesSelection(buffer, cap + 1);
    }

    @Test public void exactSuffixAcrossJoinedPaddingBlankRowsAndSurrogates() {
        TerminalBuffer buffer = new TerminalBuffer(8, 20, 5);
        buffer.setChar(0, 0, 'A', TextStyle.NORMAL);
        buffer.setLineWrap(0); // Seven literal trailing spaces, joined to the blank row.
        buffer.setChar(4, 2, 'B', TextStyle.NORMAL);
        buffer.setChar(0, 4, 0x1f600, TextStyle.NORMAL);
        buffer.setChar(2, 4, 'Z', TextStyle.NORMAL);
        for (int limit = 1; limit <= 24; limit++) assertTailMatchesSelection(buffer, limit);
    }

    @Test public void saturatedHistorySelectionIsBoundedAndKeepsNewestOutput() {
        TerminalBuffer b=new TerminalBuffer(100,50000,4);
        for(int i=0;i<50000;i++){b.setChar(0,3,'X',TextStyle.NORMAL);b.scrollDownOneLine(0,4,TextStyle.NORMAL);}
        long started=System.nanoTime();
        TerminalBuffer.TranscriptText tail=b.getTranscriptTail(4096);
        System.out.println("bounded_tail_ns="+(System.nanoTime()-started));
        assertTrue(tail.text.length()<=4096);assertTrue(tail.truncated);assertTrue(tail.text.contains("X"));
    }
    @Test public void selectionBoundaryNeverSplitsUtf16Pair() {
        TerminalBuffer b=new TerminalBuffer(10,30,2);
        b.setChar(0,0,0x1f600,TextStyle.NORMAL);
        b.setChar(2,0,'x',TextStyle.NORMAL);
        String text=b.getTranscriptTail(3).text;
        assertTrue(text.isEmpty() || !Character.isLowSurrogate(text.charAt(0)));
    }
    @Test(timeout=3000) public void combiningFloodCannotGrowACellWithoutBound() {
        TerminalRow row=new TerminalRow(80,TextStyle.NORMAL);
        row.setChar(0,'a',TextStyle.NORMAL);
        for(int i=0;i<100000;i++)row.setChar(0,0x301,TextStyle.NORMAL);
        assertTrue(row.getSpaceUsed()<=80+64);assertTrue(row.mText.length<400);
    }
    @Test public void normalGraphemeAndFollowingColumnsSurviveTheBound() {
        TerminalRow row=new TerminalRow(20,TextStyle.NORMAL);
        row.setChar(0,'a',TextStyle.NORMAL);row.setChar(0,0x301,TextStyle.NORMAL);
        row.setChar(1,0x754c,TextStyle.NORMAL);row.setChar(3,'Z',TextStyle.NORMAL);
        assertEquals('a',row.mText[0]);assertEquals(0x301,row.mText[1]);
        assertEquals('Z',row.mText[row.findStartOfColumn(3)]);
    }
}
