package com.oryn.terminal.termux;

import android.content.Context;
import android.os.Build;

import com.oryn.terminal.core.OrynPaths;
import com.oryn.terminal.core.KlyroDiagnostics;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.charset.CharacterCodingException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.StandardOpenOption;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Installs a pinned official Termux bootstrap into Oryn's private sandbox.
 *
 * The Termux paths below are virtual paths required by upstream binaries.
 * proot will bind Oryn's private usr/home directories onto those paths;
 * this installer never reads, writes, or creates files in Termux's app data.
 */
public final class TermuxBootstrapInstaller {
    public interface Listener {
        void onProgress(String stage, int percent);
        void onComplete(boolean success, String message);
    }

    public static final String BOOTSTRAP_TAG = "bootstrap-2026.10.25-r1+apt.android-7";
    public static final String BOOTSTRAP_ASSET = "bootstrap-aarch64.zip";
    public static final String BOOTSTRAP_SHA256 =
            "964e0473a9fa881600927c0151b99896089fb595b81afdcd74b1a6743b8b5889";
    public static final String BOOTSTRAP_URL =
            "https://github.com/termux/termux-packages/releases/download/"
                    + "bootstrap-2026.10.25-r1%2Bapt.android-7/bootstrap-aarch64.zip";

    private static final long MAX_ARCHIVE_BYTES = 80L * 1024L * 1024L;
    private static final long MAX_EXTRACTED_BYTES = 700L * 1024L * 1024L;
    private static final int MAX_ENTRIES = 150000;
    private static final long DOWNLOAD_DEADLINE_NANOS = java.util.concurrent.TimeUnit.MINUTES.toNanos(4);
    private static final long EXTRACTION_DEADLINE_NANOS = java.util.concurrent.TimeUnit.MINUTES.toNanos(8);

    private final OrynPaths paths;
    private final java.util.function.Supplier<File> sharedPrimary;
    // Process-wide guard survives Activity recreation and prevents two writers
    // replacing the same bootstrap staging directory concurrently.
    private static final AtomicBoolean installing = new AtomicBoolean(false);
    private volatile String lastErrorDetails;

    public static boolean isBusy() { return installing.get(); }

    public String getLastErrorDetails() {
        return lastErrorDetails;
    }

    public TermuxBootstrapInstaller(Context context) throws IOException {
        this(new OrynPaths(
                context.getApplicationContext().getFilesDir(),
                new File(context.getApplicationContext().getApplicationInfo().nativeLibraryDir)
        ));
    }

    public TermuxBootstrapInstaller(OrynPaths paths) {
        this(paths, () -> null);
    }

    public TermuxBootstrapInstaller(OrynPaths paths, java.util.function.Supplier<File> sharedPrimary) {
        if (paths == null || sharedPrimary == null) throw new IllegalArgumentException("Paths and storage policy required");
        this.paths = paths;
        this.sharedPrimary = sharedPrimary;
    }

    public boolean isInstalled() {
        return paths.isBootstrapInstalled();
    }

    /** Safely updates only the generated legacy prompt in an existing private profile. */
    public void migrateShellProfile() throws IOException {
        if (isInstalled()) {
            KlyroStorageCommandBridge.installHelper(paths.getPrefix());
            KlyroTermuxInfo.installHelper(paths.getPrefix());
            KlyroChart.installHelper(paths.getPrefix());
            writeKlyroBashProfile(new File(paths.getHome(), ".bashrc"));
        }
    }

    /** Installs asynchronously. Listener callbacks run on the installer thread. */
    public void install(Listener listener) {
        if (!installing.compareAndSet(false, true)) {
            complete(listener, false, "Bootstrap installation is already running.");
            return;
        }
        lastErrorDetails = null;
        Thread worker = new Thread(() -> {
            try {
                installInternal(listener);
            } catch (Exception error) {
                lastErrorDetails = KlyroDiagnostics.summarize(error);
                complete(listener, false,
                        "Klyro couldn't finish setting up its private environment. "
                        + "Your existing Termux installation was not modified. You can retry.");
            } finally {
                installing.set(false);
            }
        }, "oryn-bootstrap-installer");
        worker.start();
    }

    private void installInternal(Listener listener) throws Exception {
        if (!"aarch64".equals(archName())) {
            throw new IOException("This build currently supports ARM64 (aarch64) only.");
        }

        paths.prepareLayout();
        File archive = new File(paths.getRoot(), BOOTSTRAP_ASSET);
        File partial = new File(paths.getRoot(), BOOTSTRAP_ASSET + ".part");
        File staging = paths.getStagingPrefix();
        File prefix = paths.getPrefix();
        File previous = paths.getPreviousPrefix();

        // Recover if Android killed the app during the two-rename activation.
        recoverPrefix(prefix, previous);

        if (isValidArchive(archive)) {
            progress(listener, "Verified cached bootstrap archive", 12);
        } else {
            archive.delete();
            partial.delete();
            progress(listener, "Downloading official Termux bootstrap", 3);
            download(BOOTSTRAP_URL, partial, listener);
            String digest = sha256(partial);
            if (!BOOTSTRAP_SHA256.equals(digest)) {
                partial.delete();
                throw new IOException("Bootstrap SHA-256 mismatch; archive rejected.");
            }
            move(partial.toPath(), archive.toPath());
            progress(listener, "Bootstrap checksum verified", 18);
        }

        paths.deletePrivateTree(staging);
        if (!staging.mkdirs() && !staging.isDirectory()) {
            throw new IOException("Cannot create staging directory.");
        }

        progress(listener, "Extracting into isolated staging directory", 22);
        int extracted = extractArchive(archive, staging);
        if (extracted < 1) throw new IOException("Bootstrap archive is empty.");

        progress(listener, "Creating Termux-compatible symlinks", 82);
        createSymlinks(staging);

        File bash = new File(staging, "bin/bash");
        File pkg = new File(staging, "bin/pkg");
        File apt = new File(staging, "bin/apt");
        if (!bash.isFile() || !pkg.isFile() || !apt.isFile()) {
            throw new IOException("Bootstrap validation failed (bash/pkg/apt missing).");
        }
        bash.setExecutable(true, false);
        pkg.setExecutable(true, false);
        apt.setExecutable(true, false);

        File stagingTmp = new File(staging, "tmp");
        if (!stagingTmp.mkdirs() && !stagingTmp.isDirectory()) {
            throw new IOException("Cannot create the private Termux TMPDIR.");
        }

        KlyroStorageCommandBridge.installHelper(staging);
        KlyroTermuxInfo.installHelper(staging);
        KlyroChart.installHelper(staging);
        writeIfAbsent(new File(staging, ".oryn-bootstrap-version"),
                BOOTSTRAP_TAG + "\n");

        // Swap only within Oryn's private filesDir. Restore the old prefix if
        // the final rename fails; never touch /data/data/com.termux.
        boolean replaced = prefix.exists();
        activatePrefix(staging, prefix, previous);
        // Only mutate user profiles once the staged runtime has been activated.
        // A failed extraction or prefix swap must leave existing shell settings intact.
        writeKlyroBashProfile(new File(paths.getHome(), ".bashrc"));
        writeIfAbsent(new File(paths.getHome(), ".profile"),
                "[ -f \"$HOME/.bashrc\" ] && . \"$HOME/.bashrc\"\n");
        progress(listener, "Klyro environment installed and validated", 100);
        complete(listener, true, "Installed " + BOOTSTRAP_TAG
                + " (ARM64, " + extracted + " files) in Klyro private storage."
                + (replaced ? " Previous packages and files retained in /usr.previous; review before another repair." : ""));
    }

