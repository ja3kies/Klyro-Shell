package com.oryn.terminal.commands;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/** In-memory policy. Caller records only a shell-confirmed, history-admitted execution. */
final class CommandSuggestionPolicy {
    private static final int CAPACITY = 256;
    private static final int MAX_LINE = 256;
    private static final int MAX_COUNT = 1_000_000;
    private static final int MIN_REPEATS = 2;
    private static final Pattern SENSITIVE = Pattern.compile(
            "(?i)(?:^|\\s)(?:export\\s|set\\s|(?:builtin\\s+)?history(?:\\s|$)|sshpass(?:\\s|$))"
            + "|(?:^|\\s)[a-z_][a-z0-9_]*="
            + "|(?:authorization|bearer|password|passphrase|passwd|secret|api[_-]?key|token|credential)"
            + "|[a-z][a-z0-9+.-]*://[^/\\s]+@|[a-z0-9_+/=-]{32,}");
    private final Map<Key, Score> local = new LinkedHashMap<>(16, .75f, true);
    private final Map<String, Score> global = new LinkedHashMap<>(16, .75f, true);

    private record Key(String workspace, String line) {}
    private record Score(int launches, int successes) {}

    boolean record(String workspace, String line, int exitStatus) {
        if (exitStatus < 0 || exitStatus > 255 || !learnable(line)
                || (workspace != null && !workspace.isEmpty() && !validLine(workspace))) return false;
        if (workspace != null && !workspace.isEmpty()) {
            increment(local, new Key(workspace, line), exitStatus == 0);
        }
        increment(global, line, exitStatus == 0);
        return true;
    }

    private static boolean learnable(String line) {
        return validLine(line) && !SENSITIVE.matcher(line).find();
    }

    private static boolean validLine(String line) {
        if (line == null || line.isEmpty() || line.length() > MAX_LINE
                || Character.isWhitespace(line.codePointAt(0))) return false;
        return line.codePoints().noneMatch(c -> Character.isISOControl(c)
                || Character.getType(c) == Character.FORMAT);
    }

    private static <T> void increment(Map<T, Score> map, T key, boolean success) {
        Score previous = map.getOrDefault(key, new Score(0, 0));
        map.put(key, new Score(Math.min(MAX_COUNT, previous.launches + 1),
                Math.min(MAX_COUNT, previous.successes + (success ? 1 : 0))));
        if (map.size() > CAPACITY) {
            var eldest = map.keySet().iterator();
            eldest.next();
            eldest.remove();
        }
    }

    String suggest(String workspace, String prefix) {
        if (!validLine(prefix)) return null;
        String best = null;
        Score bestScore = null;
        for (var entry : local.entrySet()) {
            Key key = entry.getKey();
            Score score = entry.getValue();
            if (Objects.equals(workspace, key.workspace) && extendsPrefix(key.line, prefix)
                    && better(score, bestScore)) {
                best = key.line;
                bestScore = score;
            }
        }
        if (best != null) return best;
        for (var entry : global.entrySet()) {
            Score score = entry.getValue();
            if (extendsPrefix(entry.getKey(), prefix) && better(score, bestScore)) {
                best = entry.getKey();
                bestScore = score;
            }
        }
        return best;
    }

    /** Same ranking as suggest(): per workspace first, then global fallback. */
    java.util.List<String> rankedLines(String workspace) {
        var ranked = new java.util.LinkedHashSet<String>();
        appendRanks(local, key -> Objects.equals(workspace, key.workspace) ? key.line : null, ranked);
        appendRanks(global, key -> key, ranked);
        return new java.util.ArrayList<>(ranked);
    }

    private static <T> void appendRanks(Map<T, Score> scores,
                                        java.util.function.Function<T, String> line,
                                        java.util.Set<String> output) {
        var entries = new java.util.ArrayList<>(scores.entrySet());
        java.util.Collections.reverse(entries); // Newest first for exactly tied scores.
        entries.sort((left, right) -> {
            int byUse = Integer.compare(right.getValue().launches, left.getValue().launches);
            return byUse != 0 ? byUse : Integer.compare(right.getValue().successes, left.getValue().successes);
        });
        for (var entry : entries) {
            if (entry.getValue().launches >= MIN_REPEATS) {
                String candidate = line.apply(entry.getKey());
                if (candidate != null) output.add(candidate);
            }
        }
    }

    private static boolean extendsPrefix(String line, String prefix) {
        return line.length() > prefix.length() && line.startsWith(prefix);
    }

    private static boolean better(Score next, Score best) {
        if (next.launches < MIN_REPEATS) return false;
        return best == null || next.launches > best.launches
                || (next.launches == best.launches && next.successes >= best.successes);
    }

    void clear() {
        local.clear();
        global.clear();
    }

    CommandSuggestionPolicy copy() {
        var copy = new CommandSuggestionPolicy();
        copy.local.putAll(local);
        copy.global.putAll(global);
        return copy;
    }

    boolean hasSuggestions() {
        return global.values().stream().anyMatch(score -> score.launches >= MIN_REPEATS)
                || local.values().stream().anyMatch(score -> score.launches >= MIN_REPEATS);
    }

    void write(DataOutputStream out) throws IOException {
        out.writeInt(local.size());
        for (var entry : local.entrySet()) {
            out.writeUTF(entry.getKey().workspace);
            out.writeUTF(entry.getKey().line);
            writeScore(out, entry.getValue());
        }
        out.writeInt(global.size());
        for (var entry : global.entrySet()) {
            out.writeUTF(entry.getKey());
            writeScore(out, entry.getValue());
        }
    }

    static CommandSuggestionPolicy read(DataInputStream in) throws IOException {
        var policy = new CommandSuggestionPolicy();
        for (int n = readSize(in); n > 0; n--) {
            String workspace = in.readUTF(), line = in.readUTF();
            if (!validLine(workspace) || !learnable(line)
                    || policy.local.putIfAbsent(new Key(workspace, line), readScore(in)) != null) {
                throw new IOException("Invalid suggestion entry");
            }
        }
        for (int n = readSize(in); n > 0; n--) {
            String line = in.readUTF();
            if (!learnable(line) || policy.global.putIfAbsent(line, readScore(in)) != null) {
                throw new IOException("Invalid suggestion entry");
            }
        }
        return policy;
    }

    private static int readSize(DataInputStream in) throws IOException {
        int count = in.readInt();
        if (count < 0 || count > CAPACITY) throw new IOException("Invalid suggestion count");
        return count;
    }

    private static Score readScore(DataInputStream in) throws IOException {
        int launches = in.readInt(), successes = in.readInt();
        if (launches < 1 || launches > MAX_COUNT || successes < 0 || successes > launches) {
            throw new IOException("Invalid suggestion score");
        }
        return new Score(launches, successes);
    }

    private static void writeScore(DataOutputStream out, Score score) throws IOException {
        out.writeInt(score.launches);
        out.writeInt(score.successes);
    }

    /** Return the most recent eligible Sunday, or null. A missed Sunday can be offered later. */
    static LocalDate dueWeek(LocalDate today, LocalDate enabledSince, LocalDate lastOffered,
                             boolean hasSuggestions) {
        LocalDate anchor = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY));
        if (!hasSuggestions || anchor.isBefore(enabledSince)
                || (lastOffered != null && !anchor.isAfter(lastOffered))) return null;
        return anchor;
    }
}
