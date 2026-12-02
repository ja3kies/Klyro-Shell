package com.oryn.terminal.ui;

import com.termux.terminal.TerminalBuffer;
import org.junit.Test;
import java.util.List;
import static org.junit.Assert.*;

public class TranscriptSearchRecentTest {
    private static final int COLUMNS = 20;
    private static final int ROWS = 4;

    private static void write(TerminalBuffer screen, int row, String text) {
        int x = 0;
        for (int i = 0; i < text.length();) {
            int point = text.codePointAt(i);
            screen.setChar(x, row, point, screen.getStyleAt(0, 0));
            x += com.termux.terminal.WcWidth.width(point);
            i += Character.charCount(point);
        }
    }

    @Test public void emptyAndInvalidQueriesAreSafe() {
        TerminalBuffer screen = new TerminalBuffer(COLUMNS, 100, ROWS);
        assertEquals(0, TranscriptSearch.scanRecent(screen, COLUMNS, ROWS, "", false).totalCount);
        assertEquals(0, TranscriptSearch.scanRecent(null, COLUMNS, ROWS, "hit", false).totalCount);
        assertEquals(0, TranscriptSearch.scanRecent(screen, COLUMNS, ROWS,
                "z".repeat(TranscriptSearch.MAX_QUERY_CHARS + 1), false).totalCount);
    }

    @Test public void preservesEveryOccurrenceAndExactPreview() {
        TerminalBuffer screen = new TerminalBuffer(COLUMNS, 100, ROWS);
        write(screen, 0, "Alpha alpha ALPHA");
        TranscriptSearch.Snapshot result = TranscriptSearch.scanRecent(
                screen, COLUMNS, ROWS, "alpha", false);
        assertEquals(3, result.totalCount);
        assertFalse(result.limited);
        assertEquals(3, result.newest.size());
        assertEquals(0, result.newest.get(0).row);
        for (TranscriptSearch.Occurrence match : result.newest) {
            assertEquals("alpha", match.preview.substring(match.highlightStart,
                    match.highlightEnd).toLowerCase(java.util.Locale.ROOT));
        }
        assertEquals(1, TranscriptSearch.scanRecent(screen, COLUMNS, ROWS, "Alpha", true).totalCount);
    }

    @Test public void wrappedMatchStartsOnCorrectRowAndHasContinuousContext() {
        TerminalBuffer screen = new TerminalBuffer(COLUMNS, 100, ROWS);
        write(screen, 0, "123456789012345678hi");
        screen.setLineWrap(0);
        write(screen, 1, "t here");
        TranscriptSearch.Snapshot result = TranscriptSearch.scanRecent(
                screen, COLUMNS, ROWS, "hit", false);
        assertEquals(1, result.totalCount);
        TranscriptSearch.Occurrence match = result.newest.get(0);
        assertEquals(0, match.row);
        assertEquals("hit", match.preview.substring(match.highlightStart, match.highlightEnd));
    }

    @Test public void hugeTranscriptRetainsOnlyNewestButKeepsTotalExact() {
        TerminalBuffer screen = new TerminalBuffer(COLUMNS, 12200, ROWS);
        for (int i = 0; i < 13000; i++) {
            write(screen, ROWS - 1, "hit");
            screen.scrollDownOneLine(0, ROWS, screen.getStyleAt(0, 0));
        }
        TranscriptSearch.Snapshot result = TranscriptSearch.scanRecent(
                screen, COLUMNS, ROWS, "hit", false);
        assertTrue(result.totalCount > 10000);
        assertTrue(result.limited);
        assertEquals(TranscriptSearch.MAX_VISIBLE_MATCHES, result.newest.size());
        assertEquals(ROWS - 2, result.newest.get(result.newest.size() - 1).row);
        assertTrue(result.newest.get(0).row > -screen.getActiveTranscriptRows());
    }

    @Test public void navigationAnchorsSelectedMatchInUpdatedOutput() {
        TerminalBuffer screen = new TerminalBuffer(COLUMNS, 100, ROWS);
        write(screen, 0, "hit hit hit");
        List<TranscriptSearch.Occurrence> matches = TranscriptSearch.scanRecent(
                screen, COLUMNS, ROWS, "hit", false).newest;
        assertEquals(0, TranscriptSearch.nearestIndex(matches, 0, 0));
        assertEquals(2, TranscriptSearch.nearestIndex(matches, 0, 8));
        assertEquals(0, TranscriptSearch.nearestIndex(matches, 1, 0));
        assertEquals(2, TranscriptSearch.nearestIndex(matches, 1, 8));
        assertEquals(0, TranscriptSearch.nearestIndex(null, 0, 0));
    }

    @Test public void olderMatchesRemainAvailableThroughBoundedPages() {
        TerminalBuffer screen = new TerminalBuffer(COLUMNS, 1250, ROWS);
        for (int i = 0; i < 800; i++) {
            write(screen, ROWS - 1, "hit");
            screen.scrollDownOneLine(0, ROWS, screen.getStyleAt(0, 0));
        }
        TranscriptSearch.Snapshot newest = TranscriptSearch.scanRecent(
                screen, COLUMNS, ROWS, "hit", false);
        TranscriptSearch.Snapshot older = TranscriptSearch.scanPage(
                screen, COLUMNS, ROWS, "hit", false, 1);
        TranscriptSearch.Snapshot oldest = TranscriptSearch.scanPage(
                screen, COLUMNS, ROWS, "hit", false, 1000);
        assertEquals(800, newest.totalCount);
        assertEquals(800, older.totalCount);
        assertEquals(800, oldest.totalCount);
        assertEquals(3, newest.pageCount);
        assertEquals(300, newest.newest.size());
        assertEquals(300, older.newest.size());
        assertEquals(200, oldest.newest.size());
        assertEquals(500, newest.firstOrdinal);
        assertEquals(200, older.firstOrdinal);
        assertEquals(0, oldest.firstOrdinal);
        assertEquals(2, oldest.pageFromNewest);
        assertTrue(oldest.newest.get(0).row < older.newest.get(0).row);
        assertEquals(0, TranscriptSearch.scanPage(
                screen, COLUMNS, ROWS, "missing", false, 3).pageCount);
    }

