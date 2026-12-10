package com.oryn.terminal.ui;

import org.junit.Test;

import com.termux.terminal.TerminalBuffer;
import com.termux.terminal.TerminalEmulator;
import com.termux.terminal.TerminalOutput;
import com.termux.terminal.TextStyle;

import java.util.List;
import java.nio.charset.StandardCharsets;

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

    private static final String FAKE_PREFIX = "https://example.test/connect?name=localhost&key=";
    private static final String FAKE_URL = FAKE_PREFIX + "AbCd1234_-".repeat(14) + "%3D%3D";

    @Test public void actualEmulatorSoftWrapsAQueryWithoutChangingAnyTapDestination() {
        for (int columns : new int[]{21, 32, 48, 60, 84}) {
            TerminalEmulator emulator = emulator(columns);
            // Changing the program's SGR style between query tokens does not end a link.
            append(emulator, "\033[36m" + FAKE_PREFIX + "\033[1m"
                    + FAKE_URL.substring(FAKE_PREFIX.length()) + "\033[0m\r\n$ ");
            assertAllDisplayedCellsPointToFullUrl(emulator);
        }
    }

    @Test public void resizingWithCursorInsideWrappedUrlPreservesItsDisplayedSuffix() {
        TerminalEmulator emulator = emulator(60);
        append(emulator, FAKE_URL + "\033[12D");
        assertAllDisplayedCellsPointToFullUrl(emulator);
        for (int columns : new int[]{48, 32, 21, 60, 84}) {
            emulator.resize(columns, 16);
            assertAllDisplayedCellsPointToFullUrl(emulator);
        }
    }

    @Test public void doesNotJoinAnExplicitLineBreakOrReadOscLinkDestinations() {
        TerminalEmulator emulator = emulator(72);
        append(emulator, FAKE_PREFIX + "\r\n" + FAKE_URL.substring(FAKE_PREFIX.length()) + "\r\n");
        assertEquals(List.of(FAKE_PREFIX), KlyroTerminalLinks.visible(emulator.getScreen(), 0, emulator.mRows));
        TerminalBuffer.LogicalLineHit second = emulator.getScreen().getLogicalLineLinkHit(0, 1);
        assertNull(KlyroTerminalLinks.at(second.text, second.offset));

        TerminalEmulator osc = emulator(72);
        append(osc, "\033]8;;https://hidden.example/path\007plain label\033]8;;\007");
        assertEquals(List.of(), KlyroTerminalLinks.visible(osc.getScreen(), 0, osc.mRows));
    }

    private static void assertAllDisplayedCellsPointToFullUrl(TerminalEmulator emulator) {
        TerminalBuffer screen = emulator.getScreen();
        assertEquals("columns: " + emulator.mColumns, List.of(FAKE_URL),
                KlyroTerminalLinks.visible(screen, 0, emulator.mRows));
        int hitCells = 0;
        for (int row = 0; row < emulator.mRows; row++) {
            for (int col = 0; col < emulator.mColumns; col++) {
                TerminalBuffer.LogicalLineHit hit = screen.getLogicalLineLinkHit(col, row);
                if (hit == null) continue;
                String destination = KlyroTerminalLinks.at(hit.text, hit.offset);
                if (destination != null) {
                    assertEquals(FAKE_URL, destination);
                    hitCells++;
                }
            }
        }
        assertEquals("each ASCII URL glyph must be clickable", FAKE_URL.length(), hitCells);
    }

    private static void append(TerminalEmulator emulator, String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        emulator.append(bytes, bytes.length);
    }

    private static TerminalEmulator emulator(int columns) {
        return new TerminalEmulator(new TerminalOutput() {
            @Override public void write(byte[] data, int offset, int count) {}
            @Override public void titleChanged(String oldTitle, String newTitle) {}
            @Override public void onCopyTextToClipboard(String text) {}
            @Override public void onPasteTextFromClipboard() {}
            @Override public void onBell() {}
            @Override public void onColorsChanged() {}
        }, columns, 16, 128, null);
    }

    private static void put(TerminalBuffer buffer, int row, String text) {
        for (int i = 0; i < text.length(); i++) buffer.setChar(i, row, text.charAt(i), 0L);
    }

    @Test public void refusesOversizeLinksAndTruncatedLines() {
        assertNull(KlyroTerminalLinks.at("https://example.test/" + "a".repeat(2050), 0));
        assertNull(KlyroTerminalLinks.at("https://example.test/ " + "x".repeat(8192), 0));
    }
}
