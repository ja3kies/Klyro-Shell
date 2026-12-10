package com.oryn.terminal.commands;

import android.content.Context;
import android.os.FileObserver;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** Owns opted-in session data independently of Activity recreation. All mutating methods are IO-only. */
public final class PromptEditorSessions {
    private static final String PREFERENCES = "klyro_prompt";
    private static final String ENABLED = "enabled";
    private static PromptEditorSessions instance;
    private static final String[] ASSETS = {"admission.bash", "mailbox.bash", "editor.bash", "start.bash"};
    private final Path exchangeRoot;
    private final CommandSuggestionHistory history;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final LinkedHashSet<Handle> active = new LinkedHashSet<>();

    private PromptEditorSessions(Context context) throws IOException {
        Path root = context.getNoBackupFilesDir().toPath();
        exchangeRoot = root.resolve("command-suggestion-sessions");
        cleanDirectory(exchangeRoot);
        Files.createDirectory(exchangeRoot);
        history = new CommandSuggestionHistory(root);
    }

    private static synchronized PromptEditorSessions get(Context context) throws IOException {
        if (instance == null) instance = new PromptEditorSessions(context.getApplicationContext());
        return instance;
    }

    public static boolean isEnabled(Context context) {
        return context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getBoolean(ENABLED, false);
    }

    public static void setEnabled(Context context, boolean enabled) throws IOException {
        var preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
        var sessions = get(context);
        synchronized (sessions) {
            try {
                if (!enabled) sessions.history.setPrivate(true);
                sessions.history.setEnabled(enabled, LocalDate.now());
                if (!preferences.edit().putBoolean(ENABLED, enabled).commit()) {
                    sessions.history.setPrivate(true);
                    throw new IOException("Unable to save the prompt preference");
                }
                if (enabled) sessions.history.setPrivate(false);
            } finally {
                // Invalidate current ghost text even if a persistent settings write fails.
                sessions.invalidateAll();
            }
        }
    }

    public static void clear(Context context) throws IOException {
        var sessions = get(context);
        synchronized (sessions) {
            sessions.history.clear();
            sessions.invalidateAll();
        }
    }

    public static boolean offerWeeklyReview(Context context, LocalDate today) throws IOException {
        if (!isEnabled(context)) return false;
        return get(context).history.offerReview(today);
    }

    public static Handle openIfEnabled(Context context, File prefix, String workspace) throws IOException {
        if (!isEnabled(context)) return null;
        return get(context).open(context, prefix.toPath(), workspace);
    }

    private synchronized Handle open(Context context, Path prefix, String workspace) throws IOException {
        if (!isEnabled(context) || !history.isCollecting() || active.size() >= 8) return null;
        install(context, prefix);
        Handle handle = new Handle(this, new PromptSessionMailbox(exchangeRoot, workspace, history));
        active.add(handle);
        handle.watcher.startWatching();
        return handle;
    }

    private void invalidateAll() throws IOException {
        IOException failure = null;
        for (Handle handle : active) {
            try {
                handle.mailbox.invalidate();
            } catch (IOException error) {
                failure = error;
            }
        }
        if (failure != null) throw failure;
    }

    private synchronized void consume(Handle handle) {
        if (!active.contains(handle) || handle.closed.get()) return;
        try {
            if (handle.mailbox.consume()) {
                for (Handle other : active) {
                    if (other != handle && !other.closed.get()) other.mailbox.refresh();
                }
            }
        } catch (IOException ignored) {
            // Normal Bash sessions remain usable; never print raw command material.
        }
    }

    private synchronized void release(Handle handle) {
        active.remove(handle);
        try {
            handle.mailbox.close();
        } catch (IOException ignored) {
            // Private residue is removed before the next process uses the exchange.
        }
    }

    @SuppressWarnings("deprecation") // String-path FileObserver supports Android 26–28.
    public static final class Handle implements AutoCloseable {
        private final PromptEditorSessions owner;
        private final PromptSessionMailbox mailbox;
        private final AtomicBoolean closed = new AtomicBoolean(false);
        private final AtomicBoolean queued = new AtomicBoolean(false);
        private final FileObserver watcher;

