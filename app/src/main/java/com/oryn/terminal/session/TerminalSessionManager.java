package com.oryn.terminal.session;

import android.content.Context;

import com.oryn.terminal.core.OrynPaths;
import com.oryn.terminal.root.KlyroSuSupport;
import com.oryn.terminal.commands.PromptEditorSessions;
import com.oryn.terminal.core.KlyroDiagnostics;
import com.oryn.terminal.workspace.KlyroWorkspaceCatalog;
import com.oryn.terminal.termux.TermuxBootstrapInstaller;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Creates Bash sessions only when Oryn's own bootstrap and private proot
 * executable are both present. It never falls back to the installed Termux app.
 */
public final class TerminalSessionManager {
    private static final String VERIFY_MARKER = "__KLYRO_BASH_START_OK__";
    private static final int VERIFY_TIMEOUT_SECONDS = 20;
    private static final int MAX_DIAGNOSTIC_BYTES = 16 * 1024;


    public static final class VerificationResult {
        public final boolean bashStarted;
        public final boolean uidValid;
        public final boolean aptResponds;
        public final boolean pkgResponds;
        public final boolean hasWarnings;
        public final int exitCode;
        public final String diagnostics;

        VerificationResult(boolean bashStarted, boolean uidValid, boolean aptResponds,
                           boolean pkgResponds, int exitCode, String diagnostics,
                           boolean hasWarnings) {
            this.bashStarted = bashStarted;
            this.uidValid = uidValid;
            this.aptResponds = aptResponds;
            this.pkgResponds = pkgResponds;
            this.hasWarnings = hasWarnings;
            this.exitCode = exitCode;
            this.diagnostics = diagnostics == null ? "" : diagnostics;
        }

        public boolean isEnvironmentReady() {
            return exitCode == 0 && bashStarted && uidValid && aptResponds && pkgResponds;
        }
    }

    private final Context app;
    private final OrynPaths paths;
    private final TermuxBootstrapInstaller bootstrap;

    public TerminalSessionManager(Context context) throws IOException {
        this.app = context.getApplicationContext();
        this.paths = new OrynPaths(
                app.getFilesDir(),
                new File(app.getApplicationInfo().nativeLibraryDir)
        );
        this.bootstrap = new TermuxBootstrapInstaller(paths,
                () -> com.oryn.terminal.termux.KlyroSharedStorage.primaryIfGranted(app));
        this.paths.prepareLayout();
    }

    public String getReadinessMessage() {
        if (!paths.isBootstrapInstalled()) {
            return "Klyro's private Bash environment is not installed yet.";
        }
        if (!paths.isProotInstalled()) {
            return "Bootstrap is installed, but Klyro's complete private PRoot runtime is missing.";
        }
        return "Runtime installed · Bash startup has not been verified on this device.";
    }

    public boolean isRuntimeInstalled() {
        return paths.isBootstrapInstalled() && paths.isProotInstalled();
    }

    /** Runs Bash and verifies UID plus both Termux package-manager entry points. */
    public synchronized VerificationResult verifyBash() throws IOException {
        return verifyBash(true);
    }