    static void recoverPrefix(File prefix, File previous) throws IOException {
        rejectLinkedPrefix(prefix, previous);
        if (!prefix.exists() && previous.exists()) move(previous.toPath(), prefix.toPath());
        if (previous.exists()) {
            throw new IOException("Previous environment backup exists at /usr.previous. "
                    + "Archive or review it before repairing again; no files were removed.");
        }
    }

    static void activatePrefix(File staging, File prefix, File previous) throws IOException {
        rejectLinkedPrefix(staging, prefix, previous);
        if (!staging.isDirectory()) throw new IOException("Staged prefix is not a directory.");
        if (previous.exists()) throw new IOException("Refusing to overwrite previous environment backup.");
        if (prefix.exists()) move(prefix.toPath(), previous.toPath());
        try {
            move(staging.toPath(), prefix.toPath());
        } catch (IOException swapError) {
            if (previous.exists() && !prefix.exists()) move(previous.toPath(), prefix.toPath());
            throw swapError;
        }
        // A prefix may contain user projects and installed packages, not just bootstrap files.
    }

    private static void rejectLinkedPrefix(File... files) throws IOException {
        for (File file : files) {
            if (Files.isSymbolicLink(file.toPath())) throw new IOException("Refusing a linked prefix transaction path.");
        }
    }

    public static String archName() {
        for (String abi : Build.SUPPORTED_ABIS) {
            if ("arm64-v8a".equals(abi)) return "aarch64";
        }
        return "unsupported";
    }

    /**
     * Constructs the future proot argv. The virtual /data/data/com.termux
     * paths are destinations inside Oryn's rootfs, not host filesystem paths.
     */
    public String[] buildLoginCommand() throws IOException {
        return buildLoginCommand(null);
    }

    public String[] buildLoginCommand(String workspaceName) throws IOException {
        String cwd = com.oryn.terminal.workspace.WorkspaceStartDirectory.resolve(
                paths.getHome(), OrynPaths.TERMUX_VIRTUAL_HOME, workspaceName);
        File shared = sharedPrimary.get();
        if (shared != null) {
            try {
                // Refresh newly added standard links for existing installs after storage permission was granted.
                KlyroSharedStorage.createHomeLinks(paths.getHome());
            } catch (IOException storageLinkFailure) {
                android.util.Log.w("KlyroStorage", "Could not refresh shared-storage links: "
                        + storageLinkFailure.getMessage());
            }
        }
        String magiskTmp = resolveMagiskTmpForProot();
        try {
            prepareRootShellBridge(shared, magiskTmp);
        } catch (IOException bridgeUnavailable) {
            // Root support is optional; a bridge conflict must never prevent an ordinary shell from starting.
            android.util.Log.w("KlyroRootBridge", "Root bridge unavailable: " + bridgeUnavailable.getMessage());
        }
        return buildCommand(null, cwd, shared, magiskTmp, OrynPaths.TERMUX_VIRTUAL_HOME, false);
    }

    /** Starts the stock interactive client directly, without Bash or shared-storage binds. */
    public String[] buildSshCommand(com.oryn.terminal.ssh.KopaSshProfile profile) throws IOException {
        java.nio.file.Path ssh = paths.getPrefix().toPath().resolve("bin/ssh");
        if (!Files.isRegularFile(ssh, java.nio.file.LinkOption.NOFOLLOW_LINKS) || !Files.isExecutable(ssh)) {
            throw new SshLaunchUnavailable(SshLaunchUnavailable.Reason.CLIENT);
        }
        if (profile.keyName != null &&
                !com.oryn.terminal.ssh.KopaSshProfile.isPrivateKey(paths.getHome().toPath(), profile.keyName)) {
            throw new SshLaunchUnavailable(SshLaunchUnavailable.Reason.KEY);
        }
        java.util.List<String> login = java.util.Arrays.asList(
                buildCommand(null, OrynPaths.TERMUX_VIRTUAL_HOME, null));
        java.util.ArrayList<String> argv = new java.util.ArrayList<>(
                login.subList(0, login.size() - 2)); // Replace private Bash and --login, not PRoot env.
        argv.add(OrynPaths.TERMUX_VIRTUAL_PREFIX + "/bin/ssh");
        java.util.Collections.addAll(argv, profile.arguments(OrynPaths.TERMUX_VIRTUAL_HOME));
        return argv.toArray(new String[0]);
    }

    public static final class SshLaunchUnavailable extends IOException {
        public enum Reason { CLIENT, KEY }
        public final Reason reason;
        public SshLaunchUnavailable(Reason reason) {
            super("SSH launch unavailable");
            this.reason = reason;
        }
    }

    /** Adds the opted-in editor and its session-private mailbox to an ordinary login argv. */
    public String[] buildSuggestionLoginCommand(String[] login, File mailbox) throws IOException {
        final String prefix = OrynPaths.TERMUX_VIRTUAL_PREFIX;
        final String root = prefix + "/libexec/klyro-prompt";
        final String guestMailbox = prefix + "/tmp/klyro-prompt-mailbox";
        if (!mailbox.isDirectory() || Files.isSymbolicLink(mailbox.toPath())
                || mailbox.getAbsolutePath().contains(":")) throw new IOException("Unsafe prompt mailbox");
        var args = new java.util.ArrayList<>(java.util.Arrays.asList(login));
        int workingDirectory = args.indexOf("-w");
        if (workingDirectory < 0 || !args.get(args.size() - 1).equals("--login")) {
            throw new IOException("An interactive login argv is required");
        }
        args.add(workingDirectory, "-b");
        args.add(workingDirectory + 1, mailbox.getAbsolutePath() + ":" + guestMailbox + "!");
        args.add(args.size() - 2, "KLYRO_PROMPT_MAILBOX=" + guestMailbox);
        args.add(args.size() - 2, "PROMPT_COMMAND=unset PROMPT_COMMAND; "
                + "export USER=${USER:-$(id -un)}; "
                + "if [[ -r '" + root + "/start.bash' && ! -L '" + root + "/start.bash' ]]; "
                + "then builtin source '" + root + "/start.bash'; fi");
        return args.toArray(new String[0]);
    }

