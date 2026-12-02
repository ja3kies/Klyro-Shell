package com.oryn.terminal.ui;

import com.termux.terminal.TerminalBuffer;
import java.util.ArrayList;
import java.util.List;

/** Search coordinates use buffer rows: negative history, zero-based visible screen. */
public final class TranscriptSearch {
    private TranscriptSearch() {}

    // UI search should never allocate memory for arbitrarily large queries.
    public static final int MAX_QUERY_CHARS = 512;

    public static List<Integer> findRows(TerminalBuffer screen, int columns, int rows, String query) {
        return findRows(screen, columns, rows, query, false);
    }

    public static List<Integer> findRows(TerminalBuffer screen, int columns, int rows,
            String query, boolean caseSensitive) {
        List<Integer> matches = new ArrayList<>();
        if (screen == null || columns <= 0 || rows <= 0 || query == null
                || query.length() > MAX_QUERY_CHARS || query.trim().isEmpty()) return matches;
        StringBuilder line = new StringBuilder();
        List<Integer> starts = new ArrayList<>();
        int firstRow = -screen.getActiveTranscriptRows();
        for (int row = firstRow; row < rows; row++) {
            starts.add(line.length());
            // Explicitly disable joining: coordinates must refer to physical buffer rows.
            line.append(screen.getSelectedText(0, row, columns - 1, row, false, false));
            if (screen.getLineWrap(row) && row + 1 < rows) continue;
            String text = line.toString();
            int physicalRow = 0;
            for (int offset = 0; offset <= text.length() - query.length(); offset++) {
                if (!text.regionMatches(!caseSensitive, offset, query, 0, query.length())) continue;
                while (physicalRow + 1 < starts.size() && starts.get(physicalRow + 1) <= offset) physicalRow++;
                matches.add(firstRow + physicalRow);
            }
            line.setLength(0);
            starts.clear();
            firstRow = row + 1;
        }
        return matches;
    }


    /** Maximum result details retained per page, never the entire transcript. */
    public static final int MAX_VISIBLE_MATCHES = 300;
    private static final int PREVIEW_BEFORE = 42;
    private static final int PREVIEW_AFTER = 84;

    /** Exact matched span, including matches that cross wrapped physical rows. */
    public static final class Occurrence {
        public final int row;
        public final int logicalOffset;
        public final String preview;
        public final int highlightStart;
        public final int highlightEnd;
        private Occurrence(int row, int logicalOffset, String preview,
                int highlightStart, int highlightEnd) {
            this.row = row;
            this.logicalOffset = logicalOffset;
            this.preview = preview;
            this.highlightStart = highlightStart;
            this.highlightEnd = highlightEnd;
        }
    }

    public static final class Snapshot {
        public final List<Occurrence> newest;
        public final int totalCount;
        public final boolean limited;
        /** Zero-based ordinal of the first result within the entire transcript. */
        public final int firstOrdinal;
        public final int pageFromNewest;
        public final int pageCount;

        private Snapshot(List<Occurrence> matches, int count, int firstOrdinal, int page) {
            this.newest = java.util.Collections.unmodifiableList(matches);
            this.totalCount = count;
            this.limited = count > matches.size();
            this.firstOrdinal = firstOrdinal;
            this.pageFromNewest = page;
            this.pageCount = count == 0 ? 0 : (count - 1) / MAX_VISIBLE_MATCHES + 1;
        }
    }

    private static boolean wordBoundary(String text, int index) {
        if (index == 0 || index == text.length()) return true;
        return !(wordCharacter(text.codePointBefore(index)) && wordCharacter(text.codePointAt(index)));
    }

    private static boolean wordCharacter(int cp) {
        int type = Character.getType(cp);
        return Character.isLetterOrDigit(cp) || cp == '_' ||
                type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK;
    }

