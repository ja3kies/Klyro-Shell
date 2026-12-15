package com.oryn.terminal.root;

import android.content.Context;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Root command service hosted by Shizuku (runs in the Shizuku server process,
 * so it inherits the global mount namespace where the Magisk runtime is
 * visible even when app processes cannot see it).
 */
public class KopaRootService extends IKopaRootService.Stub {

    private static final int CHUNK = 8192;

    private final ConcurrentHashMap<Integer, ShellSession> shells = new ConcurrentHashMap<>();
    private final AtomicInteger nextSessionId = new AtomicInteger(1);

    public KopaRootService() {
    }

    public KopaRootService(Context context) {
    }

    @Override
    public void execStreaming(String command, IKopaRootCallback callback) {
        if (callback == null) return;
        new Thread(() -> runExec(command == null ? "" : command, callback), "kopa-root-exec").start();
    }

    private void runExec(String command, IKopaRootCallback callback) {
        Process process = null;
        try {
            process = new ProcessBuilder("/system/bin/sh", "-c", command).start();
            Process running = process;
            Thread stdout = pump(running.getInputStream(), 0, false, callback);
            Thread stderr = pump(running.getErrorStream(), 0, true, callback);
            int code = running.waitFor();
            joinQuietly(stdout);
            joinQuietly(stderr);
            callback.onExit(0, code);
        } catch (Throwable failure) {
            if (process != null) process.destroy();
            try {
                String message = "Kopa root exec failed: " + failure.getMessage() + "\n";
                callback.onOutput(0, message.getBytes(StandardCharsets.UTF_8), true);
                callback.onExit(0, 127);
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public int openShell(IKopaRootCallback callback) {
        int sessionId = nextSessionId.getAndIncrement();
        ShellSession session = new ShellSession(sessionId, callback);
        try {
            ProcessBuilder builder = new ProcessBuilder("/system/bin/sh", "-i");
            builder.environment().put("TERM", "xterm-256color");
            builder.environment().put("PS1", "klyro-root # ");
            session.process = builder.start();
            session.stdin = session.process.getOutputStream();
            shells.put(sessionId, session);
            pump(session.process.getInputStream(), sessionId, false, callback);
            new Thread(() -> {
                int code;
                try {
                    code = session.process.waitFor();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    code = 130;
                }
                shells.remove(sessionId);
                try {
                    callback.onExit(sessionId, code);
                } catch (Throwable ignored) {
                }
            }, "kopa-root-shell-wait").start();
            return sessionId;
        } catch (Throwable failure) {
            try {
                String message = "Kopa root shell failed: " + failure.getMessage() + "\n";
                callback.onOutput(sessionId, message.getBytes(StandardCharsets.UTF_8), true);
                callback.onExit(sessionId, 127);
            } catch (Throwable ignored) {
            }
            return -1;
        }
    }

    @Override
    public void writeShellInput(int sessionId, byte[] data) {
        ShellSession session = shells.get(sessionId);
        if (session == null || data == null) return;
        try {
            session.stdin.write(data);
            session.stdin.flush();
        } catch (IOException closed) {
            closeShell(sessionId);
        }
    }

    @Override
    public void closeShell(int sessionId) {
        ShellSession session = shells.remove(sessionId);
        if (session == null) return;
        try {
            session.stdin.close();
        } catch (Throwable ignored) {
        }
        if (session.process != null) session.process.destroy();
    }

    @Override
    public void destroy() {
        for (Integer sessionId : shells.keySet()) closeShell(sessionId);
    }

    private Thread pump(InputStream input, int sessionId, boolean stderr, IKopaRootCallback callback) {
        Thread thread = new Thread(() -> {
            byte[] buffer = new byte[CHUNK];
            try {
                int read;
                while ((read = input.read(buffer)) >= 0) {
                    if (read == 0) continue;
                    byte[] chunk = new byte[read];
                    System.arraycopy(buffer, 0, chunk, 0, read);
                    try {
                        callback.onOutput(sessionId, chunk, stderr);
                    } catch (Throwable dead) {
                        return;
                    }
                }
            } catch (IOException streamClosed) {
                // Process ended; the exit path reports completion.
            }
        }, "kopa-root-pump");
        thread.start();
        return thread;
    }

    private static void joinQuietly(Thread thread) {
        if (thread == null) return;
        try {
            thread.join(1000);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private static final class ShellSession {
        final int id;
        final IKopaRootCallback callback;
        Process process;
        OutputStream stdin;

        ShellSession(int id, IKopaRootCallback callback) {
            this.id = id;
            this.callback = callback;
        }
    }
}