    /** Builds the same isolated login path with a one-shot marker for startup verification. */
    public String[] buildVerificationCommand(String marker) throws IOException {
        if (marker == null || !marker.matches("[A-Z0-9_]{1,64}")) {
            throw new IllegalArgumentException("A safe verification marker is required.");
        }
        return buildCommand(marker, OrynPaths.TERMUX_VIRTUAL_HOME, null);
    }

    /** Reuse the private Termux argv; never source the shell profile or evaluate catalog input. */
    public String[] buildPackageCommand(
            com.oryn.terminal.plugins.KlyroPackageIndexPolicy.Operation op, String value, String version
    ) throws IOException {
        java.util.List<String> login = java.util.Arrays.asList(buildCommand(null, OrynPaths.TERMUX_VIRTUAL_HOME, null));
        java.util.ArrayList<String> command = new java.util.ArrayList<>(
                login.subList(0, login.size() - 2)); // trailing Bash and --login
        String bin = OrynPaths.TERMUX_VIRTUAL_PREFIX + "/bin/";
        command.add("LC_ALL=C");
        switch (op) {
            case INSTALLED:
                java.util.Collections.addAll(command, bin + "dpkg-query", "-W",
                        "-f=${binary:Package}\\t${db:Status-Status}\\t${Version}\\n");
                break;
            case INDEXES:
                java.util.Collections.addAll(command, bin + "apt-get", "indextargets", "--format",
                        "$(TRUSTED)\t$(FILENAME)", "Created-By: Packages");
                break;
            case SEARCH:
                String literal = com.oryn.terminal.plugins.KlyroPackageIndexPolicy.searchPattern(value);
                if (literal == null) throw new IllegalArgumentException("Invalid package query.");
                java.util.Collections.addAll(command, bin + "apt-cache", "search", "--names-only", "--", literal);
                break;
            case POLICY:
            case MADISON:
                java.util.Collections.addAll(command, bin + "apt-cache",
                        op == com.oryn.terminal.plugins.KlyroPackageIndexPolicy.Operation.POLICY ? "policy" : "madison",
                        "--", com.oryn.terminal.plugins.KlyroPackageIndexPolicy.packageId(value));
                break;
            case NPM_INSTALLED:
                java.util.Collections.addAll(command, bin + "npm", "list", "--global", "--depth=0",
                        "--json", "--offline", "--ignore-scripts", "--no-audit", "--no-fund",
                        "--update-notifier=false", "--loglevel=silent");
                break;
            case PIP_INSTALLED:
                java.util.Collections.addAll(command, "PYTHONSAFEPATH=1", bin + "python", "-m", "pip",
                        "list", "--format=json", "--no-index", "--disable-pip-version-check");
                break;
            case REFRESH:
                java.util.Collections.addAll(command, bin + "apt-get", "-o", "APT::Update::Error-Mode=any",
                        "-o", "Acquire::AllowInsecureRepositories=false",
                        "-o", "Acquire::AllowDowngradeToInsecureRepositories=false", "update");
                break;
            case INSTALL:
            case UPGRADE:
                java.util.Collections.addAll(command, "DEBIAN_FRONTEND=noninteractive", bin + "apt-get",
                        "-o", "APT::Status-Fd=1", "--no-remove", "-o", "APT::Get::AllowUnauthenticated=false",
                        "-o", "Acquire::AllowInsecureRepositories=false",
                        "-o", "Acquire::AllowDowngradeToInsecureRepositories=false");
                if (op == com.oryn.terminal.plugins.KlyroPackageIndexPolicy.Operation.UPGRADE) {
                    if (value != null || version != null) throw new IllegalArgumentException("Unexpected upgrade argument.");
                    command.addAll(com.oryn.terminal.plugins.KlyroPackageIndexPolicy.upgradeArguments());
                } else {
                    command.addAll(com.oryn.terminal.plugins.KlyroPackageIndexPolicy.installArguments(value, version));
                }
                break;
        }
        return command.toArray(new String[0]);
    }

    private String[] buildCommand(String verificationMarker, String workingDirectory, File shared) throws IOException {
        return buildCommand(verificationMarker, workingDirectory, shared,
                resolveMagiskTmpForProot(), OrynPaths.TERMUX_VIRTUAL_HOME, false);
    }

