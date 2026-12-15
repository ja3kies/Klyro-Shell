package com.oryn.terminal.ui;

import java.net.URI;
import java.net.URISyntaxException;
import com.termux.terminal.TerminalBuffer;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds the visible URL at a tapped character. Never reads an embedded or hidden target. */
final class KlyroTerminalLinks {
    private static final Pattern SCHEME = Pattern.compile("https?://", Pattern.CASE_INSENSITIVE);
    private static final int MAX_LINE = 8192;
    private static final int MAX_URL = 2048;

    private static final int MAX_VISIBLE_LINKS = 24;
    private static final int MAX_VISIBLE_ROWS = 128;

    private KlyroTerminalLinks() {}

    /** Snapshot displayed links on demand, in visual order. No background scan of scrollback. */
    static List<String> visible(TerminalBuffer buffer, int topRow, int screenRows) {
        LinkedHashSet<String> urls = new LinkedHashSet<>();
        final int first = Math.max(topRow, -buffer.getActiveTranscriptRows());
        final int pastLast = Math.min(screenRows, topRow + Math.min(screenRows, MAX_VISIBLE_ROWS));
        String lastLine = null;
        int[] lastRanges = null;
        for (int row = first; row < pastLast && urls.size() < MAX_VISIBLE_LINKS; row++) {
            TerminalBuffer.LogicalLineHit hit = buffer.getLogicalLineLinkHit(0, row);
            if (hit == null) continue;
            if (!hit.text.equals(lastLine)) {
                lastLine = hit.text;
                lastRanges = ranges(lastLine);
            }
            if (lastRanges == null) continue;
            for (int i = 0; i < lastRanges.length && urls.size() < MAX_VISIBLE_LINKS; i += 2) {
                int start = lastRanges[i], end = lastRanges[i + 1];
                if (start < hit.rowEndOffset && end > hit.offset) {
                    String url = safeHttpUrl(hit.text.substring(start, end));
                    if (url != null) urls.add(url);
                }
            }
        }
        return new ArrayList<>(urls);
    }

    static String at(String line, int offset) {
        if (line == null || offset < 0 || offset >= line.length()) return null;
        return scan(line, offset, null);
    }

    /** Sorted, end-exclusive UTF-16 ranges, using the same acceptance rules as taps. */
    static int[] ranges(String line) {
        LinkRanges result = new LinkRanges();
        scan(line, -1, result);
        return result.used == 0 ? null : Arrays.copyOf(result.bounds, result.used);
    }

    private static final class LinkRanges {
        int[] bounds;
        int used;

        void add(int start, int end) {
            if (bounds == null) bounds = new int[4];
            if (used == bounds.length) bounds = Arrays.copyOf(bounds, used * 2);
            bounds[used++] = start;
            bounds[used++] = end;
        }
    }

    private static String scan(String line, int offset, LinkRanges ranges) {
        if (line.length() > MAX_LINE) return null;
        Matcher matcher = SCHEME.matcher(line);
        int searchFrom = 0;
        while (matcher.find(searchFrom) && (ranges != null || matcher.start() <= offset)) {
            int start = matcher.start();
            searchFrom = matcher.end();
            if (start > 0) {
                char previous = line.charAt(start - 1);
                if (!Character.isWhitespace(previous) && !Character.isSpaceChar(previous)
                        && "([{<>\"'`=".indexOf(previous) < 0) continue;
            }

            int end = matcher.end();
            while (end < line.length() && !isDelimiter(line.charAt(end))) end++;
            // A nested URL in a query parameter or an invalid URL isn't a separate link.
            searchFrom = end;
            if (ranges == null && offset >= end) continue;

            int trimmedEnd = trimSentencePunctuation(line, start, end);
            if (offset >= trimmedEnd || trimmedEnd - start > MAX_URL) continue;
            String safe = safeHttpUrl(line.substring(start, trimmedEnd));
            if (safe == null) continue;
            if (ranges == null) return safe;
            ranges.add(start, trimmedEnd);
        }
        return null;
    }

    private static boolean isDelimiter(char c) {
        return Character.isWhitespace(c) || Character.isSpaceChar(c) || "<>\"'`".indexOf(c) >= 0;
    }

    private static int trimSentencePunctuation(String line, int start, int end) {
        int parentheses = 0, brackets = 0, braces = 0;
        for (int i = start; i < end; i++) {
            switch (line.charAt(i)) {
                case '(': parentheses++; break;
                case ')': parentheses--; break;
                case '[': brackets++; break;
                case ']': brackets--; break;
                case '{': braces++; break;
                case '}': braces--; break;
                default: break;
            }
        }
        while (end > start) {
            char last = line.charAt(end - 1);
            if (".,;:!?".indexOf(last) >= 0) end--;
            else if (last == ')' && parentheses < 0) { end--; parentheses++; }
            else if (last == ']' && brackets < 0) { end--; brackets++; }
            else if (last == '}' && braces < 0) { end--; braces++; }
            else break;
        }
        return end;
    }

    static String safeHttpUrl(String value) {
        if (value == null || value.length() > MAX_URL) return null;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (Character.isISOControl(c) || Character.getType(c) == Character.FORMAT || c == '\\') return null;
        }
        try {
            URI url = new URI(value).parseServerAuthority();
            String scheme = url.getScheme();
            if (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme)) return null;
            if (url.getHost() == null || url.getRawUserInfo() != null
                    || url.getPort() == 0 || url.getPort() > 65535) return null;
            return url.toASCIIString();
        } catch (URISyntaxException invalid) {
            return null;
        }
    }
}