    private static Occurrence occurrence(int row, int offset, String text, int queryLength) {
        int from = Math.max(0, offset - PREVIEW_BEFORE);
        int to = Math.min(text.length(), offset + queryLength + PREVIEW_AFTER);
        // Do not cut a Unicode surrogate pair at preview boundaries.
        if (from > 0 && Character.isLowSurrogate(text.charAt(from)) &&
                Character.isHighSurrogate(text.charAt(from - 1))) from--;
        if (to < text.length() && to > 0 &&
                Character.isHighSurrogate(text.charAt(to - 1)) &&
                Character.isLowSurrogate(text.charAt(to))) to++;
        return new Occurrence(row, offset, text.substring(from, to),
                offset - from, offset - from + queryLength);
    }

    /**
     * Default page is the newest 300 matches; count is exact even for huge logs.
     * Older pages are available through scanPage without storing every match.
     */
    public static Snapshot scanRecent(TerminalBuffer screen, int columns, int rows,
            String query, boolean caseSensitive) {
        return scanPage(screen, columns, rows, query, caseSensitive, 0);
    }

    /** Search from the newest logical line, materializing only the requested page. */
    public static Snapshot scanPage(TerminalBuffer screen, int columns, int rows,
            String query, boolean caseSensitive, int pageFromNewest) {
        return scanPage(screen, columns, rows, query, caseSensitive, pageFromNewest, false);
    }

    public static Snapshot scanPage(TerminalBuffer screen, int columns, int rows,
            String query, boolean caseSensitive, int pageFromNewest, boolean wholeWord) {
        if (screen == null || columns <= 0 || rows <= 0 || query == null
                || query.length() > MAX_QUERY_CHARS || query.trim().isEmpty()) {
            return new Snapshot(java.util.Collections.emptyList(), 0, 0, 0);
        }
        int page = Math.min(Math.max(pageFromNewest, 0), Integer.MAX_VALUE / MAX_VISIBLE_MATCHES);
        Snapshot result = scanBackward(screen, columns, rows, query, caseSensitive, page, wholeWord);
        if (result.totalCount == 0) return new Snapshot(result.newest, 0, 0, 0);
        // Output or resize may have removed the requested page since the last scan.
        return page < result.pageCount ? result
                : scanBackward(screen, columns, rows, query, caseSensitive, result.pageCount - 1, wholeWord);
    }

    // Long periodic patterns can cost a full prefix comparison at almost every offset.
    // Scan a reversed ASCII pattern using KMP so pages still visit newest matches first.
    private static final class BackwardAsciiMatcher {
        final char[] pattern;
        final int[] prefix;
        final boolean sensitive;
        int cursor, matched;

        static BackwardAsciiMatcher forQuery(String query, boolean sensitive) {
            return query.length() >= 16 && ascii(query) ? new BackwardAsciiMatcher(query, sensitive) : null;
        }

        private static boolean ascii(String value) {
            for (int i = 0; i < value.length(); i++) if (value.charAt(i) >= 128) return false;
            return true;
        }

        private char fold(char c) {
            return !sensitive && c >= 'A' && c <= 'Z' ? (char) (c + ('a' - 'A')) : c;
        }

        private BackwardAsciiMatcher(String query, boolean sensitive) {
            this.sensitive = sensitive;
            int length = query.length();
            pattern = new char[length];
            prefix = new int[length];
            for (int i = 0; i < length; i++) pattern[i] = fold(query.charAt(length - 1 - i));
            for (int i = 1, n = 0; i < length; i++) {
                while (n > 0 && pattern[i] != pattern[n]) n = prefix[n - 1];
                if (pattern[i] == pattern[n]) n++;
                prefix[i] = n;
            }
        }

        boolean begin(String text) {
            cursor = text.length();
            matched = 0;
            return text.length() >= pattern.length && ascii(text);
        }

        int previous(String text) {
            while (cursor > 0) {
                char c = fold(text.charAt(--cursor));
                while (matched > 0 && c != pattern[matched]) matched = prefix[matched - 1];
                if (c == pattern[matched] && ++matched == pattern.length) {
                    matched = prefix[matched - 1]; // Allow overlapping occurrences.
                    return cursor;
                }
            }
            return -1;
        }
    }

    private static boolean isWholeWord(String text, int offset, int length) {
        return wordBoundary(text, offset) && wordBoundary(text, offset + length);
    }