    private String[] buildCommand(String verificationMarker, String workingDirectory, File shared,
                                  String magiskTmp, String guestHome, boolean rootMode) throws IOException {
        if (!isInstalled()) throw new IOException("Klyro bootstrap is not installed.");
        if (!paths.isProotInstalled()) {
            throw new IOException("Klyro's APK-native PRoot runtime is not installed yet.");
        }
        String prefix = OrynPaths.TERMUX_VIRTUAL_PREFIX;
        String home = OrynPaths.TERMUX_VIRTUAL_HOME;

        java.util.ArrayList<String> args = new java.util.ArrayList<>();
        args.add(paths.getProot().getAbsolutePath());
        args.add("--link2symlink");
        args.add("--kill-on-exit");
        args.add("-r");
        args.add(paths.getRoot().getAbsolutePath());
        addBind(args, "/dev");
        addBind(args, "/proc");
        addBind(args, "/sys");
        if (rootMode) {
            addRootSupportBinds(args, magiskTmp, path -> new File(path).isDirectory());
        } else {
            addMagiskRuntimeBind(args, magiskTmp, path -> new File(path).isDirectory());
        }
        addBind(args, "/system");
        addBindIfPresent(args, "/apex");
        addBindIfPresent(args, "/vendor");
        addBindIfPresent(args, "/product");
        // Android's linker reads its generated config from /linkerconfig. Bind only the
        // read-only, system-owned config files (never the directory), and only if they exist.
        addLinkerConfigBinds(args, hostFile -> new File(hostFile).isFile());
        for (String hostFile : LINKER_CONFIG_FILES) {
            if (new File(hostFile).isFile()) paths.ensureFileBindTarget(hostFile);
        }
        args.add("-b");
        args.add(paths.getPrefix().getAbsolutePath() + ":" + prefix);
        args.add("-b");
        args.add(paths.getHome().getAbsolutePath() + ":" + home);
        KlyroSharedStorage.addInteractiveBind(args, shared);
        args.add("-w");
        args.add(workingDirectory);
        args.add("/usr/bin/env");
        args.add("-i");
        args.add("HOME=" + guestHome);
        args.add("PREFIX=" + prefix);
        String rootHelperBin = prefix + "/libexec/klyro-root/bin";
        // Kopa's su bridge must precede both Magisk's applet and Termux's no-root stub.
        args.add("PATH=" + rootHelperBin + ":" + prefix + "/bin:"
                + (magiskTmp == null ? "" : magiskTmp + ":")
                + "/system/bin:/system/xbin:" + guestHome + "/bin:" + guestHome + "/.local/bin");
        File rootLauncher = new File(paths.getFilesDir(), "klyro-runtime/magisk-root-launcher.sh");
        args.add("KLYRO_MAGISK_SU=" + (magiskTmp == null ? "" : magiskTmp + "/su"));
        args.add("KLYRO_MAGISK_VISIBLE=" + (magiskTmp != null ? "1" : "0"));
        args.add("KOPA_ROOT_MANAGER=" + com.oryn.terminal.root.RootEnvironment.INSTANCE.getManagerKind().name());
        args.add("KLYRO_ROOT_LAUNCHER=" + rootLauncher.getAbsolutePath());
        if (rootMode) args.add("KLYRO_ROOT=1");
        args.add("TERM=xterm-256color");
        args.add("COLORTERM=truecolor");
        // Keep the configured signed HTTPS source instead of probing/randomizing upstream mirrors.
        args.add("TERMUX_PKG_NO_MIRROR_SELECT=1");
        args.add("LANG=en_US.UTF-8");
        args.add("LC_ALL=en_US.UTF-8");
        args.add("TMPDIR=" + (rootMode ? guestHome + "/.tmp" : prefix + "/tmp"));
        args.add("LD_PRELOAD=" + prefix + "/lib/libtermux-exec.so");
        args.add(prefix + "/bin/bash");
        args.add("--login");
        if (verificationMarker != null) {
            args.add("-c");
            args.add("printf '%s\\n' '" + verificationMarker + "'; "
                    + "if [[ \"$HOME\" == '" + home + "' && \"$PREFIX\" == '" + prefix + "' "
                    + "&& \"$TMPDIR\" == '" + prefix + "/tmp' "
                    + "&& -d \"$HOME\" && -d \"$PREFIX/bin\" && -d \"$TMPDIR\" "
                    + "&& -x '" + prefix + "/bin/bash' ]]; "
                    + "then printf '%s\\n' 'KLYRO_PATHS_OK'; "
                    + "else printf '%s\\n' 'KLYRO_PATHS_INVALID'; exit 24; fi; "
                    + "uid=\"$(id -u)\"; "
                    + "if [[ \"$uid\" =~ ^[0-9]+$ ]] && [ \"$uid\" -ne 0 ]; "
                    + "then printf '%s\\n' 'KLYRO_UID_OK'; "
                    + "else printf 'KLYRO_UID_INVALID=%s\\n' \"$uid\"; exit 21; fi; "
                    + "if apt --version >/dev/null 2>&1; then printf '%s\\n' 'KLYRO_APT_OK'; "
                    + "else printf '%s\\n' 'KLYRO_APT_FAILED'; exit 22; fi; "
                    + "if command -v pkg >/dev/null 2>&1 && pkg list-installed >/dev/null 2>&1; "
                    + "then printf '%s\\n' 'KLYRO_PKG_OK'; "
                    + "else printf '%s\\n' 'KLYRO_PKG_FAILED'; exit 23; fi");
        }
        return args.toArray(new String[0]);
    }

    static final String[] LINKER_CONFIG_FILES = {
            "/linkerconfig/ld.config.txt",
            "/linkerconfig/com.android.art/ld.config.txt"
    };

    static void addLinkerConfigBinds(java.util.List<String> args,
                                     java.util.function.Predicate<String> hostFileExists) {
        for (String hostFile : LINKER_CONFIG_FILES) {
            if (hostFileExists.test(hostFile)) addBind(args, hostFile);
        }
    }

    private static void addBind(java.util.List<String> args, String hostPath) {
        args.add("-b");
        args.add(hostPath);
    }

    static void addRootSupportBinds(java.util.List<String> args, String magiskTmp,
                                    java.util.function.Predicate<String> directoryExists) {
        // /data is exposed only to the explicitly authorized root PRoot session.
        if (directoryExists.test("/data")) addBind(args, "/data");
        addMagiskRuntimeBind(args, magiskTmp, directoryExists);
    }

    static void addMagiskRuntimeBind(java.util.List<String> args, String magiskTmp,
                                     java.util.function.Predicate<String> directoryExists) {
        // Bind only the verified Magisk tmpfs. Never assume /sbin or expose /root.
        if (magiskTmp != null && magiskTmp.startsWith("/")
                && directoryExists.test(magiskTmp)) addBind(args, magiskTmp);
    }

    private String resolveMagiskTmpForProot() {
        String magiskTmp = MagiskRuntimeLocator.findMagiskTmp();
        if (magiskTmp == null) return null;
        try {
            paths.ensureDirectoryBindTarget(magiskTmp);
            return magiskTmp;
        } catch (IOException unsafeTarget) {
            android.util.Log.w("KlyroRootBridge",
                    "Magisk runtime path cannot be safely bound: " + unsafeTarget.getMessage());
            return null;
        }
    }

    private void prepareRootShellBridge(File shared, String magiskTmp) throws IOException {
        File rootHome = ensureManagedDirectory(paths.getHome(), ".suroot");
        ensureManagedDirectory(rootHome, ".tmp");
        writeIfAbsent(new File(rootHome, ".bashrc"),
                "# Klyro root shell profile\n"
                + "export PS1='\\[\\e[31m\\]klyro root\\[\\e[0m\\] "
                + "\\[\\e[33m\\]\\w\\[\\e[0m\\] # '\n"
                + "export EDITOR=nano\nexport PAGER=less\n");
        writeIfAbsent(new File(rootHome, ".profile"),
                "[ -f \"$HOME/.bashrc\" ] && . \"$HOME/.bashrc\"\n");

        File runtimeDirectory = ensureManagedDirectory(paths.getFilesDir(), "klyro-runtime");
        File rootLauncher = new File(runtimeDirectory, "magisk-root-launcher.sh");
        String guestRootHome = OrynPaths.TERMUX_VIRTUAL_HOME + "/.suroot";
        writeManagedScript(rootLauncher, buildRootLauncherScript(shared, magiskTmp, guestRootHome));

        File helperDirectory = ensureManagedDirectory(
                paths.getPrefix(), "libexec", "klyro-root", "bin");
        writeManagedScript(new File(helperDirectory, "su"), buildSuWrapperScript());
    }

