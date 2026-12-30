package com.oryn.terminal.termux;

import com.oryn.terminal.core.OrynPaths;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class WorkspaceLoginCommandTest {
    @Rule public final TemporaryFolder tmp = new TemporaryFolder();

    @Test public void rootSupportBindsOnlyTheDetectedMagiskTmpfs() {
        List<String> args = new ArrayList<>();
        TermuxBootstrapInstaller.addRootSupportBinds(args, "/debug_ramdisk", path -> true);
        assertEquals(Arrays.asList("-b", "/data", "-b", "/debug_ramdisk"), args);

        List<String> withoutMagisk = new ArrayList<>();
        TermuxBootstrapInstaller.addRootSupportBinds(withoutMagisk, null, path -> true);
        assertEquals(Arrays.asList("-b", "/data"), withoutMagisk);

        List<String> normalSession = new ArrayList<>();
        TermuxBootstrapInstaller.addMagiskRuntimeBind(normalSession, "/debug_ramdisk", path -> true);
        assertEquals(Arrays.asList("-b", "/debug_ramdisk"), normalSession);

        List<String> unavailableMagiskMount = new ArrayList<>();
        TermuxBootstrapInstaller.addRootSupportBinds(
                unavailableMagiskMount, "/sbin", path -> !"/sbin".equals(path));
        assertEquals(Arrays.asList("-b", "/data"), unavailableMagiskMount);
    }

    @Test public void magiskTmpfsBindTargetIsCreatedWithoutFollowingBootstrapLinks() throws Exception {
        OrynPaths paths = new OrynPaths(tmp.newFolder("bind-target-files"));
        paths.prepareLayout();
        paths.ensureDirectoryBindTarget("/debug_ramdisk");
        File modernTarget = new File(paths.getRoot(), "debug_ramdisk");
        assertTrue(modernTarget.isDirectory());
        assertFalse(Files.isSymbolicLink(modernTarget.toPath()));

        File usrBin = new File(paths.getPrefix(), "bin");
        Files.createDirectories(usrBin.toPath());
        Files.createSymbolicLink(new File(paths.getRoot(), "sbin").toPath(),
                java.nio.file.Paths.get("data/data/com.termux/files/usr/bin"));
        assertThrows(java.io.IOException.class, () -> paths.ensureDirectoryBindTarget("/sbin"));
    }

    @Test public void initialDirectoryIsOneArgAndTheLoginEnvironmentIsPreserved() throws Exception {
        OrynPaths paths = new OrynPaths(tmp.newFolder("files"));
        paths.prepareLayout();
        for (String bin : new String[]{"bash", "pkg", "apt"}) {
            marker(new File(paths.getPrefix(), "bin/" + bin), true);
        }
        marker(new File(paths.getPrefix(), ".oryn-bootstrap-version"), false);
        marker(paths.getProot(), true);
        marker(paths.getProotLoader(), true);
        marker(new File(paths.getProotDependencyDir(), "libtalloc.so.2"), false);
        marker(new File(paths.getProotLibDir(), "libandroid-shmem.so"), false);

        String workspace = "projects/My Project";
        Files.createDirectories(new File(paths.getHome(), workspace).toPath());
        File sharedPrimary = tmp.newFolder("shared-primary");
        TermuxBootstrapInstaller bootstrap = new TermuxBootstrapInstaller(paths, () -> sharedPrimary);
        List<String> expected = new ArrayList<>(Arrays.asList(bootstrap.buildLoginCommand()));
        Path androidDownloads = paths.getHome().toPath().resolve("storage/android-downloads");
        assertTrue("Existing shared-storage permission should refresh Android/Downloads",
                Files.isSymbolicLink(androidDownloads));
        assertEquals("/mnt/klyro-shared/Android/Downloads", Files.readSymbolicLink(androidDownloads).toString());
        int directory = expected.indexOf("-w") + 1;
        assertTrue(directory > 0);
        assertEquals(OrynPaths.TERMUX_VIRTUAL_HOME, expected.get(directory));
        expected.set(directory, OrynPaths.TERMUX_VIRTUAL_HOME + "/" + workspace);
        assertEquals(expected, Arrays.asList(bootstrap.buildLoginCommand(workspace)));
        String pathEnvironment = expected.stream().filter(value -> value.startsWith("PATH="))
                .findFirst().orElse("");
        assertTrue(pathEnvironment.startsWith("PATH=" + OrynPaths.TERMUX_VIRTUAL_PREFIX
                + "/libexec/klyro-root/bin:" + OrynPaths.TERMUX_VIRTUAL_PREFIX + "/bin:"));
        for (int i = 0; i + 1 < expected.size(); i++) {
            if ("-b".equals(expected.get(i))) assertNotEquals("/data", expected.get(i + 1));
        }
        File suBridge = new File(paths.getPrefix(), "libexec/klyro-root/bin/su");
        File rootLauncher = new File(paths.getFilesDir(), "klyro-runtime/magisk-root-launcher.sh");
        assertTrue("Kopa su wrapper should be generated for interactive sessions", suBridge.canExecute());
        assertTrue("Root PRoot launcher should be generated", rootLauncher.canExecute());
        String wrapperText = new String(Files.readAllBytes(suBridge.toPath()), java.nio.charset.StandardCharsets.UTF_8);
        String launcherText = new String(Files.readAllBytes(rootLauncher.toPath()), java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(wrapperText.contains("KLYRO_MAGISK_SU"));
        assertTrue(wrapperText.contains("su -c COMMAND"));
        String rootProfile = new String(Files.readAllBytes(
                new File(paths.getHome(), ".suroot/.bashrc").toPath()), java.nio.charset.StandardCharsets.UTF_8);
        assertTrue("Root shell prompt must be visually distinct", rootProfile.contains("klyro root"));
        assertTrue(launcherText.contains("--interactive"));
        assertTrue(launcherText.contains("--command"));
        assertTrue(launcherText.contains("PROOT_LOADER"));
        assertShellSyntax("/bin/bash", suBridge);
        assertShellSyntax("/bin/sh", rootLauncher);
        File mailbox = tmp.newFolder("mailbox");
        List<String> editor = new ArrayList<>(Arrays.asList(
                bootstrap.buildSuggestionLoginCommand(bootstrap.buildLoginCommand(workspace), mailbox)));
        String firstPrompt = editor.remove(editor.size() - 3);
        assertTrue(firstPrompt.startsWith("PROMPT_COMMAND=unset PROMPT_COMMAND;"));
        assertTrue(firstPrompt.contains("export USER=${USER:-$(id -un)};"));
        assertTrue(firstPrompt.contains(OrynPaths.TERMUX_VIRTUAL_PREFIX + "/libexec/klyro-prompt/start.bash"));
        assertFalse(firstPrompt.contains(workspace));
        assertEquals("KLYRO_PROMPT_MAILBOX=" + OrynPaths.TERMUX_VIRTUAL_PREFIX + "/tmp/klyro-prompt-mailbox",
                editor.remove(editor.size() - 3));
        int binding = editor.indexOf("-w") - 2;
        assertEquals("-b", editor.remove(binding));
        assertEquals(mailbox.getAbsolutePath() + ":" + OrynPaths.TERMUX_VIRTUAL_PREFIX
                + "/tmp/klyro-prompt-mailbox!", editor.remove(binding));
        assertEquals(expected, editor);
        assertFalse(Arrays.stream(bootstrap.buildVerificationCommand("VERIFY")).anyMatch(it -> it.startsWith("PROMPT_COMMAND=")));
    }

    private static void assertShellSyntax(String shell, File script) throws Exception {
        Process process = new ProcessBuilder(shell, "-n", script.getAbsolutePath())
                .redirectErrorStream(true).start();
        byte[] output = process.getInputStream().readAllBytes();
        int exitCode = process.waitFor();
        assertEquals(new String(output, java.nio.charset.StandardCharsets.UTF_8), 0, exitCode);
    }

    private static void marker(File file, boolean executable) throws Exception {
        Files.createDirectories(file.getParentFile().toPath());
        Files.write(file.toPath(), new byte[]{1});
        if (executable) assertTrue(file.setExecutable(true));
    }
}
