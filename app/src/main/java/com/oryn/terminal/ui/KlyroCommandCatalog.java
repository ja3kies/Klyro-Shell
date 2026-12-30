package com.oryn.terminal.ui;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Curated command reference. Every insertion is literal shell text without Enter. */
public final class KlyroCommandCatalog {
    public static final class Entry {
        public final String command;
        public final String insertion;
        public final String purpose;
        public final String category;
        public final String note;
        public final boolean insertable;
        public final boolean caution;

        private Entry(String command, String insertion, String purpose, String category,
                      String note, boolean insertable, boolean caution) {
            this.command = command;
            this.insertion = insertion;
            this.purpose = purpose;
            this.category = category;
            this.note = note;
            this.insertable = insertable;
            this.caution = caution;
        }
    }

    private KlyroCommandCatalog() {}

    private static Entry builtin(String command, String insertion, String purpose) {
        return new Entry(command, insertion, purpose, "Bash built-ins",
                "Available in the active Bash shell", true, false);
    }

    private static Entry pkg(String command, String insertion, String purpose, boolean caution) {
        return new Entry(command, insertion, purpose, "Packages",
                "Requires Klyro's private pkg runtime", true, caution);
    }

    private static Entry utility(String command, String insertion, String purpose) {
        return new Entry(command, insertion, purpose, "Utilities",
                "Availability depends on installed packages", true, false);
    }

    private static final List<Entry> ENTRIES;
    static {
        List<Entry> commands = new ArrayList<>();
        commands.add(builtin("pwd", "pwd", "Show the current directory"));
        commands.add(builtin("cd", "cd ", "Change directory (add a path)"));
        commands.add(utility("ls", "ls -la", "List files, including hidden files"));
        commands.add(builtin("echo", "echo ", "Print text or a variable"));
        commands.add(builtin("printf", "printf ", "Format output precisely"));
        commands.add(builtin("history", "history", "Show Bash command history"));
        commands.add(builtin("help", "help", "Open Bash built-in command help"));
        commands.add(builtin("jobs", "jobs", "Show background jobs in this shell"));
        commands.add(builtin("fg", "fg", "Resume a job in the foreground"));
        commands.add(builtin("bg", "bg", "Resume a stopped job in the background"));
        commands.add(builtin("exit", "exit", "Leave the active shell; this closes its tab"));
        commands.add(pkg("pkg search", "pkg search ", "Find an available package", false));
        commands.add(pkg("pkg install", "pkg install ", "Install a package in private storage", true));
        commands.add(pkg("pkg update", "pkg update", "Refresh package repository metadata", true));
        commands.add(pkg("pkg upgrade", "pkg upgrade", "Upgrade installed packages", true));
        commands.add(pkg("pkg list-installed", "pkg list-installed", "List installed packages", false));
        commands.add(utility("clear", "clear", "Clear the shell screen"));
        commands.add(new Entry("su", "su",
                "Open a root shell via Magisk (Kopa bridge); su -c runs one command",
                "Utilities", "Provided by Kopa's Magisk root bridge; requires Magisk",
                true, false));
        commands.add(utility("git status", "git status", "Show repository changes"));
        commands.add(utility("python", "python", "Open Python if installed"));
        commands.add(utility("node", "node", "Open Node.js if installed"));
        commands.add(new Entry("klyro-chart", "klyro-chart --demo",
                "Plot numeric samples offline", "Utilities",
                "Klyro private runtime; use --ascii if Braille is not visible. The demo only runs after Enter.",
                true, false));
        commands.add(new Entry("termux-info", "klyro-info",
                "Show private Klyro environment details", "Klyro Android integration",
                "Read-only Klyro equivalent; does not inspect the separate Termux app.",
                true, false));
        commands.add(new Entry("termux-change-repo", "termux-change-repo",
                "Configure Termux repository mirrors", "Repository tools",
                "Only if the command exists in Klyro's private prefix", true, true));
        commands.add(new Entry("termux-setup-storage", "klyro-setup-storage",
                "Request Android shared storage access", "Klyro Android integration",
                "Without arguments or with --shared, requests Android shared storage permission for new terminal sessions. Use --folder for scoped imports. No command is run until you press Enter.",
                true, true));
        ENTRIES = Collections.unmodifiableList(commands);
    }

    public static List<Entry> all() { return ENTRIES; }

    public static List<Entry> search(String query) {
        if (query == null) return ENTRIES;
        if (query.codePointCount(0, query.length()) > KlyroCommandSearch.MAX_QUERY_LENGTH) return Collections.emptyList();
        if (query.trim().isEmpty()) return ENTRIES;
        List<Entry> matching = new ArrayList<>();
        for (Entry entry : ENTRIES) {
            if (KlyroCommandSearch.matches(query, entry.command,
                    entry.purpose + " " + entry.category + " " + entry.note)) {
                matching.add(entry);
            }
        }
        return matching;
    }

    /**
     * Check for installed command files in Klyro's own prefix. A present file
     * does not prove execution succeeds, but absent files are not advertised
     * as installed. Bash built-ins are supplied by the live Bash session.
     */
    public static boolean isInstalled(Entry entry, File privatePrefix) {
        if (entry == null || !entry.insertable) return false;
        if ("Bash built-ins".equals(entry.category)) return true;
        if (privatePrefix == null) return false;
        String command = entry.insertion.trim().split(" ", 2)[0];
        if (!command.matches("[A-Za-z0-9_-]+")) return false;
        File binary = new File(new File(privatePrefix, "bin"), command);
        return Files.isRegularFile(binary.toPath());
    }

    public static String safeInsertion(Entry entry) {
        if (entry == null || !entry.insertable || entry.insertion == null) return "";
        if (entry.insertion.indexOf('\n') >= 0 || entry.insertion.indexOf('\r') >= 0 ||
                entry.insertion.indexOf('\0') >= 0) return "";
        return entry.insertion;
    }
}