    private String buildRootLauncherScript(File shared, String magiskTmp, String guestRootHome)
            throws IOException {
        String sentinel = "__KLYRO_ROOT_WORKING_DIRECTORY__";
        String[] rootCommand = buildCommand(null, sentinel, shared, magiskTmp, guestRootHome, true);
        int workingDirectory = java.util.Arrays.asList(rootCommand).indexOf("-w") + 1;
        int bashIndex = rootCommand.length - 2;
        if (workingDirectory < 1 || bashIndex <= workingDirectory
                || !rootCommand[bashIndex + 1].equals("--login")) {
            throw new IOException("Unexpected root PRoot command layout.");
        }
        String prootPrefix = shellJoin(rootCommand, bashIndex, workingDirectory);
        String bash = shellQuote(rootCommand[bashIndex]);
        return String.format(Locale.US, """
                #!/system/bin/sh
                # KLYRO_MANAGED_ROOT_BRIDGE_V1
                set -eu
                export HOME=%s
                export TMPDIR=%s
                export LD_LIBRARY_PATH=%s
                export PROOT_LOADER=%s
                export PROOT_TMP_DIR=%s
                export PATH='/system/bin:/system/xbin:/vendor/bin'
                export ANDROID_ROOT=/system
                export ANDROID_DATA=/data
                export TERM=xterm-256color
                export COLORTERM=truecolor
                export LANG=en_US.UTF-8
                export LC_ALL=en_US.UTF-8
                unset LD_PRELOAD
                mode="${1:-}"
                cwd="${2:-%s}"
                command="${3:-}"
                case "$mode" in
                  --interactive) exec %s %s --login ;;
                  --command) exec %s %s --noprofile --norc -c "$command" ;;
                  *) printf '%%s\\n' 'Kopa: invalid root launcher mode.' >&2; exit 64 ;;
                esac
                """,
                shellQuote(paths.getHome().getAbsolutePath()),
                shellQuote(paths.getTmp().getAbsolutePath()),
                shellQuote(paths.getProotDependencyDir().getAbsolutePath() + File.pathSeparator
                        + paths.getProotLibDir().getAbsolutePath()),
                shellQuote(paths.getProotLoader().getAbsolutePath()),
                shellQuote(paths.getTmp().getAbsolutePath()),
                guestRootHome, prootPrefix, bash, prootPrefix, bash);
    }

    private static String buildSuWrapperScript() {
        return """
                #!/data/data/com.termux/files/usr/bin/bash
                # KLYRO_MANAGED_ROOT_BRIDGE_V1
                set -u
                if [[ "$(id -u 2>/dev/null)" == "0" ]]; then
                    case "${1:-}" in
                        -c|--command)
                            shift
                            if [[ $# -ne 1 ]]; then echo "Usage: su [-c COMMAND]" >&2; exit 2; fi
                            exec "$PREFIX/bin/bash" --noprofile --norc -c "$1"
                            ;;
                        ""|-|--login|-l) exec "$PREFIX/bin/bash" --login ;;
                        *) echo "Kopa: supported forms are 'su' and 'su -c COMMAND'." >&2; exit 2 ;;
                    esac
                fi
                KOPA_ROOT_PORT=""
                KOPA_ROOT_TOKEN=""
                if [[ -f "$HOME/.kopa-root-env" ]]; then
                    while IFS='=' read -r _k _v; do
                        case "$_k" in
                            KOPA_ROOT_PORT) KOPA_ROOT_PORT="$_v" ;;
                            KOPA_ROOT_TOKEN) KOPA_ROOT_TOKEN="$_v" ;;
                        esac
                    done < "$HOME/.kopa-root-env"
                fi
                if [[ "$KOPA_ROOT_PORT" =~ ^[0-9]+$ && "$KOPA_ROOT_TOKEN" =~ ^[0-9a-f]+$ ]]; then
                    if (exec 3<>"/dev/tcp/127.0.0.1/$KOPA_ROOT_PORT") 2>/dev/null; then
                        exec 3<>"/dev/tcp/127.0.0.1/$KOPA_ROOT_PORT"
                        printf 'AUTH %s\\n' "$KOPA_ROOT_TOKEN" >&3
                        if IFS= read -r _reply <&3 && [[ "$_reply" == "OK" ]]; then
                            case "${1:-}" in
                                -c|--command)
                                    shift
                                    if [[ $# -ne 1 ]]; then echo "Usage: su [-c COMMAND]" >&2; exit 2; fi
                                    _b64=$(printf '%s' "$1" | base64 -w0 2>/dev/null)
                                    if [[ -z "$_b64" ]]; then echo "Kopa: base64 unavailable for the Shizuku root bridge." >&2; exit 127; fi
                                    printf 'EXEC\\nCMDB64 %s\\n' "$_b64" >&3
                                    while IFS= read -r _h <&3; do
                                        case "$_h" in
                                            OUT\\ *|ERR\\ *) _n=${_h#* }; IFS= read -r -N "$_n" _chunk <&3 || true; if [[ "$_h" == ERR\\ * ]]; then printf '%s' "$_chunk" >&2; else printf '%s' "$_chunk"; fi ;;
                                            EXIT\\ *) exit ${_h#EXIT } ;;
                                        esac
                                    done
                                    exit 127
                                    ;;
                                ""|-|--login|-l)
                                    printf 'SHELL\\n' >&3
                                    ( while true; do IFS= read -r -N 1024 -t 0.2 _chunk; _st=$?; if [[ -n "$_chunk" ]]; then printf 'IN %s\\n' "${#_chunk}" >&3; printf '%s' "$_chunk" >&3; fi; _chunk=""; if [[ $_st -eq 1 ]]; then break; fi; done ) &
                                    _inpid=$!
                                    while IFS= read -r _h <&3; do
                                        case "$_h" in
                                            OUT\\ *|ERR\\ *) _n=${_h#* }; IFS= read -r -N "$_n" _chunk <&3 || true; printf '%s' "$_chunk" ;;
                                            EXIT\\ *) kill $_inpid 2>/dev/null; exit ${_h#EXIT } ;;
                                        esac
                                    done
                                    kill $_inpid 2>/dev/null
                                    exit 127
                                    ;;
                                *) echo "Kopa: supported forms are 'su' and 'su -c COMMAND'." >&2; exit 2 ;;
                            esac
                        fi
                    fi
                fi
                if [[ -z "${KLYRO_MAGISK_SU:-}" ]]; then
                    echo "Kopa: root unavailable." >&2
                    case "${KOPA_ROOT_MANAGER:-UNKNOWN}" in
                        NONE) echo "Kopa: no Magisk/KernelSU/APatch detected. Root needs a root manager, or a Shizuku server started as root (Settings > Storage > Root shell (su))." >&2 ;;
                        KERNELSU|APATCH) echo "Kopa: KernelSU/APatch detected but hidden from apps. Allow Shizuku root in Settings > Storage > Root shell (su)." >&2 ;;
                        *)
                            if [[ "${KLYRO_MAGISK_VISIBLE:-0}" != "1" ]]; then
                                echo "Kopa: if Mount namespace isn't already Global, set it in Magisk then REBOOT — or allow Shizuku in Settings > Storage > Root shell (su)." >&2
                            else
                                echo "Kopa: allow Shizuku in Settings > Storage > Root shell (su), or restart the Shizuku server." >&2
                            fi ;;
                    esac
                    exit 127
                fi
                if [[ ! -x "$KLYRO_MAGISK_SU" ]]; then
                    echo "Kopa: Magisk runtime was found, but its su applet is not executable at: $KLYRO_MAGISK_SU" >&2
                    exit 126
                fi
                if [[ -z "${KLYRO_ROOT_LAUNCHER:-}" || ! -x "$KLYRO_ROOT_LAUNCHER" ]]; then
                    echo "Kopa: The managed root launcher is missing or not executable. Reopen the terminal session to regenerate it." >&2
                    exit 126
                fi
                quote() {
                    printf "'"
                    printf "%s" "$1" | sed "s/'/'\\\\\\\\''/g"
                    printf "'"
                }
                unset LD_PRELOAD LD_LIBRARY_PATH
                cwd=${PWD:-$HOME}
                cwd_q=$(quote "$cwd")
                launcher_q=$(quote "$KLYRO_ROOT_LAUNCHER")
                # Magisk's host-side shell must not inherit Termux's virtual guest PATH.
                PATH=/system/bin:/system/xbin:/vendor/bin
                export PATH
                case "${1:-}" in
                    -c|--command)
                        shift
                        if [[ $# -ne 1 ]]; then echo "Usage: su [-c COMMAND]" >&2; exit 2; fi
                        command_q=$(quote "$1")
                        exec "$KLYRO_MAGISK_SU" -i -c "exec /system/bin/sh $launcher_q --command $cwd_q $command_q"
                        ;;
                    ""|-|--login|-l)
                        exec "$KLYRO_MAGISK_SU" -i -c "exec /system/bin/sh $launcher_q --interactive $cwd_q"
                        ;;
                    *)
                        echo "Kopa: supported forms are 'su' and 'su -c COMMAND'." >&2
                        exit 2
                        ;;
                esac
                """;
    }

