package com.oryn.terminal.termux;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Read-only reconciliation of a user-selected apt-mark showmanual export. */
final class TermuxMigrationPackagePlan {
    private static final int MAX_BYTES = 64 * 1024;
    private static final int MAX_PACKAGES = 2_000;
    private static final Pattern NAME = Pattern.compile("[a-z0-9][a-z0-9+.-]{1,127}");

    static final class Plan {
        private final List<String> alreadyInstalled;
        private final List<String> available;
        private final List<String> unavailable;

        private Plan(List<String> alreadyInstalled, List<String> available, List<String> unavailable) {
            this.alreadyInstalled = Collections.unmodifiableList(alreadyInstalled);
            this.available = Collections.unmodifiableList(available);
            this.unavailable = Collections.unmodifiableList(unavailable);
        }

        List<String> alreadyInstalled() { return alreadyInstalled; }
        List<String> available() { return available; }
        List<String> unavailable() { return unavailable; }
    }

    static Plan read(InputStream source, Set<String> installed, Set<String> availableInVerifiedIndex)
            throws IOException {
        byte[] bytes = new byte[MAX_BYTES];
        int used = 0;
        while (used < bytes.length) {
            int read = source.read(bytes, used, bytes.length - used);
            if (read < 0) break;
            if (read == 0) throw new IOException("Package list did not advance");
            used += read;
        }
        if (used == bytes.length && source.read() != -1) {
            throw new IOException("Package list is too large");
        }

        Set<String> names = new LinkedHashSet<>();
        for (String line : new String(bytes, 0, used, StandardCharsets.US_ASCII).split("\\r?\\n")) {
            if (line.isEmpty()) continue;
            if (!NAME.matcher(line).matches()) throw new IOException("Invalid package list entry");
            names.add(line);
            if (names.size() > MAX_PACKAGES) throw new IOException("Too many packages");
        }
        if (names.isEmpty()) throw new IOException("Package list is empty");

        List<String> present = new ArrayList<>();
        List<String> ready = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (String name : names) {
            if (installed.contains(name)) present.add(name);
            else if (availableInVerifiedIndex.contains(name)) ready.add(name);
            else missing.add(name);
        }
        return new Plan(present, ready, missing);
    }

    private TermuxMigrationPackagePlan() {}
}