    /** Diagnostics bypasses user startup hooks; ordinary setup still checks login startup. */
    public synchronized VerificationResult verifyBash(boolean useLoginProfile) throws IOException {
        if (!isRuntimeInstalled()) {
            throw new IOException("Klyro's private bootstrap and APK-native PRoot runtime are required.");
        }
        File stdoutFile = File.createTempFile("klyro-check-out-", ".log", paths.getTmp());
        File stderrFile;
        try {
            stderrFile = File.createTempFile("klyro-check-err-", ".log", paths.getTmp());
        } catch (IOException error) {
            if (!stdoutFile.delete()) {
                android.util.Log.w("KlyroVerify", "Cannot clear first temporary probe log");
            }
            throw error;
        }
        Process process = null;
        File pidFile = null;
        String nonce = freshVerificationMarker();
        try {
            pidFile = File.createTempFile("klyro-check-pid-", ".txt", paths.getTmp());
            String[] command = bootstrap.buildVerificationCommand(nonce);
            if (!useLoginProfile) command = withoutVerificationLoginProfile(command);
            ProcessBuilder builder = new ProcessBuilder(buildVerificationLauncher(command, pidFile));
            builder.directory(paths.getRoot());
            builder.redirectOutput(stdoutFile);
            builder.redirectError(stderrFile);
            builder.environment().clear();
            builder.environment().putAll(buildHostEnvironment(paths));
            process = builder.start();

            boolean finished;
            try {
                finished = process.waitFor(VERIFY_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            } catch (InterruptedException interrupted) {
                stopVerification(process, pidFile, nonce);
                Thread.currentThread().interrupt();
                throw new IOException("Klyro environment verification was interrupted.", interrupted);
            }
            if (!finished) {
                stopVerification(process, pidFile, nonce);
                throw new IOException("Klyro environment verification timed out after "
                        + VERIFY_TIMEOUT_SECONDS + " seconds. "
                        + diagnostics(stdoutFile, stderrFile, -1));
            }

            int exitCode = process.exitValue();
            String stdout = readOutput(stdoutFile);
            String stderr = readOutput(stderrFile);
            boolean bashStarted = hasExactLine(stdout, nonce)
                    && hasExactLine(stdout, "KLYRO_PATHS_OK");
            boolean uidValid = hasExactLine(stdout, "KLYRO_UID_OK");
            boolean aptResponds = hasExactLine(stdout, "KLYRO_APT_OK");
            boolean pkgResponds = hasExactLine(stdout, "KLYRO_PKG_OK");
            return new VerificationResult(
                    bashStarted, uidValid, aptResponds, pkgResponds, exitCode,
                    diagnostics(stdout, stderr, exitCode), !stderr.isEmpty());
        } finally {
            if (process != null && process.isAlive()) stopVerification(process, pidFile, nonce);
            if (pidFile != null && !pidFile.delete() && pidFile.exists()) {
                android.util.Log.w("KlyroVerify", "Cannot clear PID probe file");
            }
            if (!stdoutFile.delete() && stdoutFile.exists()) {
                android.util.Log.w("KlyroVerify", "Cannot clear stdout probe log");
            }
            if (!stderrFile.delete() && stderrFile.exists()) {
                android.util.Log.w("KlyroVerify", "Cannot clear stderr probe log");
            }
        }
    }

    static String[] withoutVerificationLoginProfile(String[] command) throws IOException {
        int login = command.length - 3;
        if (login < 1 || !"--login".equals(command[login]) || !"-c".equals(command[login + 1])) {
            throw new IOException("Unexpected Bash verification command layout.");
        }
        ArrayList<String> localProbe = new ArrayList<>(Arrays.asList(command));
        localProbe.set(login, "--noprofile");
        localProbe.add(login + 1, "--norc");
        return localProbe.toArray(new String[0]);
    }

    static String[] buildVerificationLauncher(String[] command, File pidFile) {
        ArrayList<String> launcher = new ArrayList<>(Arrays.asList(
                "/system/bin/sh", "-c", "printf '%s\\n' \"$$\" > \"$1\" || exit 125; shift; exec \"$@\"",
                "klyro-verify", pidFile.getAbsolutePath()));
        launcher.addAll(Arrays.asList(command));
        return launcher.toArray(new String[0]);
    }

    private static void stopVerification(Process process, File pidFile, String nonce) {
        try {
            if (process.isAlive() && pidFile != null) {
                int pid = Integer.parseInt(readOutput(pidFile));
                // Match this nonce before signalling; a stale/tampered PID file cannot select another probe.
                if (pid > 0 && readOutput(new File("/proc/" + pid + "/cmdline")).contains(nonce)) {
                    android.system.Os.kill(pid, android.system.OsConstants.SIGQUIT);
                    if (process.waitFor(2, TimeUnit.SECONDS)) return;
                }
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (IOException | NumberFormatException | android.system.ErrnoException error) {
            android.util.Log.w("KlyroVerify", "Cannot stop PRoot probe gracefully: " + error.getMessage());
        }
        if (process.isAlive()) process.destroyForcibly();
    }

    /** Must satisfy bootstrap's [A-Z0-9_] validation, even for hex UUID a-f. */
    static String freshVerificationMarker() {
        return VERIFY_MARKER + UUID.randomUUID().toString()
                .replace("-", "").toUpperCase(Locale.ROOT);
    }

    /** Prevent partial diagnostic text from being mistaken for a successful probe. */
    static boolean hasExactLine(String output, String marker) {
        if (output == null || marker == null || marker.isEmpty()) return false;
        for (String line : output.split("\\r?\\n")) {
            if (marker.equals(line)) return true;
        }
        return false;
    }

    private static String diagnostics(String stdout, String stderr, int exitCode) {
        return "Exit code: " + exitCode
                + "\nSTDOUT:\n" + safeDiagnostics(stdout)
                + "\nSTDERR:\n" + safeDiagnostics(stderr);
    }

    static String safeDiagnostics(String raw) {
        if (raw == null || raw.isEmpty()) return "(empty)";
        StringBuilder cleaned = new StringBuilder(Math.min(raw.length(), MAX_DIAGNOSTIC_BYTES));
        for (int i = 0; i < raw.length() && cleaned.length() < MAX_DIAGNOSTIC_BYTES; i++) {
            char c = raw.charAt(i);
            if (c == '\n' || c == '\t' ||
                    (c >= 0x20 && c != 0x7f && !Character.isISOControl(c))) {
                cleaned.append(c);
            }
        }
        if (raw.length() > MAX_DIAGNOSTIC_BYTES) cleaned.append("\n[output truncated]");
        return KlyroDiagnostics.sanitize(cleaned.toString());
    }

    private static String diagnostics(File stdout, File stderr, int exitCode) throws IOException {
        return diagnostics(readOutput(stdout), readOutput(stderr), exitCode);
    }

    private static String readOutput(File file) throws IOException {
        try (FileInputStream input = new FileInputStream(file);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int total = 0;
            int count;
            while ((count = input.read(buffer)) != -1 && total < MAX_DIAGNOSTIC_BYTES) {
                int accepted = Math.min(count, MAX_DIAGNOSTIC_BYTES - total);
                output.write(buffer, 0, accepted);
                total += accepted;
            }
            return output.toString(StandardCharsets.UTF_8.name()).trim();
        }
    }

    public com.termux.terminal.TerminalSession startBash(
            String name,
            com.termux.terminal.TerminalSessionClient client
    ) throws IOException {
        return startBash(name, client, null);
    }

    public com.termux.terminal.TerminalSession startBash(
            String name, com.termux.terminal.TerminalSessionClient client, String workspaceName
    ) throws IOException {
        return startBash(name, client, workspaceName, null);
    }

    /** Only normal interactive tabs opt in; bootstrap and diagnostic commands never do. */
    public com.termux.terminal.TerminalSession startBash(
            String name, com.termux.terminal.TerminalSessionClient client,
            String workspaceName, String suggestionWorkspace
    ) throws IOException {
        if (!isRuntimeInstalled()) {
            throw new IOException("Klyro's private bootstrap and complete PRoot runtime are required.");
        }

        if (client == null) throw new IllegalArgumentException("TerminalSessionClient is required.");
        // Use the maintained Termux PTY + VT terminal engine, but only Oryn-owned paths.
        String[] command = bootstrap.buildLoginCommand(workspaceName);
        if (suggestionWorkspace != null && client instanceof OrynTerminalSessionClient
                && PromptEditorSessions.isEnabled(app)) {
            PromptEditorSessions.Handle editor = null;
            boolean retained = false;
            try {
                editor = PromptEditorSessions.openIfEnabled(app, paths.getPrefix(), suggestionWorkspace);
                if (editor != null) {
                    String[] optedIn = bootstrap.buildSuggestionLoginCommand(command, editor.directory());
                    ((OrynTerminalSessionClient) client).ownPromptEditor(editor);
                    retained = true;
                    command = optedIn;
                }
            } catch (IOException unavailable) {
                // Optional feature; keep the known-good ordinary Bash launch.
            } finally {
                if (editor != null && !retained) editor.close();
            }
        }

        return startInteractive(name, client, command, "Bash");
    }

    public com.termux.terminal.TerminalSession startSsh(com.oryn.terminal.ssh.KopaSshProfile profile,
            com.termux.terminal.TerminalSessionClient client) throws IOException {
        if (profile == null || client == null) throw new IllegalArgumentException("Profile and client are required.");
        if (!isRuntimeInstalled()) throw new IOException("The private runtime is not ready.");
        return startInteractive(profile.name, client, bootstrap.buildSshCommand(profile), "SSH");
    }

    private com.termux.terminal.TerminalSession startInteractive(
            String name, com.termux.terminal.TerminalSessionClient client, String[] command, String fallbackName
    ) {
        // Optional MagiskSU for ordinary Klyro Bash only; SSH and other launchers are unchanged.
        KlyroSuSupport.PreparedRoot rootSupport;
        if ("Bash".equals(fallbackName)) {
            // Android-native discovery; no root request. Without MagiskSU original argv/env are returned.
            rootSupport = KlyroSuSupport.prepareRoot(paths, command);
        } else {
            rootSupport = KlyroSuSupport.PreparedRoot.unavailable(command, "Root shim not applicable.");
        }
        command = rootSupport.command;
        // JNI calls execvp(cmd, argv): argv[0] must name the executable, not the first option.
        String[] args = buildTerminalArgv(command);
        Map<String, String> hostEnvironment = new LinkedHashMap<>(buildHostEnvironment(paths));
        hostEnvironment.putAll(rootSupport.environment);
        String[] environment = new String[hostEnvironment.size()];
        int index = 0;
        for (Map.Entry<String, String> entry : hostEnvironment.entrySet()) {
            environment[index++] = entry.getKey() + "=" + entry.getValue();
        }

        com.termux.terminal.TerminalSession session =
                new com.termux.terminal.TerminalSession(
                        command[0],
                        paths.getRoot().getAbsolutePath(),
                        args,
                        environment,
                        com.termux.terminal.TerminalEmulator.KLYRO_TRANSCRIPT_ROWS,
                        client
                );
        String displayName = KlyroWorkspaceCatalog.cleanName(name);
        session.mSessionName = displayName.isEmpty() ? fallbackName : displayName;
        return session;
    }

    static String[] buildTerminalArgv(String[] command) {
        if (command == null || command.length == 0 || command[0] == null
                || command[0].trim().isEmpty()) {
            throw new IllegalArgumentException("A complete command with argv[0] is required.");
        }
        for (String item : command) {
            if (item == null || item.indexOf('\0') >= 0) {
                throw new IllegalArgumentException("Command arguments must be non-null and NUL-free.");
            }
        }
        return Arrays.copyOf(command, command.length);
    }

    /** Host-side environment for proot; all writable paths stay inside Oryn. */
    static Map<String, String> buildHostEnvironment(OrynPaths paths) {
        Map<String, String> environment = new LinkedHashMap<>();
        environment.put("HOME", paths.getHome().getAbsolutePath());
        environment.put("TMPDIR", paths.getTmp().getAbsolutePath());
        environment.put("LD_LIBRARY_PATH", paths.getProotDependencyDir().getAbsolutePath()
                + File.pathSeparator + paths.getProotLibDir().getAbsolutePath());
        environment.put("PROOT_LOADER", paths.getProotLoader().getAbsolutePath());
        environment.put("PROOT_TMP_DIR", paths.getTmp().getAbsolutePath());
        environment.put("PATH", "/system/bin:/system/xbin:/vendor/bin");
        environment.put("ANDROID_ROOT", "/system");
        environment.put("ANDROID_DATA", "/data");
        environment.put("TERM", "xterm-256color");
        environment.put("COLORTERM", "truecolor");
        environment.put("LANG", "en_US.UTF-8");
        environment.put("LC_ALL", "en_US.UTF-8");
        return Collections.unmodifiableMap(environment);
    }

    /** Builds a headless package-manager process for the catalog; never writes into a PTY. */
    public ProcessBuilder newCatalogPackageProcess(
            com.oryn.terminal.plugins.KlyroPackageIndexPolicy.Operation operation, String value, String version
    ) throws IOException {
        ProcessBuilder builder = new ProcessBuilder(bootstrap.buildPackageCommand(operation, value, version));
        builder.directory(paths.getRoot());
        builder.environment().clear();
        builder.environment().putAll(buildHostEnvironment(paths));
        return builder.redirectErrorStream(true);
    }

    public OrynPaths getPaths() {
        return paths;
    }
}