        private Handle(PromptEditorSessions owner, PromptSessionMailbox mailbox) {
            this.owner = owner;
            this.mailbox = mailbox;
            watcher = new FileObserver(mailbox.directory.toString(), FileObserver.CREATE | FileObserver.MOVED_TO) {
                @Override public void onEvent(int event, String path) {
                    if (!PromptSessionMailbox.EVENT.equals(path) || closed.get()) return;
                    if (queued.compareAndSet(false, true)) owner.worker.execute(() -> {
                        queued.set(false);
                        owner.consume(Handle.this);
                    });
                }
            };
        }

        public File directory() { return mailbox.directory.toFile(); }

        @Override public void close() {
            if (!closed.compareAndSet(false, true)) return;
            watcher.stopWatching();
            owner.worker.execute(() -> owner.release(this));
        }
    }

    private static void install(Context context, Path prefix) throws IOException {
        Path libexec = prefix.resolve("libexec");
        if (!Files.exists(libexec, LinkOption.NOFOLLOW_LINKS)) Files.createDirectory(libexec);
        if (!Files.isDirectory(libexec, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Unsafe prompt path");
        Path root = libexec.resolve("klyro-prompt");
        Path marker = root.resolve(".bundle-1529427-klyro-v1");
        if (Files.exists(root, LinkOption.NOFOLLOW_LINKS)) {
            if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS) ||
                    !Files.isRegularFile(marker, LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("Existing unverified prompt editor");
            }
        } else {
            Path staging = Files.createTempDirectory(libexec, ".klyro-prompt-");
            try {
                try (var input = context.getAssets().open(PromptEditorBundle.ASSET)) {
                    PromptEditorBundle.extract(input, staging.resolve("engine"));
                }
                for (String asset : ASSETS) {
                    try (var input = context.getAssets().open("prompt-editor/" + asset)) {
                        Files.copy(input, staging.resolve(asset));
                    }
                }
                Files.createFile(staging.resolve(marker.getFileName()));
                Files.move(staging, root, StandardCopyOption.ATOMIC_MOVE);
            } finally {
                cleanDirectory(staging);
            }
        }
        // The pinned engine stays immutable, but refresh Klyro's small integration
        // scripts so fixes reach installs created by an earlier app version.
        refreshIntegrationAssets(context, root);
        Path tmp = prefix.resolve("tmp");
        if (!Files.isDirectory(tmp, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Unsafe prompt bind parent");
        Path bind = tmp.resolve("klyro-prompt-mailbox");
        if (!Files.exists(bind, LinkOption.NOFOLLOW_LINKS)) Files.createDirectory(bind);
        if (!Files.isDirectory(bind, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Unsafe prompt bind target");
    }

    private static void refreshIntegrationAssets(Context context, Path root) throws IOException {
        for (String asset : ASSETS) {
            byte[] expected;
            try (var input = context.getAssets().open("prompt-editor/" + asset);
                 var output = new java.io.ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                for (int count; (count = input.read(buffer)) != -1;) output.write(buffer, 0, count);
                expected = output.toByteArray();
            }
            Path target = root.resolve(asset);
            if (Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)
                    && java.util.Arrays.equals(Files.readAllBytes(target), expected)) continue;
            Path staging = Files.createTempFile(root, ".klyro-asset-", ".tmp");
            try {
                Files.write(staging, expected);
                try {
                    Files.move(staging, target, StandardCopyOption.REPLACE_EXISTING,
                            StandardCopyOption.ATOMIC_MOVE);
                } catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
                    Files.move(staging, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(staging);
            }
        }
    }

    private static void cleanDirectory(Path path) throws IOException {
        if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
            try (var children = Files.newDirectoryStream(path)) {
                for (Path child : children) cleanDirectory(child);
            }
        }
        Files.deleteIfExists(path);
    }
}