    private static String shellJoin(String[] args, int endExclusive, int workingDirectoryIndex) {
        StringBuilder command = new StringBuilder();
        for (int i = 0; i < endExclusive; i++) {
            if (i > 0) command.append(' ');
            command.append(i == workingDirectoryIndex ? "\"$cwd\"" : shellQuote(args[i]));
        }
        return command.toString();
    }

    private static String shellQuote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }

    private static File ensureManagedDirectory(File boundary, String... segments) throws IOException {
        File canonicalBoundary = boundary.getCanonicalFile();
        java.nio.file.Path base = canonicalBoundary.toPath();
        java.nio.file.Path current = base;
        for (String segment : segments) {
            if (segment == null || segment.isEmpty() || segment.contains("/") || segment.equals(".")
                    || segment.equals("..")) throw new IOException("Unsafe Kopa root bridge directory.");
            current = current.resolve(segment);
            if (!current.normalize().startsWith(base) || Files.isSymbolicLink(current)) {
                throw new IOException("Refusing a linked or escaping Kopa root bridge directory.");
            }
            if (Files.notExists(current, LinkOption.NOFOLLOW_LINKS)) {
                try {
                    Files.createDirectory(current);
                } catch (java.nio.file.FileAlreadyExistsException createdByOtherSession) {
                    // Another terminal session created the same managed directory.
                }
            }
            if (!Files.isDirectory(current, LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("Kopa root bridge path is not a directory: " + current);
            }
        }
        return current.toFile();
    }

    private static void writeManagedScript(File file, String content) throws IOException {
        Path target = file.toPath();
        String marker = "# KLYRO_MANAGED_ROOT_BRIDGE_V1";
        if (Files.isSymbolicLink(target)) throw new IOException("Refusing to replace a linked Kopa root bridge script.");
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            if (!Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)
                    || !new String(Files.readAllBytes(target), StandardCharsets.UTF_8).contains(marker)) {
                throw new IOException("Kopa root bridge path is occupied by a non-managed file: " + file.getName());
            }
        }
        Path staging = Files.createTempFile(file.getParentFile().toPath(), ".klyro-root-bridge-", ".tmp");
        try {
            Files.write(staging, content.getBytes(StandardCharsets.UTF_8));
            try {
                Files.setPosixFilePermissions(staging, java.util.EnumSet.of(
                        PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE,
                        PosixFilePermission.OWNER_EXECUTE));
            } catch (UnsupportedOperationException unsupported) {
                staging.toFile().setExecutable(true, true);
            }
            try {
                Files.move(staging, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(staging, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(staging);
        }
    }

    private static void addBindIfPresent(java.util.List<String> args, String hostPath) {
        if (new File(hostPath).isDirectory()) addBind(args, hostPath);
    }

    private boolean isValidArchive(File file) throws Exception {
        return file.isFile() && file.length() > 0
                && file.length() <= MAX_ARCHIVE_BYTES
                && BOOTSTRAP_SHA256.equals(sha256(file));
    }

    static void ensureWorkAllowed(long started, long limitNanos) throws IOException {
        if (Thread.currentThread().isInterrupted()) {
            throw new IOException("Bootstrap operation was interrupted; retry from Klyro.");
        }
        if (System.nanoTime() - started > limitNanos) {
            throw new IOException("Bootstrap operation exceeded its time limit; check storage and retry.");
        }
    }

    private static HttpURLConnection openBootstrapConnection(String url, long started) throws IOException {
        URI address = BootstrapDownloadRoute.start(url);
        for (int followed = 0; ; followed++) {
            ensureWorkAllowed(started, DOWNLOAD_DEADLINE_NANOS);
            HttpURLConnection connection = (HttpURLConnection) address.toURL().openConnection();
            boolean returnConnection = false;
            try {
                connection.setConnectTimeout(20000);
                connection.setReadTimeout(45000);
                connection.setUseCaches(false);
                connection.setInstanceFollowRedirects(false);
                connection.setRequestProperty("User-Agent", "KlyroShell/0.1");
                int status = connection.getResponseCode();
                if (status != 301 && status != 302 && status != 303 && status != 307 && status != 308) {
                    returnConnection = true;
                    return connection;
                }
                address = BootstrapDownloadRoute.redirect(connection.getHeaderField("Location"), followed);
            } finally {
                if (!returnConnection) connection.disconnect();
            }
        }
    }

    private void download(String url, File destination, Listener listener) throws IOException {
        final long started = System.nanoTime();
        HttpURLConnection connection = null;
        try {
            connection = openBootstrapConnection(url, started);
            ensureWorkAllowed(started, DOWNLOAD_DEADLINE_NANOS);
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new IOException("Bootstrap download returned HTTP " + status);
            }
            long expected = connection.getContentLengthLong();
            if (expected == 0 || expected > MAX_ARCHIVE_BYTES) {
                throw new IOException("Bootstrap archive content length is invalid.");
            }
            try (InputStream in = new BufferedInputStream(connection.getInputStream());
                 OutputStream out = new FileOutputStream(destination)) {
                byte[] buffer = new byte[65536];
                long total = 0;
                int count;
                while ((count = in.read(buffer)) != -1) {
                    ensureWorkAllowed(started, DOWNLOAD_DEADLINE_NANOS);
                    total += count;
                    if (total > MAX_ARCHIVE_BYTES) throw new IOException("Bootstrap archive limit exceeded.");
                    out.write(buffer, 0, count);
                    if (expected > 0) {
                        progress(listener, "Downloading bootstrap", 3 + (int) (total * 12 / expected));
                    }
                }
                if (expected >= 0 && total != expected) {
                    throw new IOException("Incomplete bootstrap download.");
                }
            }
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private int extractArchive(File archive, File destination) throws IOException {
        final long started = System.nanoTime();
        int count = 0;
        long totalBytes = 0;
        byte[] buffer = new byte[65536];
        String base = destination.getCanonicalPath() + File.separator;

        try (ZipInputStream zip = new ZipInputStream(
                new BufferedInputStream(new FileInputStream(archive)))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                ensureWorkAllowed(started, EXTRACTION_DEADLINE_NANOS);
                if (++count > MAX_ENTRIES) throw new IOException("Too many archive entries.");
                String name = safeEntryName(entry.getName());
                if (name.isEmpty()) {
                    zip.closeEntry();
                    continue;
                }
                File target = new File(destination, name);
                String canonical = target.getCanonicalPath();
                if (!canonical.startsWith(base)) {
                    throw new IOException("Unsafe archive path rejected: " + name);
                }
                if (entry.isDirectory()) {
                    if (!target.mkdirs() && !target.isDirectory()) {
                        throw new IOException("Cannot create directory: " + name);
                    }
                } else {
                    File parent = target.getParentFile();
                    if (parent != null && !parent.mkdirs() && !parent.isDirectory()) {
                        throw new IOException("Cannot create archive parent.");
                    }
                    try (OutputStream out = new FileOutputStream(target)) {
                        int n;
                        while ((n = zip.read(buffer)) != -1) {
                            ensureWorkAllowed(started, EXTRACTION_DEADLINE_NANOS);
                            totalBytes += n;
                            if (totalBytes > MAX_EXTRACTED_BYTES) {
                                throw new IOException("Extracted archive size limit exceeded.");
                            }
                            out.write(buffer, 0, n);
                        }
                    }
                    if (name.startsWith("bin/") || name.startsWith("libexec/")
                            || name.startsWith("lib/apt/methods/")) {
                        target.setExecutable(true, false);
                    }
                }
                zip.closeEntry();
            }
        }
        return count;
    }

    /** Termux stores symlink metadata as "target←link" in SYMLINKS.txt. */
    void createSymlinks(File root) throws IOException {
        File map = new File(root, "SYMLINKS.txt");
        if (!map.isFile()) throw new IOException("Bootstrap is missing SYMLINKS.txt.");
        Path rootPath = root.getCanonicalFile().toPath().normalize();
        Path virtualPrefix = java.nio.file.Paths.get(OrynPaths.TERMUX_VIRTUAL_PREFIX).normalize();
        String content = new String(Files.readAllBytes(map.toPath()), StandardCharsets.UTF_8);
        for (String line : content.split("\\r?\\n")) {
            int arrow = line.indexOf('\u2190');
            if (arrow <= 0 || arrow == line.length() - 1) continue;
            String target = line.substring(0, arrow).trim();
            String link = line.substring(arrow + 1).trim();
            while (link.startsWith("./")) link = link.substring(2);
            if (target.isEmpty() || target.indexOf(0) >= 0 || link.isEmpty()) {
                throw new IOException("Invalid symlink entry: " + line);
            }

            Path linkRelative = java.nio.file.Paths.get(link);
            if (linkRelative.isAbsolute()) {
                throw new IOException("Absolute symlink location rejected: " + link);
            }
            Path linkPath = rootPath.resolve(linkRelative).normalize();
            if (!linkPath.startsWith(rootPath) || linkPath.equals(rootPath)) {
                throw new IOException("Symlink location escapes private prefix: " + link);
            }
            Path parent = linkPath.getParent();
            if (parent == null) throw new IOException("Symlink has no parent: " + link);
            ensureNoSymlinkParents(rootPath, parent);
            Files.createDirectories(parent);
            ensureNoSymlinkParents(rootPath, parent);

            Path targetPath = java.nio.file.Paths.get(target);
            if (targetPath.isAbsolute()) {
                Path normalizedAbsolute = targetPath.normalize();
                // Termux binaries use this virtual prefix. proot maps it to
                // Oryn's private prefix; no host Termux data is accessed.
                if (!normalizedAbsolute.equals(virtualPrefix)
                        && !normalizedAbsolute.startsWith(virtualPrefix)) {
                    throw new IOException("Absolute symlink target is outside Termux prefix: "
                            + target + " (link: " + link + ")");
                }
            } else {
                Path resolvedTarget = parent.resolve(targetPath).normalize();
                if (!resolvedTarget.startsWith(rootPath)) {
                    throw new IOException("Relative symlink target escapes private prefix: "
                            + target + " (link: " + link + ")");
                }
            }

            Files.deleteIfExists(linkPath);
            Files.createSymbolicLink(linkPath, targetPath);
        }
    }

    private static void ensureNoSymlinkParents(Path root, Path directory) throws IOException {
        Path current = root;
        Path relative = root.relativize(directory);
        for (Path part : relative) {
            current = current.resolve(part);
            if (Files.isSymbolicLink(current)) {
                throw new IOException("Symlink parent rejected while creating bootstrap link: "
                        + current);
            }
        }
    }

    private static String safeEntryName(String raw) throws IOException {
        if (raw == null || raw.indexOf('\u0000') >= 0) throw new IOException("Invalid archive entry.");
        String name = raw.replace('\\', '/');
        while (name.startsWith("./")) name = name.substring(2);
        if (name.startsWith("/") || name.matches("^[A-Za-z]:.*")) {
            throw new IOException("Absolute archive entry rejected.");
        }
        for (String part : name.split("/")) {
            if ("..".equals(part)) throw new IOException("Path traversal entry rejected.");
        }
        return name;
    }

    private static String sha256(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new FileInputStream(file)) {
            byte[] buffer = new byte[65536];
            int n;
            while ((n = in.read(buffer)) != -1) digest.update(buffer, 0, n);
        }
        StringBuilder result = new StringBuilder();
        for (byte value : digest.digest()) {
            result.append(String.format(Locale.US, "%02x", value & 0xff));
        }
        return result.toString();
    }

    private static void move(Path from, Path to) throws IOException {
        try {
            Files.move(from, to, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicFailure) {
            Files.move(from, to);
        }
    }

    /** ANSI 36 identifies Klyro; ANSI 33 tints the path without changing editable text. */
    private static final String THEMED_PROMPT =
            "export PS1='\\[\\e[36m\\]klyro\\[\\e[0m\\] \\[\\e[33m\\]\\w\\[\\e[0m\\] $ '";
    private static final String PREVIOUS_PROMPT =
            "export PS1='\\[\\e[36m\\]klyro\\[\\e[0m\\] \\w $ '";
    private static final Pattern GENERATED_PROMPT_LINE = Pattern.compile(
            "(?m)^(?:" + Pattern.quote(PREVIOUS_PROMPT) + "|"
                    + Pattern.quote("export PS1='\\[\\e[38;2;0;240;255m\\]oryn\\[\\e[0m\\] \\w $ '")
                    + "|" + Pattern.quote("export PS1='\\[\\e[38;2;0;240;255m\\]klyro\\[\\e[0m\\] \\w $ '") + ")$");

    /** Replace only exact generated lines, not customized prompts or comments. */
    static String migrateGeneratedPrompt(String content) {
        return GENERATED_PROMPT_LINE.matcher(content).replaceAll(
                Matcher.quoteReplacement(THEMED_PROMPT));
    }

    private static String augmentKlyroProfile(String content) {
        return KlyroTermuxInfo.augmentGeneratedProfile(
                KlyroStorageCommandBridge.augmentGeneratedProfile(
                        KlyroWelcomeGuide.augmentGeneratedProfile(content)));
    }

    static final int MAX_PROFILE_BYTES = 128 * 1024;

    /** Backup before a tightly scoped, atomic update of a generated prompt. */
    static void writeKlyroBashProfile(File file) throws IOException {
        String defaultProfile =
                "# Klyro Shell profile\n"
                + THEMED_PROMPT + "\n"
                + "export EDITOR=nano\nexport PAGER=less\n"
                + "alias ll='ls -lah'\nalias la='ls -A'\n";
        Path profile = file.toPath();
        if (!Files.exists(profile, LinkOption.NOFOLLOW_LINKS)) {
            writeIfAbsent(file, augmentKlyroProfile(defaultProfile));
            return;
        }
        // User dotfile links, non-text files and oversized profiles are never migration targets.
        String existing = readMigratableProfile(profile);
        if (existing == null || existing.isEmpty()) return;
        String migrated = augmentKlyroProfile(migrateGeneratedPrompt(existing));
        if (existing.equals(migrated)) return;
        replaceGeneratedProfile(file, existing, migrated);
    }

    /** Serialize app migrations and refuse a snapshot superseded by a user's edit. */
    static synchronized void replaceGeneratedProfile(File file, String existing, String migrated)
            throws IOException {
        Path profile = file.toPath();
        if (!existing.equals(readMigratableProfile(profile))) return;
        Set<PosixFilePermission> permissions;
        try {
            permissions = Files.getPosixFilePermissions(profile, LinkOption.NOFOLLOW_LINKS);
        } catch (UnsupportedOperationException unsupportedProvider) {
            return;
        }
        File backup = new File(file.getParentFile(), ".bashrc.klyro-before-color.bak");
        if (Files.exists(backup.toPath(), LinkOption.NOFOLLOW_LINKS)) {
            if (!Files.isRegularFile(backup.toPath(), LinkOption.NOFOLLOW_LINKS)) return;
        } else {
            try {
                Files.copy(profile, backup.toPath(), LinkOption.NOFOLLOW_LINKS);
            } catch (FileAlreadyExistsException concurrentMigration) {
                return;
            }
        }

        Path staging = Files.createTempFile(file.getParentFile().toPath(), ".klyro-ps1-", ".tmp");
        try {
            Files.write(staging, migrated.getBytes(StandardCharsets.UTF_8));
            try {
                Files.setPosixFilePermissions(staging, permissions);
            } catch (UnsupportedOperationException unsupportedProvider) {
                return;
            }
            if (!existing.equals(readMigratableProfile(profile))) return;
            try {
                Files.move(staging, file.toPath(),
                        StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                // Private FS should support atomic rename; preserve functionality
                // on unusual Android vendors without deleting the backup.
                Files.move(staging, file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(staging);
        }
    }

    private static String readMigratableProfile(Path profile) throws IOException {
        if (!Files.isRegularFile(profile, LinkOption.NOFOLLOW_LINKS)
                || Files.size(profile) > MAX_PROFILE_BYTES) return null;
        // Atomic replacement would break hardlinks; unknown provider topology is preserved too.
        try {
            Object links = Files.getAttribute(profile, "unix:nlink", LinkOption.NOFOLLOW_LINKS);
            if (!(links instanceof Number) || ((Number) links).longValue() != 1) return null;
        } catch (UnsupportedOperationException | IllegalArgumentException unsupportedProvider) {
            return null;
        }
        byte[] bytes = new byte[MAX_PROFILE_BYTES + 1];
        int length = 0;
        try (InputStream in = Files.newInputStream(profile, StandardOpenOption.READ,
                LinkOption.NOFOLLOW_LINKS)) {
            int count;
            while (length < bytes.length
                    && (count = in.read(bytes, length, bytes.length - length)) != -1) length += count;
        }
        if (length > MAX_PROFILE_BYTES) return null;
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes, 0, length)).toString();
            return text.indexOf('\0') < 0 ? text : null;
        } catch (CharacterCodingException userEncoding) {
            return null; // Preserve user bytes rather than replacing malformed UTF-8 during migration.
        }
    }

    static void writeIfAbsent(File file, String value) throws IOException {
        if (Files.exists(file.toPath(), LinkOption.NOFOLLOW_LINKS)) return;
        File parent = file.getParentFile();
        if (parent != null && !parent.mkdirs() && !parent.isDirectory()) {
            throw new IOException("Cannot create " + parent);
        }
        try (OutputStream out = Files.newOutputStream(file.toPath(),
                StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            out.write(value.getBytes(StandardCharsets.UTF_8));
        } catch (FileAlreadyExistsException concurrentWriter) {
            // Exclusive creation preserves a file or symlink created after the initial check.
        }
    }

    private static void progress(Listener listener, String stage, int percent) {
        if (listener != null) listener.onProgress(stage, Math.min(99, Math.max(0, percent)));
    }

    private static void complete(Listener listener, boolean success, String message) {
        if (listener != null) listener.onComplete(success, message);
    }
}
