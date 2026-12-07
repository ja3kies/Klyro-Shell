package com.oryn.terminal.commands;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.SecureRandom;
import java.util.Arrays;

/**
 * Session-local data channel. Both ends run under the app UID: this scopes ordinary
 * sessions and does not sandbox a hostile program already running as that UID.
 * Never grant capabilities or execute anything based on a mailbox record.
 */
final class PromptSessionMailbox implements AutoCloseable {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int EPOCH_BYTES = 16;
    static final String EVENT = "event";
    static final String SNAPSHOT = "snapshot";

    final Path directory;
    private final String workspace;
    private final CommandSuggestionHistory history;
    private String epoch = newEpoch();
    private long revision;

    PromptSessionMailbox(Path appPrivateRoot, String workspace, CommandSuggestionHistory history)
            throws IOException {
        this.directory = Files.createTempDirectory(appPrivateRoot, "prompt-");
        this.workspace = workspace;
        this.history = history;
        try {
            refresh();
        } catch (IOException error) {
            close();
            throw error;
        }
    }

    synchronized void refresh() throws IOException {
        Path staged = Files.createTempFile(directory, ".snapshot-", ".tmp");
        try {
            StringBuilder contents = new StringBuilder();
            if (history.isCollecting()) {
                contents.append(epoch).append('\n').append(++revision).append('\n');
                for (String line : history.rankedLines(workspace)) contents.append(line).append('\n');
            } else {
                contents.append("-\n");
            }
            Files.write(staged, contents.toString().getBytes(StandardCharsets.UTF_8));
            Files.move(staged, directory.resolve(SNAPSHOT), StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(staged);
        }
    }

    /** Revoke pending events and existing ghosts on consent changes or clearing the store. */
    synchronized void invalidate() throws IOException {
        epoch = newEpoch();
        // An unsuccessful refresh must not leave the old epoch active on disk.
        Files.deleteIfExists(directory.resolve(SNAPSHOT));
        Files.deleteIfExists(directory.resolve(EVENT));
        refresh();
    }

    /** Consume at most one complete event, never poll or interpret terminal output. */
    synchronized boolean consume() throws IOException {
        Path event = directory.resolve(EVENT);
        Path claim = directory.resolve(".claim");
        try {
            Files.move(event, claim, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (NoSuchFileException absent) {
            return false;
        }
        try {
            if (!Files.isRegularFile(claim, LinkOption.NOFOLLOW_LINKS) || !history.isCollecting()) return false;
            byte[] expected = (epoch + "\n").getBytes(StandardCharsets.US_ASCII);
            int limit = expected.length + PromptHistoryEvent.MAX_BYTES;
            var bytes = new ByteArrayOutputStream(limit);
            try (var input = Files.newInputStream(claim, LinkOption.NOFOLLOW_LINKS)) {
                byte[] buffer = new byte[512];
                while (bytes.size() <= limit) {
                    int read = input.read(buffer, 0, Math.min(buffer.length, limit + 1 - bytes.size()));
                    if (read < 0) break;
                    if (read == 0) return false;
                    bytes.write(buffer, 0, read);
                }
            }
            byte[] frame = bytes.toByteArray();
            if (frame.length <= expected.length || frame.length > limit ||
                    !Arrays.equals(expected, Arrays.copyOf(frame, expected.length))) return false;
            boolean recorded = PromptHistoryEvent.record(history, workspace,
                    Arrays.copyOfRange(frame, expected.length, frame.length));
            if (recorded) refresh();
            return recorded;
        } finally {
            Files.deleteIfExists(claim);
        }
    }

    @Override public synchronized void close() throws IOException {
        // Do not follow links or recurse into anything supplied by the shell.
        try (var files = Files.newDirectoryStream(directory)) {
            for (Path file : files) {
                if (!Files.isDirectory(file, LinkOption.NOFOLLOW_LINKS)) Files.deleteIfExists(file);
            }
        }
        Files.deleteIfExists(directory);
    }

    private static String newEpoch() {
        byte[] bytes = new byte[EPOCH_BYTES];
        RANDOM.nextBytes(bytes);
        var text = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            text.append(Character.forDigit((b & 0xFF) >>> 4, 16));
            text.append(Character.forDigit(b & 0xF, 16));
        }
        return text.toString();
    }
}
