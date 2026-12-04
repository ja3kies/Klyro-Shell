package com.oryn.terminal.ui;

import org.junit.Test;
import static org.junit.Assert.*;

public class TerminalActionPolicyTest {
    @Test public void emptyOrPromptOnlyUsesPasteAction() {
        assertFalse(TerminalActionPolicy.hasCopyableOutput(null));
        assertFalse(TerminalActionPolicy.hasCopyableOutput(""));
        assertFalse(TerminalActionPolicy.hasCopyableOutput("   "));
        assertFalse(TerminalActionPolicy.hasCopyableOutput("klyro ~ $"));
        assertFalse(TerminalActionPolicy.hasCopyableOutput("klyro ~/imports $   "));
        assertFalse(TerminalActionPolicy.hasCopyableOutput("klyro ~ $\nklyro ~ $"));
        assertFalse(TerminalActionPolicy.hasCopyableOutput("klyro ~ $\r\nklyro ~/imports $"));
        assertTrue(TerminalActionPolicy.hasCopyableOutput("klyro ~ $\nhello\nklyro ~ $"));
    }

    @Test public void pasteRemainsAccessibleAfterOutputExists() {
        assertTrue(TerminalActionPolicy.shouldSelect(true, false));
        assertFalse("Long press always pastes even with history",
                TerminalActionPolicy.shouldSelect(true, true));
        assertFalse("Blank prompt defaults to paste",
                TerminalActionPolicy.shouldSelect(false, false));
        assertFalse(TerminalActionPolicy.shouldSelect(false, true));
    }

    @Test public void smartKeyDependsOnPtyNotStaleClipboardFlag() {
        assertTrue(TerminalActionPolicy.canUseSmartKey(true, false));
        assertTrue(TerminalActionPolicy.canUseSmartKey(false, true));
        assertFalse(TerminalActionPolicy.canUseSmartKey(false, false));
    }

    @Test public void selectionTailPreservesShortCopyableText() {
        assertEquals("hello", TerminalActionPolicy.selectionTail("hello"));
        assertEquals("", TerminalActionPolicy.selectionTail(null));
        assertEquals("", TerminalActionPolicy.selectionTail(""));
    }

    @Test public void selectionTailIsBounded() {
        String longText = "A".repeat(TerminalActionPolicy.MAX_SELECTION_UTF16_UNITS + 1000);
        String bounded = TerminalActionPolicy.selectionTail(longText);
        assertEquals(TerminalActionPolicy.MAX_SELECTION_UTF16_UNITS, bounded.length());
        assertEquals("A".repeat(TerminalActionPolicy.MAX_SELECTION_UTF16_UNITS), bounded);
    }

    @Test public void selectionTailDoesNotSplitEmojiAtBoundary() {
        String text = "😀" + "x".repeat(TerminalActionPolicy.MAX_SELECTION_UTF16_UNITS - 1);
        String bounded = TerminalActionPolicy.selectionTail(text);
        assertEquals("x".repeat(TerminalActionPolicy.MAX_SELECTION_UTF16_UNITS - 1), bounded);
        assertFalse(Character.isLowSurrogate(bounded.charAt(0)));
    }

    @Test public void outputOrTypedCommandsUsesSelectionAction() {
        assertTrue(TerminalActionPolicy.hasCopyableOutput("hello"));
        assertTrue(TerminalActionPolicy.hasCopyableOutput("klyro ~ $ ls"));
        assertTrue(TerminalActionPolicy.hasCopyableOutput("klyro ~ $\nfile.txt\nklyro ~ $"));
        assertTrue(TerminalActionPolicy.hasCopyableOutput("bash-5.3$"));
    }

    @Test public void oversizedOutputUsesLosslessSmallPagesInNewestFirstOrder() {
        String output = ("klyro ~ $ 😀 é 界  A  B  C\n").repeat(11_500);
        var pages = TerminalActionPolicy.selectionPages(output);
        assertTrue(pages.size() > 10);
        assertEquals(output.length(), pages.get(0).end);
        StringBuilder reconstructed = new StringBuilder();
        for (int i = pages.size() - 1; i >= 0; i--) {
            var page = pages.get(i);
            assertTrue(page.end - page.start <= TerminalActionPolicy.MAX_SELECTION_PAGE_UTF16_UNITS);
            assertFalse(Character.isLowSurrogate(output.charAt(page.start)));
            assertFalse(Character.isHighSurrogate(output.charAt(page.end - 1)));
            reconstructed.append(output, page.start, page.end);
        }
        assertEquals(output, reconstructed.toString());
    }

    @Test public void copySessionAcceptsCompleteMultipageTextWithinClipboardBound() {
        String output = ("klyro ~ $ 😀 é 界  A  B  C\n").repeat(9_000);
        assertTrue(TerminalActionPolicy.selectionPages(output).size() > 1);
        assertTrue(TerminalActionPolicy.canCopySession(output, false));
        assertTrue(TerminalActionPolicy.canCopySession(
                "x".repeat(TerminalActionPolicy.MAX_SESSION_CLIPBOARD_UTF16_UNITS), false));
    }

    @Test public void copySessionRejectsPartialOversizedAndEmptySnapshots() {
        assertFalse(TerminalActionPolicy.canCopySession("latest output only", true));
        assertFalse(TerminalActionPolicy.canCopySession("", false));
        assertFalse(TerminalActionPolicy.canCopySession(null, false));
        assertFalse(TerminalActionPolicy.canCopySession(
                "x".repeat(TerminalActionPolicy.MAX_SESSION_CLIPBOARD_UTF16_UNITS + 1), false));
    }

    @Test public void giantUnbrokenLineKeepsSurrogateBoundaryAndNewestSuffix() {
        String output = "x".repeat(22000) + "😀" + "z".repeat(
                TerminalActionPolicy.MAX_SELECTION_PAGE_UTF16_UNITS - 1);
        var pages = TerminalActionPolicy.selectionPages(output);
        assertEquals(22002, pages.get(0).start);
        assertEquals(22002, pages.get(1).end);
        assertTrue(TerminalActionPolicy.selectionPages("").isEmpty());
    }
}
