package com.oryn.terminal.root;

import com.oryn.terminal.core.OrynPaths;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Re-enters Klyro PRoot only after Magisk itself grants a root shell. */
public final class KlyroSuSupport {
    public static final String ROOT_BIN_VIRTUAL = "/klyro-root-bin";

    public static final class PreparedRoot {
        public final String[] command;
        public final Map<String, String> environment;
        public final boolean available;
        public final String diagnostic;

        PreparedRoot(String[] command, Map<String, String> environment, boolean available, String diagnostic) {
            this.command = command;
            this.environment = Collections.unmodifiableMap(new LinkedHashMap<>(environment));
            this.available = available;
            this.diagnostic = diagnostic == null ? "" : diagnostic;
        }

        public static PreparedRoot unavailable(String[] command, String diagnostic) {
            return new PreparedRoot(command == null ? new String[0] : command,
                    Collections.emptyMap(), false, diagnostic);
        }
    }

    private KlyroSuSupport() {}

    public static PreparedRoot prepareRoot(OrynPaths paths, String[] baseCommand) {
        if (paths == null) return PreparedRoot.unavailable(baseCommand, "Klyro paths are unavailable.");
        final MagiskRootLocator.Runtime runtime;
        try { runtime = MagiskRootLocator.detect(); }
        catch (RuntimeException error) {
            return PreparedRoot.unavailable(baseCommand, "Magisk runtime check failed; classic Klyro is unchanged.");
        }
        try { return prepareRoot(paths, baseCommand, runtime, true); }
        catch (IOException | RuntimeException error) {
            return PreparedRoot.unavailable(baseCommand, "Cannot prepare root shim; classic Klyro is unchanged.");
        }
    }

    /** Pure injection point used by tests; no Android or Magisk calls are made here. */
    public static PreparedRoot prepareRoot(
            OrynPaths paths, String[] originalCommand, MagiskRootLocator.Runtime runtime,
            boolean installShims) throws IOException {
        if (paths == null || originalCommand == null || originalCommand.length == 0)
            return PreparedRoot.unavailable(originalCommand, "Klyro terminal command is unavailable.");
        if (runtime == null || runtime.suPath == null || runtime.suPath.trim().isEmpty()
                || !runtime.suPath.startsWith("/"))
            return PreparedRoot.unavailable(originalCommand, "MagiskSU not found; classic Klyro is unchanged.");

        List<String> command = new ArrayList<>(Arrays.asList(originalCommand));
        File rootBin = new File(paths.getRoot(), "klyro-root-bin");
        File reentry = new File(paths.getRoot(), "klyro-root-reentry.sh");
        File rootRc = new File(paths.getRoot(), "klyro-root-bashrc.sh");

        if (installShims) {
            if (Files.isSymbolicLink(rootBin.toPath())) throw new IOException("Linked root shim directory.");
            if (!rootBin.isDirectory() && !rootBin.mkdirs() && !rootBin.isDirectory())
                throw new IOException("Cannot create root shim directory.");
            writeFile(new File(rootBin, "su"), renderSuShim(), true);
            writeFile(rootRc, renderRootRc(), false);
        }

        injectRootBin(command, rootBin.getAbsolutePath());
        String renderedReentry = renderReentry(new ArrayList<>(command), rootRc.getAbsolutePath(), paths);
        if (installShims) writeFile(reentry, renderedReentry, true);

        Map<String, String> environment = new LinkedHashMap<>();
        environment.put("KLYRO_MAGISK_SU", runtime.suPath);
        environment.put("KLYRO_ROOT_REENTRY", reentry.getAbsolutePath());
        String magiskTmp = runtime.magiskTmp == null ? "" : runtime.magiskTmp;
        if (!magiskTmp.isEmpty()) environment.put("MAGISKTMP", magiskTmp);
        environment.put("KLYRO_MAGISK_TMP", magiskTmp);

        return new PreparedRoot(command.toArray(new String[0]), environment, true,
                "MagiskSU available; authorization remains controlled by Magisk.");
    }

    static String renderSuShim() {
        String prefix = OrynPaths.TERMUX_VIRTUAL_PREFIX;
        String invocation = "/system/bin/env -u LD_PRELOAD -u LD_LIBRARY_PATH "
                + "\"$KLYRO_MAGISK_SU\" -s /system/bin/sh";
        return "#!" + prefix + "/bin/sh\n"
                + "set -u\n"
                + "KLYRO_ROOT_REENTRY=${KLYRO_ROOT_REENTRY:-}\n"
                + "KLYRO_MAGISK_SU=${KLYRO_MAGISK_SU:-}\n"
                + "if [ -z \"$KLYRO_MAGISK_SU\" ] || [ -z \"$KLYRO_ROOT_REENTRY\" ]; then\n"
                + "  echo 'klyro-su: Magisk root support is unavailable; check Magisk permission and runtime.' >&2\n"
                + "  exit 1\n"
                + "fi\n"
                + "KLYRO_ROOT_CWD=${PWD:-}\n"
                + "if [ -z \"$KLYRO_ROOT_CWD\" ]; then KLYRO_ROOT_CWD=$(pwd); fi\n"
                + "export KLYRO_ROOT_CWD\n"
                + "unset LD_PRELOAD LD_LIBRARY_PATH\n"
                + "if [ \"$#\" -eq 0 ]; then\n"
                + "  exec " + invocation + " -c 'exec \"$KLYRO_ROOT_REENTRY\" interactive'\n"
                + "elif [ \"$1\" = '-' ]; then\n"
                + "  shift\n"
                + "  if [ \"$#\" -ne 0 ]; then echo 'klyro-su: usage: su [-c command] | su [-]' >&2; exit 2; fi\n"
                + "  exec " + invocation + " -c 'exec \"$KLYRO_ROOT_REENTRY\" interactive'\n"
                + "elif [ \"$1\" = '-c' ]; then\n"
                + "  shift\n"
                + "  if [ \"$#\" -ne 1 ]; then echo 'klyro-su: usage: su -c \"command\"' >&2; exit 2; fi\n"
                + "  KLYRO_ROOT_COMMAND=$1; export KLYRO_ROOT_COMMAND\n"
                + "  exec " + invocation + " -c 'exec \"$KLYRO_ROOT_REENTRY\" -c \"$KLYRO_ROOT_COMMAND\"'\n"
                + "else\n"
                + "  echo 'klyro-su: supported forms are su, su -, su -c \"command\"; Magisk controls authorization.' >&2\n"
                + "  exit 2\n"
                + "fi\n";
    }