    @Test public void everyPageKeepsOverlappingWrappedMatchesInScreenOrder() {
        TerminalBuffer screen = new TerminalBuffer(COLUMNS, 600, ROWS);
        for (int i = 0; i < 450; i++) {
            write(screen, ROWS - 1, "zzzzzzzzzzzzzzzzzzAa");
            screen.setLineWrap(ROWS - 1);
            screen.scrollDownOneLine(0, ROWS, screen.getStyleAt(0, 0));
            write(screen, ROWS - 1, "A trailing");
            screen.scrollDownOneLine(0, ROWS, screen.getStyleAt(0, 0));
        }
        List<Integer> expected = TranscriptSearch.findRows(screen, COLUMNS, ROWS, "aa", false);
        assertTrue(expected.size() > 300);
        var actual = new java.util.ArrayList<Integer>();
        int pages = TranscriptSearch.scanRecent(screen, COLUMNS, ROWS, "aa", false).pageCount;
        for (int page = pages - 1; page >= 0; page--) {
            var result = TranscriptSearch.scanPage(screen, COLUMNS, ROWS, "aa", false, page);
            assertEquals(expected.size(), result.totalCount);
            assertEquals(actual.size(), result.firstOrdinal);
            for (var match : result.newest) {
                actual.add(match.row);
                assertTrue(match.preview.substring(match.highlightStart, match.highlightEnd).equalsIgnoreCase("aa"));
            }
        }
        assertEquals(expected, actual);
    }

    @Test public void mixedAsciiAndUnicodeInitialsUseTheSameCaseMatchingRules() {
        TerminalBuffer screen = new TerminalBuffer(COLUMNS, 100, ROWS);
        write(screen, 0, "k K K");
        write(screen, 1, "i I İ ı");
        assertEquals(3, TranscriptSearch.scanRecent(screen, COLUMNS, ROWS, "k", false).totalCount);
        assertEquals(4, TranscriptSearch.scanRecent(screen, COLUMNS, ROWS, "i", false).totalCount);
        assertEquals(1, TranscriptSearch.scanRecent(screen, COLUMNS, ROWS, "k", true).totalCount);
    }

    @Test public void longPrefixPagesAgreeWithForwardRegionMatches() {
        // A long wrapped run yields overlapping matches on two pages. Short isolated
        // words exercise final-character case folding, including the Kelvin sign.
        String run = "a".repeat(400);
        String stem = "a".repeat(17);
        String ascii = run + " " + stem + "k " + stem + "K " + stem + "[ " + stem + "{"
                + " abAB".repeat(4) + " " + "abAB".repeat(100);
        assertLongPages(ascii, stem);
        assertLongPages(ascii + " " + stem + "K", stem);
    }

    private static void assertLongPages(String logical, String stem) {
        int width = 32;
        int rows = (logical.length() + width - 1) / width;
        TerminalBuffer screen = new TerminalBuffer(width, rows + 1, rows);
        for (int row = 0; row < rows; row++) {
            write(screen, row, logical.substring(row * width, Math.min((row + 1) * width, logical.length())));
            if (row + 1 < rows) screen.setLineWrap(row);
        }
        for (String query : new String[]{stem, stem + "b", stem + "k", stem + "K", stem + "[", "ab".repeat(9),
                "a".repeat(15) + "ba", "ab".repeat(8) + "ac"}) {
            for (boolean sensitive : new boolean[]{false, true}) {
                for (boolean words : new boolean[]{false, true}) {
                    var expected = new java.util.ArrayList<Integer>();
                    for (int n = 0; n <= logical.length() - query.length(); n++) {
                        int end = n + query.length();
                        if (!logical.regionMatches(!sensitive, n, query, 0, query.length())) continue;
                        if (words && n > 0 && Character.isLetter(logical.charAt(n - 1))) continue;
                        if (words && end < logical.length() && Character.isLetter(logical.charAt(end - 1))
                                && Character.isLetter(logical.charAt(end))) continue;
                        expected.add(n);
                    }
                    var actual = new java.util.ArrayList<Integer>();
                    int cap = TranscriptSearch.MAX_VISIBLE_MATCHES;
                    int pages = Math.max(1, (expected.size() + cap - 1) / cap);
                    for (int page = pages - 1; page >= 0; page--) {
                        var result = TranscriptSearch.scanPage(screen, width, rows, query, sensitive, page, words);
                        assertEquals(expected.size(), result.totalCount);
                        assertEquals(actual.size(), result.firstOrdinal);
                        for (var match : result.newest) {
                            assertEquals(match.logicalOffset / width, match.row);
                            actual.add(match.logicalOffset);
                        }
                    }
                    assertEquals(expected, actual);
                }
            }
        }
    }

    @Test public void scanLeavesTheBufferUnmodified() {
        TerminalBuffer screen = new TerminalBuffer(COLUMNS, 100, ROWS);
        write(screen, 2, "private output hit");
        String original = screen.getSelectedText(0, 2, COLUMNS - 1, 2, false, false);
        TranscriptSearch.scanRecent(screen, COLUMNS, ROWS, "hit", false);
        assertEquals(original, screen.getSelectedText(0, 2, COLUMNS - 1, 2, false, false));
    }
}
