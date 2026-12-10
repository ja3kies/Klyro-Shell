package com.oryn.terminal.root;

import com.oryn.terminal.core.OrynPaths;
import org.junit.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class KlyroSuSupportTest {
    private static final String PREFIX = OrynPaths.TERMUX_VIRTUAL_PREFIX;
    private static final String HOME = OrynPaths.TERMUX_VIRTUAL_HOME;

    private static List<String> klyroCommand() {
        return new ArrayList<>(Arrays.asList(
                "/app/native/libproot.so", "--link2symlink", "--kill-on-exit",
                "-r", "/app/files/termux", "-b", "/dev", "-b", "/proc", "-b", "/sys",
                "-b", "/app/files/termux/usr:" + PREFIX,
                "-b", "/app/files/termux/home:" + HOME,
                "-w", HOME, "/usr/bin/env", "-i",
                "HOME=" + HOME, "PREFIX=" + PREFIX,
                "PATH=" + PREFIX + "/bin:/system/bin:/system/xbin",
                "TERM=xterm-256color", "COLORTERM=truecolor",
                "TERMUX_PKG_NO_MIRROR_SELECT=1", "LANG=en_US.UTF-8",
                "TMPDIR=" + PREFIX + "/tmp", "LD_PRELOAD=" + PREFIX + "/lib/libtermux-exec.so",
                PREFIX + "/bin/bash", "--login"));
    }

    @Test public void renderedReentryIsValidPosixShellSyntax() throws Exception {
        List<String> command = klyroCommand();
        command.add(1, "-b");
        command.add(2, "/app/klyro-root-bin:" + KlyroSuSupport.ROOT_BIN_VIRTUAL);
        // The renderer receives Klyro's command with PATH injection performed by prepareRoot.
        for (int i = 0; i < command.size(); i++) {
            if (command.get(i).startsWith("PATH=")) {
                command.set(i, "PATH=" + KlyroSuSupport.ROOT_BIN_VIRTUAL + ":" + PREFIX + "/bin:/system/bin");
                break;
            }
        }
        java.lang.reflect.Method method = KlyroSuSupport.class.getDeclaredMethod("renderReentry", List.class, String.class);
        method.setAccessible(true);
        String rendered = (String) method.invoke(null, command, "/app/klyro-root-bashrc.sh");
        File script = Files.createTempFile("klyro-reentry-", ".sh").toFile();
        Files.write(script.toPath(), rendered.getBytes("UTF-8"));
        String shell = Files.isExecutable(java.nio.file.Paths.get("/system/bin/sh")) ? "/system/bin/sh" : "sh";
        Process process = new ProcessBuilder(shell, "-n", script.getAbsolutePath()).start();
        assertTrue(process.waitFor(5, java.util.concurrent.TimeUnit.SECONDS));
        assertEquals(0, process.exitValue());
        assertTrue(script.delete());
    }

    @Test public void renderedReentryRestoresKlyroCwdPrefixToolsAndBash() {
        List<String> command = klyroCommand();
        // Apply the same root-bin injection used by prepareRoot.
        KlyroSuSupport.PreparedRoot prepared;
        try {
            prepared = KlyroSuSupport.prepareRoot(null, null, null, false);
        } catch (Exception error) { throw new AssertionError(error); }
        assertFalse(prepared.available); // no runtime requested; synthetic rendering below.

        String output;
        try {
            java.lang.reflect.Method method = KlyroSuSupport.class.getDeclaredMethod(
                    "renderReentry", List.class, String.class);
            method.setAccessible(true);
            // Build root injection without filesystem access.
            command.add(1, "-b");
            command.add(2, "/app/klyro-root-bin:" + KlyroSuSupport.ROOT_BIN_VIRTUAL);
            for (int i = 0; i < command.size(); i++) {
                if (command.get(i).startsWith("PATH=")) {
                    command.set(i, command.get(i) + ""); // retain Klyro PATH checked below after actual prepare test
                    break;
                }
            }
            output = (String) method.invoke(null, command, "/app/klyro-root-bashrc.sh");
        } catch (Exception error) { throw new AssertionError(error); }
        assertTrue(output.contains("CWD=${KLYRO_ROOT_CWD:-}"));
        assertTrue(output.contains("\"${CWD}\""));
        assertTrue(output.contains(shellQuoted("PREFIX=" + PREFIX)));
        assertTrue(output.contains(shellQuoted("HOME=" + HOME)));
        assertTrue(output.contains(shellQuoted("PATH=" + PREFIX + "/bin:/system/bin:/system/xbin")));
        assertTrue(output.contains(shellQuoted("LD_PRELOAD=" + PREFIX + "/lib/libtermux-exec.so")));
        assertTrue(output.contains(shellQuoted(PREFIX + "/bin/bash") + " -c \"$CMD\""));
        assertTrue(output.contains("--noprofile --rcfile"));
        assertTrue(output.contains("[ -z \"$CMD\" ]"));
    }

    private static String shellQuoted(String value) { return "'" + value.replace("'", "'\\''") + "'"; }

    @Test public void actualPrepareRootInjectsOnlyAppOwnedSuAndPreservesUserBinSu() throws Exception {
        File appData = Files.createTempDirectory("klyro-root-test").toFile();
        File personalPrefix = new File(appData, "personal-prefix");
        File personalSu = new File(personalPrefix, "bin/su");
        assertTrue(personalSu.getParentFile().mkdirs());
        Files.write(personalSu.toPath(), "personal".getBytes("UTF-8"));
        OrynPaths paths = new OrynPaths(appData, new File(appData, "native"));

        KlyroSuSupport.PreparedRoot result = KlyroSuSupport.prepareRoot(
                paths, klyroCommand().toArray(new String[0]),
                new MagiskRootLocator.Runtime("/dev/magisk/su", "/dev/magisk"), true);

        assertTrue(result.available);
        assertEquals("/dev/magisk/su", result.environment.get("KLYRO_MAGISK_SU"));
        File klyroRoot = paths.getRoot();
        assertEquals(new File(klyroRoot, "klyro-root-reentry.sh").getAbsolutePath(),
                result.environment.get("KLYRO_ROOT_REENTRY"));
        assertEquals("personal", new String(Files.readAllBytes(personalSu.toPath()), "UTF-8"));
        assertTrue(Files.isExecutable(new File(klyroRoot, "klyro-root-bin/su").toPath()));
        assertTrue(Files.isExecutable(new File(klyroRoot, "klyro-root-reentry.sh").toPath()));
        assertFalse(Files.isSymbolicLink(new File(klyroRoot, "klyro-root-bin/su").toPath()));

        String injected = String.join("\n", result.command);
        assertTrue(injected.contains(klyroRoot + "/klyro-root-bin:" + KlyroSuSupport.ROOT_BIN_VIRTUAL));
        assertTrue(injected.contains("PATH=" + KlyroSuSupport.ROOT_BIN_VIRTUAL + ":" + PREFIX + "/bin"));

        String reentry = new String(Files.readAllBytes(new File(klyroRoot, "klyro-root-reentry.sh").toPath()), "UTF-8");
        assertTrue(reentry.contains("\"${CWD}\""));
        assertTrue(reentry.contains("LD_LIBRARY_PATH="));
        assertTrue(reentry.contains("PROOT_LOADER="));
        assertTrue(reentry.contains(shellQuoted("PREFIX=" + PREFIX)));
        assertTrue(reentry.contains(shellQuoted("LD_PRELOAD=" + PREFIX + "/lib/libtermux-exec.so")));
        assertTrue(reentry.contains("PROOT_TMP_DIR="));
    }

    @Test public void suShimSupportsInteractiveAndOneShotRootWithoutBypassingMagiskOrInjectingShell() {
        String shim = KlyroSuSupport.renderSuShim();
        assertTrue(shim.contains("if [ \"$#\" -eq 0 ]; then"));
        assertTrue(shim.contains("elif [ \"$1\" = '-c' ]; then"));
        assertTrue(shim.contains("KLYRO_ROOT_COMMAND=$1; export KLYRO_ROOT_COMMAND"));
        assertTrue(shim.contains("KLYRO_ROOT_REENTRY\" -c \"$KLYRO_ROOT_COMMAND"));
        assertTrue(shim.contains("KLYRO_ROOT_REENTRY\" interactive"));
        assertTrue(shim.contains("unset LD_PRELOAD LD_LIBRARY_PATH"));
        assertTrue(shim.contains("-u LD_PRELOAD -u LD_LIBRARY_PATH"));
        assertTrue(shim.contains("\"$KLYRO_MAGISK_SU\""));
        assertFalse(shim.contains("su -c \"command\"' ||")); // no accidental shell eval
        assertFalse(shim.contains("sudo"));
    }

    @Test public void rootPromptIsExplicitAndRootRcSourcesKlyroBashrcThenOverridesPrompt() {
        String rc = KlyroSuSupport.renderRootRc();
        assertTrue(rc.contains("$HOME/.bashrc"));
        assertTrue(rc.contains("[ROOT Klyro"));
        assertTrue(rc.indexOf(".bashrc") < rc.indexOf("PS1="));
        assertTrue(rc.contains("PROMPT_COMMAND="));
    }
}
