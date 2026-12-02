package com.oryn.terminal.workspace;

import com.oryn.terminal.core.OrynPaths;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

/** Validates a saved project folder and maps it to the existing private HOME bind. */
public final class KlyroWorkspaceDirectory {
    public static final int MAX_CHARS = 240;

    private KlyroWorkspaceDirectory() {}

    /** Null is invalid; empty means HOME. Keep path characters literal. */
    public static String relativePath(String input) {
        if (input == null || input.length() > MAX_CHARS) return null;
        if (input.isEmpty() || input.equals(".") || input.equals("~") || input.equals("~/")) return "";
        String relative = input.startsWith("~/") ? input.substring(2) : input;
        if (relative.endsWith("/")) relative = relative.substring(0, relative.length() - 1);
        return !relative.isEmpty() && validStoredPath(relative) ? relative : null;
    }

    /** Make a stored leading tilde literal when the folder is shown in the editable field. */
    public static String editorText(String stored) {
        return stored.equals("~") || stored.startsWith("~/") ? "~/" + stored : stored;
    }

    /** Stored paths are relative and literal; only text entered by the user has HOME shorthand. */
    static boolean validStoredPath(String relative) {
        if (relative == null || relative.length() > MAX_CHARS) return false;
        if (relative.isEmpty()) return true;
        if (relative.trim().isEmpty()) return false;
        for (String part : relative.split("/", -1)) {
            if (part.isEmpty() || part.equals(".") || part.equals("..")) return false;
            if (part.codePoints().anyMatch(cp -> {
                int kind = Character.getType(cp);
                return Character.isISOControl(cp) || kind == Character.FORMAT
                    || kind == Character.SURROGATE || kind == Character.LINE_SEPARATOR
                    || kind == Character.PARAGRAPH_SEPARATOR;
            })) return false;
        }
        return true;
    }

    /** Run on IO, at each launch, so a moved or replaced folder never falls back to HOME. */
    public static String guestPath(File home, String configured) throws Unavailable {
        if (!validStoredPath(configured)) throw new Unavailable();
        String relative = configured;
        if (relative.isEmpty()) return OrynPaths.TERMUX_VIRTUAL_HOME;
        Path directory = home.toPath();
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) throw new Unavailable();
        for (String part : relative.split("/")) {
            directory = directory.resolve(part);
            if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) throw new Unavailable();
        }
        return OrynPaths.TERMUX_VIRTUAL_HOME + "/" + relative;
    }

    public static final class Unavailable extends IOException {
        private Unavailable() { super("The saved workspace folder is unavailable."); }
    }
}
