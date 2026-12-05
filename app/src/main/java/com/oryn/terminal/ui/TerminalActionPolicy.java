package com.oryn.terminal.ui;

import java.util.regex.Pattern;

/** Pure policy for deciding when the terminal's extra key can select output. */
public final class TerminalActionPolicy {
    private TerminalActionPolicy() {}
    public static final int MAX_SELECTION_UTF16_UNITS = 2 * 1024 * 1024;

    public static boolean runIfCurrent(Long expected, Long current, boolean running, Runnable action) {
        if (expected == null || expected <= 0 || !expected.equals(current) || !running) return false;
        action.run();
        return true;
    }

    public static boolean pasteIfCurrent(Long expected, Long current, boolean running, String text,
                                         java.util.function.Predicate<String> insert) {
        if (!ClipboardPastePolicy.canPaste(text)) return false;
        if (expected == null || expected <= 0 || !expected.equals(current) || !running) return false;
        return insert.test(text);
    }

    /**
     * Queue a reviewed single-line command with Enter. The caller must perform
     * separate confirmation for state-changing commands. No shell text is
     * generated here; this only validates transport and terminal identity.
     */
    public static boolean runCommandIfCurrent(Long expected, Long current, boolean promptAvailable,
                                                String command, java.util.function.Predicate<String> submit) {
        if (command == null || command.trim().isEmpty() || command.indexOf('\t') >= 0
                || command.indexOf('\n') >= 0 || command.indexOf('\r') >= 0
                || !ClipboardPastePolicy.canPaste(command)
                || ClipboardPastePolicy.requiresConfirmation(command)) return false;
        if (expected == null || expected <= 0 || !expected.equals(current) || !promptAvailable) return false;
        return submit.test(command.trim());
    }

    /** Palette templates are single-line literal inserts, never shell submissions. */
    public static boolean insertCommandIfCurrent(Long expected, Long current, boolean promptAvailable,
                                                   String template, java.util.function.Predicate<String> insert) {
        if (template == null || template.trim().isEmpty() || template.indexOf('\t') >= 0
                || ClipboardPastePolicy.requiresConfirmation(template)) return false;
        return pasteIfCurrent(expected, current, promptAvailable, template, insert);
    }

    /**
     * Keep the latest bounded output only. Avoid retaining an entire huge PTY
     * scrollback in Compose state and never split a surrogate pair.
     */
    public static String selectionTail(String text) {
        if (text == null || text.isEmpty()) return "";
        if (text.length() <= MAX_SELECTION_UTF16_UNITS) return text;
        int start = text.length() - MAX_SELECTION_UTF16_UNITS;
        if (start > 0 && Character.isLowSurrogate(text.charAt(start)) &&
                Character.isHighSurrogate(text.charAt(start - 1))) start++;
        return text.substring(start);
    }



    /** Bound Android text layout and clipboard transactions independently of the snapshot. */
    public static final int MAX_SELECTION_PAGE_UTF16_UNITS = 16 * 1024;

    // Clipboard crosses Android Binder; UTF-16 text plus parcel metadata stays
    // comfortably below the nominal 1 MiB shared transaction buffer.
    public static final int MAX_SESSION_CLIPBOARD_UTF16_UNITS = 256 * 1024;

    /** Do not label a truncated or otherwise partial snapshot "the session". */
    public static boolean canCopySession(String output, boolean truncated) {
        return !truncated && output != null && !output.isEmpty()
                && output.length() <= MAX_SESSION_CLIPBOARD_UTF16_UNITS;
    }

    public static final class SelectionPage {
        public final int start;
        public final int end;
        SelectionPage(int start, int end) { this.start = start; this.end = end; }
    }

    /** Newest page first. The exact text, including newlines, can be reconstructed. */
    public static java.util.List<SelectionPage> selectionPages(String text) {
        java.util.List<SelectionPage> pages = new java.util.ArrayList<>();
        for (int end = text.length(); end > 0; ) {
            int start = Math.max(0, end - MAX_SELECTION_PAGE_UTF16_UNITS);
            if (start > 0) {
                for (int boundary = start; boundary < Math.min(start + 512, end - 1); boundary++) {
                    if (text.charAt(boundary) == '\n') {
                        start = boundary + 1;
                        break;
                    }
                }
                if (Character.isLowSurrogate(text.charAt(start)) &&
                        Character.isHighSurrogate(text.charAt(start - 1))) start++;
            }
            pages.add(new SelectionPage(start, end));
            end = start;
        }
        return pages;
    }

    // Empty default prompt is not useful terminal output to copy.
    private static final Pattern EMPTY_KLYRO_PROMPT =
            Pattern.compile("^(?:klyro[ \\t]+[^\\r\\n]*\\$[ \\t]*(?:\\r?\\n|\\r|$))+$",
                    Pattern.CASE_INSENSITIVE);

    /**
     * Single smart key: short tap selects when there is output and pastes when
     * blank. Long press ALWAYS pastes, including after a command produced
     * history. Actual clipboard contents are validated at execution time.
     */
    public static boolean shouldSelect(boolean copyableOutput, boolean longPress) {
        return copyableOutput && !longPress;
    }

    public static boolean canUseSmartKey(boolean copyableOutput, boolean livePty) {
        return copyableOutput || livePty;
    }

    public static boolean hasCopyableOutput(String transcript) {
        if (transcript == null) return false;
        String text = transcript.trim();
        return !text.isEmpty() && !EMPTY_KLYRO_PROMPT.matcher(text).matches();
    }
}