    private static int recordMatch(List<Occurrence> matches, int start, int physicalRow,
            List<Integer> starts, String text, int offset, int length) {
        while (physicalRow > 0 && offset < starts.get(physicalRow)) physicalRow--;
        matches.add(occurrence(start + physicalRow, offset, text, length));
        return physicalRow;
    }

    private static Snapshot scanBackward(TerminalBuffer screen, int columns, int rows,
            String query, boolean caseSensitive, int page, boolean wholeWord) {
        List<Occurrence> matches = new ArrayList<>();
        int skip = page * MAX_VISIBLE_MATCHES;
        int firstRow = -screen.getActiveTranscriptRows();
        int count = 0;
        StringBuilder line = new StringBuilder();
        List<Integer> starts = new ArrayList<>();
        char first = query.charAt(0);
        BackwardAsciiMatcher matcher = BackwardAsciiMatcher.forQuery(query, caseSensitive);
        for (int last = rows - 1; last >= firstRow;) {
            int start = last;
            while (start > firstRow && screen.getLineWrap(start - 1)) start--;
            String text;
            if (start == last) {
                text = screen.getSelectedText(0, start, columns - 1, start, false, false);
            } else {
                line.setLength(0);
                starts.clear();
                for (int row = start; row <= last; row++) {
                    starts.add(line.length());
                    line.append(screen.getSelectedText(0, row, columns - 1, row, false, false));
                }
                text = line.toString();
            }
            int physicalRow = last - start;
            if (matcher != null && matcher.begin(text)) {
                for (int offset; (offset = matcher.previous(text)) >= 0;) {
                    if (wholeWord && !isWholeWord(text, offset, query.length())) continue;
                    if (count >= skip && matches.size() < MAX_VISIBLE_MATCHES) {
                        physicalRow = recordMatch(matches, start, physicalRow, starts, text, offset, query.length());
                    }
                    if (count < Integer.MAX_VALUE) count++;
                }
            } else {
                for (int offset = text.length() - query.length(); offset >= 0; offset--) {
                    char at = text.charAt(offset);
                    // Skip nonmatching ASCII initials without asking regionMatches to fold them.
                    if (caseSensitive ? at != first
                            : (at < 128 && first < 128 && (at | 32) != (first | 32))) continue;
                    if (!text.regionMatches(!caseSensitive, offset, query, 0, query.length())) continue;
                    if (wholeWord && !isWholeWord(text, offset, query.length())) continue;
                    if (count >= skip && matches.size() < MAX_VISIBLE_MATCHES) {
                        physicalRow = recordMatch(matches, start, physicalRow, starts, text, offset, query.length());
                    }
                    if (count < Integer.MAX_VALUE) count++;
                }
            }
            last = start - 1;
        }
        java.util.Collections.reverse(matches);
        return new Snapshot(matches, count, Math.max(0, count - skip - matches.size()), page);
    }

    /** Copy the visible result page, in terminal order, with one excerpt per match. */
    public static String pageExcerpts(Snapshot snapshot) {
        java.util.StringJoiner result = new java.util.StringJoiner("\n");
        for (Occurrence occurrence : snapshot.newest) result.add(occurrence.preview);
        return result.toString();
    }

    /** Preserve the closest selected occurrence as new output arrives. */
    public static int nearestIndex(List<Occurrence> matches, int row, int offset) {
        if (matches == null || matches.isEmpty()) return 0;
        int best = 0;
        long bestDistance = Long.MAX_VALUE;
        for (int i = 0; i < matches.size(); i++) {
            Occurrence match = matches.get(i);
            long distance = Math.abs((long) match.row - row) * 100000L
                    + Math.min(99999L, Math.abs((long) match.logicalOffset - offset));
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = i;
            }
        }
        return best;
    }

    public static int nextIndex(int position, int direction, int count) {
        return count <= 0 ? 0 : Math.floorMod(position + direction, count);
    }

    public static int topRow(int matchRow, int visibleRows, int historyRows) {
        return Math.max(-Math.max(0, historyRows),
                Math.min(0, matchRow - Math.max(0, visibleRows) / 2));
    }
}
