package com.oryn.terminal.commands;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Local suggestion history. Own exactly one instance per process; construct it and call
 * disk-backed mutation methods off the UI thread. Supply Android's no-backup directory,
 * never the terminal home. Prefix lookup reads only a published memory snapshot.
 */
final class CommandSuggestionHistory {
    private static final String FILE = "command-suggestions-v1";
    private static final int MAGIC = 0x4B535531;
    private static final long NONE = Long.MIN_VALUE;
    private static final long MAX_BYTES = 1_048_576;
    private record State(LocalDate enabledSince, LocalDate lastOffered, boolean privateMode, CommandSuggestionPolicy policy) {}

    private final Path file;
    private final Path staged;
    private volatile State state;
    private boolean privacySavePending;

    CommandSuggestionHistory(Path noBackupDirectory) throws IOException {
        file = noBackupDirectory.resolve(FILE);
        staged = file.resolveSibling(FILE + ".new");
        Files.deleteIfExists(staged);
        state = load();
    }

    synchronized void setEnabled(boolean enabled, LocalDate today) throws IOException {
        var current = state;
        if ((current.enabledSince != null) == enabled) return;
        commit(new State(enabled ? Objects.requireNonNull(today) : null,
                current.lastOffered, current.privateMode, current.policy));
    }

    synchronized void setPrivate(boolean enabled) throws IOException {
        var current = state;
        if (current.privateMode == enabled && !privacySavePending) return;
        var updated = new State(current.enabledSince, current.lastOffered, enabled, current.policy);
        if (enabled) {
            // Stop the current process immediately even if saving the preference fails.
            state = updated;
            privacySavePending = true;
        }
        commit(updated);
    }

    synchronized boolean recordConfirmed(String workspace, String line, int exitStatus) throws IOException {
        var current = state;
        if (current.privateMode || current.enabledSince == null) return false;
        var updated = current.policy.copy();
        if (!updated.record(workspace, line, exitStatus)) return false;
        commit(new State(current.enabledSince, current.lastOffered, current.privateMode, updated));
        return true;
    }

    String suggest(String workspace, String prefix) {
        var current = state;
        return current.privateMode || current.enabledSince == null ? null : current.policy.suggest(workspace, prefix);
    }

    boolean isCollecting() {
        var current = state;
        return !current.privateMode && current.enabledSince != null;
    }

    java.util.List<String> rankedLines(String workspace) {
        var current = state;
        return current.privateMode || current.enabledSince == null
                ? java.util.Collections.emptyList() : current.policy.rankedLines(workspace);
    }

    synchronized boolean offerReview(LocalDate today) throws IOException {
        var current = state;
        if (current.privateMode || current.enabledSince == null) return false;
        var week = CommandSuggestionPolicy.dueWeek(today, current.enabledSince,
                current.lastOffered, current.policy.hasSuggestions());
        if (week == null) return false;
        commit(new State(current.enabledSince, week, current.privateMode, current.policy));
        return true;
    }

    synchronized void clear() throws IOException {
        var current = state;
        commit(new State(current.enabledSince, current.lastOffered, current.privateMode, new CommandSuggestionPolicy()));
    }

    private State load() {
        try {
            if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) && Files.size(file) <= MAX_BYTES) {
                try (var in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
                    if (in.readInt() == MAGIC) {
                        var enabled = date(in.readLong());
                        var offered = date(in.readLong());
                        int privacyFlag = in.readUnsignedByte();
                        var policy = CommandSuggestionPolicy.read(in);
                        if (privacyFlag <= 1 && in.read() == -1) {
                            return new State(enabled, offered, privacyFlag == 1, policy);
                        }
                    }
                }
            }
        } catch (IOException | DateTimeException invalid) {
            // Corrupt local data must not enable collection or expose command text in logs.
        }
        return new State(null, null, false, new CommandSuggestionPolicy());
    }

    private void commit(State updated) throws IOException {
        try {
            try (var out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(staged,
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)))) {
                out.writeInt(MAGIC);
                out.writeLong(epoch(updated.enabledSince));
                out.writeLong(epoch(updated.lastOffered));
                out.writeBoolean(updated.privateMode);
                updated.policy.write(out);
            }
            Files.move(staged, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            state = updated;
            privacySavePending = false;
        } finally {
            Files.deleteIfExists(staged);
        }
    }

    private static LocalDate date(long epoch) {
        return epoch == NONE ? null : LocalDate.ofEpochDay(epoch);
    }

    private static long epoch(LocalDate day) {
        return day == null ? NONE : day.toEpochDay();
    }
}
