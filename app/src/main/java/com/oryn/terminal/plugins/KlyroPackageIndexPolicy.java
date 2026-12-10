package com.oryn.terminal.plugins;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Only typed APT operations with literal user input enter the private runtime. */
public final class KlyroPackageIndexPolicy {
    private static final Pattern PACKAGE = Pattern.compile("[a-z0-9][a-z0-9+.-]{1,63}");
    private static final Pattern VERSION = Pattern.compile("[0-9][A-Za-z0-9.+:~\\-]{0,127}");
    private static final String LISTS = "/data/data/com.termux/files/usr/var/lib/apt/lists/";
    public enum Operation { INSTALLED, INDEXES, SEARCH, POLICY, MADISON, REFRESH, INSTALL, UPGRADE, NPM_INSTALLED, PIP_INSTALLED }

    public static final class Entry {
        public final String id;
        public final String description;
        Entry(String id, String description) { this.id = id; this.description = description; }
    }

    public static final class Candidate {
        public final String id;
        public final String version;
        public final String source;
        Candidate(String id, String version, String source) {
            this.id = id; this.version = version; this.source = source;
        }
    }

    private KlyroPackageIndexPolicy() {}

    public static String packageId(String id) {
        if (id == null || !PACKAGE.matcher(id).matches()) throw new IllegalArgumentException("Invalid package name.");
        return id;
    }

    public static String searchPattern(String raw) {
        if (raw == null) return null;
        String cleaned = raw.trim().toLowerCase(Locale.ROOT);
        if (!PACKAGE.matcher(cleaned).matches()) return null;
        // APT's POSIX ERE mode does not support Pattern.quote()'s Java syntax.
        return cleaned.replace(".", "\\.").replace("+", "\\+");
    }

    public static List<String> installArguments(String id, String version) {
        if (version == null || !VERSION.matcher(version).matches()) {
            throw new IllegalArgumentException("Invalid package version.");
        }
        String name = packageId(id);
        // Klyro offers JDK 17 for headless Gradle; GUI/X11 add-ons are a separate package.
        if (name.equals("openjdk-17")) {
            return Arrays.asList("install", "-y", "--no-install-recommends", name + "=" + version);
        }
        return Arrays.asList("install", "-y", name + "=" + version);
    }

    /** APT may add required dependencies, but cannot remove, downgrade or change held packages. */
    public static List<String> upgradeArguments() {
        return Arrays.asList("upgrade", "-y", "--no-remove", "--with-new-pkgs",
                "-o", "APT::Get::Allow-Downgrades=false",
                "-o", "APT::Get::Allow-Change-Held-Packages=false",
                "-o", "Dpkg::Options::=--force-confold");
    }

    public static List<Entry> searchResults(String output, int maxItems) {
        var found = new LinkedHashMap<String, Entry>();
        for (String line : output.split("\\r?\\n")) {
            int divider = line.indexOf(" - ");
            if (divider < 0) continue;
            String id = line.substring(0, divider).trim();
            if (!PACKAGE.matcher(id).matches()) continue;
            String description = line.substring(divider + 3).trim();
            if (description.length() > 200) description = description.substring(0, 200);
            found.putIfAbsent(id, new Entry(id, description));
            if (found.size() >= maxItems) break;
        }
        return new ArrayList<>(found.values());
    }

    public static Candidate indexedCandidate(String id, String policy, String available) {
        packageId(id);
        String candidate = null;
        for (String line : policy.split("\\r?\\n")) {
            String trimmed = line.trim();
            if (trimmed.startsWith("Candidate: ")) {
                candidate = trimmed.substring("Candidate: ".length());
                break;
            }
        }
        if (candidate == null || !VERSION.matcher(candidate).matches()) return null;
        for (String line : available.split("\\r?\\n")) {
            String[] columns = line.split("\\|", -1);
            if (columns.length != 3 || !id.equals(columns[0].trim()) || !candidate.equals(columns[1].trim())) continue;
            String source = columns[2].trim();
            if (source.length() <= 300 && (source.startsWith("https://") || source.startsWith("http://"))
                    && source.endsWith(" Packages")) return new Candidate(id, candidate, source);
        }
        return null;
    }

    public static List<String> indexTargets(String output) {
        var filenames = new ArrayList<String>();
        for (String line : output.split("\\r?\\n")) {
            if (line.isEmpty()) continue;
            if (line.startsWith("W: ") || line.startsWith("N: ")) continue;
            String[] values = line.split("\\t", -1);
            if (values.length != 2 || !values[0].equals("yes") || !values[1].startsWith(LISTS)) {
                throw new IllegalArgumentException("APT returned an index that is not trusted.");
            }
            String name = values[1].substring(LISTS.length());
            if (!name.matches("[A-Za-z0-9][A-Za-z0-9._%+:~-]{1,250}")) {
                throw new IllegalArgumentException("APT returned an invalid package index path.");
            }
            filenames.add(name);
        }
        return filenames;
    }
}
