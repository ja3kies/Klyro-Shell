package com.oryn.terminal.ui;

import java.util.Locale;

/** Bounded, locale-stable, token-order-independent filtering of trusted app actions. */
public final class KlyroCommandSearch {
    public static final int MAX_QUERY_LENGTH = 96;
    private static final java.util.regex.Pattern SPACES = java.util.regex.Pattern.compile("[\\p{javaWhitespace}\\p{Z}]+");
    private KlyroCommandSearch() {}

    public static boolean matches(String query, String title, String details) {
        if (query == null) return true;
        if (query.codePointCount(0, query.length()) > MAX_QUERY_LENGTH) return false;
        String normalized = normalize(query);
        if (normalized.isEmpty()) return true;
        String content = ((title == null ? "" : title) + " " +
                (details == null ? "" : details)).toLowerCase(Locale.ROOT);
        return containsTokens(content, normalized.toLowerCase(Locale.ROOT).split(" "));
    }

    static boolean containsTokens(String content, String[] tokens) {
        for (String token : tokens) {
            if (!content.contains(token)) return false;
        }
        return true;
    }

    /**
     * Stable, locale-independent relevance for an already matching entry.
     * Exact command names lead; then command-prefix, command-substring, token,
     * and finally description/category matches. A blank query has no preference.
     */
    public static int relevance(String query, String title, String details) {
        if (query == null || query.codePointCount(0, query.length()) > MAX_QUERY_LENGTH) return 0;
        String normalized = normalize(query).toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) return 0;
        String name = normalize(title == null ? "" : title).toLowerCase(Locale.ROOT);
        if (name.equals(normalized)) return 1000;
        if (name.startsWith(normalized)) return 850;
        if (name.indexOf(normalized) >= 0) return 700;
        String[] queryTokens = normalized.split(" ");
        String[] nameTokens = name.isEmpty() ? new String[0] : name.split(" ");
        int nameMatches = tokenMatches(queryTokens, nameTokens);
        if (nameMatches == queryTokens.length) return 600;
        if (nameMatches > 0) return 300 + nameMatches * 25;
        String extra = normalize(details == null ? "" : details).toLowerCase(Locale.ROOT);
        int detailMatches = tokenMatches(queryTokens, extra.split(" "));
        if (detailMatches == queryTokens.length) return 150;
        return 100 + detailMatches * 10;
    }

    private static int tokenMatches(String[] query, String[] content) {
        int matches = 0;
        for (String token : query) {
            for (String word : content) {
                if (word.equals(token) || word.startsWith(token)) {
                    matches++;
                    break;
                }
            }
        }
        return matches;
    }

    public static String normalize(String value) {
        return SPACES.matcher(value).replaceAll(" ").trim();
    }
}