    static String renderRootRc() {
        return "if [ -r \"$HOME/.bashrc\" ]; then . \"$HOME/.bashrc\"; fi\n"
                + "PROMPT_COMMAND=\n"
                + "PS1='\\[\\e[1;31m\\][ROOT Klyro \\W]#\\[\\e[0m\\] '\n"
                + "export PS1\n";
    }

    /** Build POSIX `set --` argv from Klyro's normal PRoot login command. */
    static String renderReentry(List<String> command, String rootRc) { return renderReentry(command, rootRc, null); }

    static String renderReentry(List<String> command, String rootRc, OrynPaths paths) {
        if (command == null || command.size() < 4) throw new IllegalArgumentException("Incomplete Klyro command.");
        int bashIndex = command.size() - 2;
        String bash = command.get(bashIndex);
        List<String> args = new ArrayList<>(command.subList(0, bashIndex));
        int workdir = args.indexOf("-w");

        StringBuilder setArgs = new StringBuilder("set --");
        for (int i = 0; i < args.size(); i++) {
            boolean replaceWorkdir = workdir >= 0 && i == workdir + 1;
            if (replaceWorkdir) setArgs.append(" \"${CWD}\"");
            else setArgs.append(' ').append(shellQuote(args.get(i)));
        }

        return "#!/system/bin/sh\n"
                + "set -u\n"
                + "mode=${1:-interactive}\n"
                + "if [ \"$mode\" = -c ]; then\n"
                + "  CMD=${KLYRO_ROOT_COMMAND:-}\n"
                + "  if [ -z \"$CMD\" ]; then echo 'klyro-su: empty command' >&2; exit 2; fi\n"
                + "fi\n"
                + "CWD=${KLYRO_ROOT_CWD:-}\n"
                + prootHostEnvironment(paths)
                + setArgs + "\n"
                + "if [ \"$mode\" = -c ]; then\n"
                + "  set -- \"$@\" " + shellQuote(bash) + " -c \"$CMD\"\n"
                + "else\n"
                + "  set -- \"$@\" " + shellQuote(bash)
                + " --noprofile --rcfile " + shellQuote(rootRc) + " -i\n"
                + "fi\n"
                + "exec \"$@\"\n";
    }

    private static String prootHostEnvironment(OrynPaths paths) {
        if (paths == null) return "";
        String libraryPath = paths.getProotDependencyDir().getAbsolutePath()
                + File.pathSeparator + paths.getProotLibDir().getAbsolutePath();
        return "LD_LIBRARY_PATH=" + shellQuote(libraryPath) + "; export LD_LIBRARY_PATH\n"
                + "PROOT_LOADER=" + shellQuote(paths.getProotLoader().getAbsolutePath()) + "; export PROOT_LOADER\n"
                + "PROOT_TMP_DIR=" + shellQuote(paths.getTmp().getAbsolutePath()) + "; export PROOT_TMP_DIR\n";
    }

    private static void injectRootBin(List<String> command, String rootBinHost) {
        if (!command.contains("/usr/bin/env")) throw new IllegalArgumentException("Klyro command has no environment launcher.");
        int insertion = 1;
        command.add(insertion, "-b");
        command.add(insertion + 1, rootBinHost + ":" + ROOT_BIN_VIRTUAL);
        for (int i = 0; i < command.size(); i++) {
            String item = command.get(i);
            if (!item.startsWith("PATH=")) continue;
            String value = item.substring("PATH=".length());
            if (!value.startsWith(ROOT_BIN_VIRTUAL + ":")) command.set(i, "PATH=" + ROOT_BIN_VIRTUAL + ":" + value);
            break;
        }
    }

    private static void writeFile(File target, String content, boolean executable) throws IOException {
        if (Files.isSymbolicLink(target.toPath())) throw new IOException("Linked shim target.");
        Files.write(target.toPath(), content.getBytes(StandardCharsets.UTF_8));
        if (!target.setReadable(true, false)) throw new IOException("Cannot mark shim readable.");
        if (executable) {
            if (!target.setExecutable(true, false)) throw new IOException("Cannot mark shim executable.");
        } else target.setExecutable(false, false);
    }

    private static String shellQuote(String value) { return "'" + value.replace("'", "'\\''") + "'"; }
}
