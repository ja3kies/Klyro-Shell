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

    // Empty default prompt is not useful terminal output to copy.
    private static final Pattern EMPTY_KLYRO_PROMPT =
            Pattern.compile("klyro[ \\t]+[^\\r\\n]*\\$[ \\t]*",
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
        if (text.isEmpty()) return false;
        java.util.regex.Matcher prompt = EMPTY_KLYRO_PROMPT.matcher(text);
        int start = 0;
        for (int i = 0; i <= text.length(); i++) {
            if (i < text.length() && text.charAt(i) != '\r' && text.charAt(i) != '\n') continue;
            if (!prompt.region(start, i).matches()) return true;
            if (i + 1 < text.length() && text.charAt(i) == '\r' && text.charAt(i + 1) == '\n') i++;
            start = i + 1;
        }
        return false;
    }

    public static boolean canCopySelection(String selection) {
        // Leave room for the UTF-16 Parcel and ClipData metadata in Android IPC.
        return selection != null && selection.length() <= 128 * 1024;
    }
}
