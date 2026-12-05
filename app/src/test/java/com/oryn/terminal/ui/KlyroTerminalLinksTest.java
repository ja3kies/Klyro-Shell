package com.oryn.terminal.ui;

import org.junit.Test;

import com.termux.terminal.TerminalBuffer;
import com.termux.terminal.TextStyle;

import java.util.List;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class KlyroTerminalLinksTest {
    @Test public void opensOnlyTheLinkUnderTheTap() {
        String line = "read https://first.example/page or http://localhost:3000/docs.";
        assertEquals("https://first.example/page", KlyroTerminalLinks.at(line, line.indexOf("first")));
        assertEquals("http://localhost:3000/docs", KlyroTerminalLinks.at(line, line.indexOf("3000")));
        assertNull(KlyroTerminalLinks.at(line, 0));
        assertNull(KlyroTerminalLinks.at(line, line.length() - 1));
    }

    @Test public void keepsBalancedPunctuationPortsAndEncodedPath() {
        String line = "(https://example.test/a_(b)?q=%20#fragment), <http://[::1]:8080/health>";
        assertEquals("https://example.test/a_(b)?q=%20#fragment", KlyroTerminalLinks.at(line, 11));
        assertEquals("http://[::1]:8080/health", KlyroTerminalLinks.at(line, line.indexOf("8080")));
        assertNull(KlyroTerminalLinks.at(line, line.indexOf("),")));
        assertEquals("HTTPS://example.test/caf%C3%A9", KlyroTerminalLinks.at("HTTPS://example.test/café", 1));
    }

    @Test public void rejectsCredentialsUnsafeSchemesInvalidAuthorityAndHiddenText() {
        for (String value : new String[] {
                "file:///etc/hosts", "intent://example.test", "javascript:https://example.test",
                "ssh://example.test", "nothttps://example.test", "https:///path",
                "https://alice@example.test/path", "https://example.test:70000/",
                "https://example.test/\\other", "https://example.test/" + (char) 0x202e + "evil",
                "https://[broken]/", "https://example.test/%xx"
        }) {
            for (int i = 0; i < value.length(); i++) assertNull(value, KlyroTerminalLinks.at(value, i));
        }
    }

    @Test public void aQueryDestinationIsNotAnIndependentLink() {
        String displayed = "https://first.example/?next=https://second.example/a";
        assertEquals(displayed, KlyroTerminalLinks.at(displayed, displayed.indexOf("second")));
    }

    @Test public void decoratedCharactersExactlyMatchTheTapTargets() {
        String first = "https://a.example/café";
        String second = "http://b.example/?next=https://c.example";
        String line = "🚀 (" + first + "), https://al@hidden.example " + second + "!";
        int startFirst = line.indexOf(first);
        int startSecond = line.indexOf(second);
        int[] ranges = KlyroTerminalLinks.ranges(line);
        assertArrayEquals(new int[] {
            startFirst, startFirst + first.length(), startSecond, startSecond + second.length()
        }, ranges);
        for (int i = 0; i < line.length(); i++) {
            boolean decorated = (i >= ranges[0] && i < ranges[1]) || (i >= ranges[2] && i < ranges[3]);
            assertEquals("Character " + i, decorated, KlyroTerminalLinks.at(line, i) != null);
        }
        assertNull(KlyroTerminalLinks.ranges("just plain text"));
    }

    @Test public void visibleListMatchesWrappedLinksAndDeduplicatesVisibleRows() {
        TerminalBuffer buffer = new TerminalBuffer(24, 24, 4);
        put(buffer, 0, "go https://example.test/");
        put(buffer, 1, "ab https://b.example/x");
        put(buffer, 2, "https://b.example/x");
        put(buffer, 3, "file:///data/example");
        buffer.setLineWrap(0);
        assertEquals(List.of("https://example.test/ab", "https://b.example/x"),
                KlyroTerminalLinks.visible(buffer, 0, 4));
    }

    @Test public void viewportDoesNotReturnLinksFromHiddenPartOfWrappedLine() {
        TerminalBuffer buffer = new TerminalBuffer(24, 24, 4);
        put(buffer, 0, "https://a.example/ ");
        put(buffer, 1, "https://b.example/");
        buffer.setLineWrap(0);
        buffer.scrollDownOneLine(0, 4, 0L);
        assertEquals(List.of("https://b.example/"), KlyroTerminalLinks.visible(buffer, 0, 4));
        assertEquals(List.of("https://a.example/", "https://b.example/"),
                KlyroTerminalLinks.visible(buffer, -1, 4));
    }

    @Test public void visibleListIsBoundedAndUsesTapPolicy() {
        TerminalBuffer buffer = new TerminalBuffer(64, 130, 130);
        put(buffer, 0, "https://alice@invalid.test/");
        for (int i = 1; i < 130; i++) put(buffer, i, "https://example.test/" + i);
        List<String> urls = KlyroTerminalLinks.visible(buffer, 0, 130);
        assertEquals(24, urls.size());
        assertEquals("https://example.test/1", urls.get(0));
        assertEquals("https://example.test/24", urls.get(23));
    }

    @Test public void visibleListAndTapRejectAConcealedPartOfTheTarget() {
        TerminalBuffer buffer = new TerminalBuffer(64, 3, 3);
        String url = "https://example.test/secret";
        put(buffer, 0, url);
        int hidden = url.indexOf("secret");
        buffer.setChar(hidden, 0, url.charAt(hidden), TextStyle.CHARACTER_ATTRIBUTE_INVISIBLE);
        put(buffer, 1, "https://visible.example/");
        assertEquals(List.of("https://visible.example/"), KlyroTerminalLinks.visible(buffer, 0, 3));
        assertNull(KlyroTerminalLinks.at(buffer.getLogicalLineLinkHit(0, 0).text, 0));
    }

    private static void put(TerminalBuffer buffer, int row, String text) {
        for (int i = 0; i < text.length(); i++) buffer.setChar(i, row, text.charAt(i), 0L);
    }

    @Test public void refusesOversizeLinksAndTruncatedLines() {
        assertNull(KlyroTerminalLinks.at("https://example.test/" + "a".repeat(2050), 0));
        assertNull(KlyroTerminalLinks.at("https://example.test/ " + "x".repeat(8192), 0));
    }
}
