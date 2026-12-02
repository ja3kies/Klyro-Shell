package com.oryn.terminal.workspace;

import com.oryn.terminal.core.OrynPaths;
import com.oryn.terminal.termux.TermuxBootstrapInstaller;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import static org.junit.Assert.*;

public class KlyroWorkspaceDirectoryTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test public void reopenEditorAndSavePreservesLiteralRelativeFolder() {
        for (String stored : new String[]{"", "normal", "~user", "~", "~/project", "~/~/project"}) {
            String draft = KlyroWorkspaceDirectory.editorText(stored);
            assertEquals(stored, KlyroWorkspaceDirectory.relativePath(draft));
        }
        assertEquals("normal", KlyroWorkspaceDirectory.editorText("normal"));
    }

    @Test public void savedLiteralTildeComponentIsNotExpandedAgainAtLaunch() throws Exception {
        File home = temp.newFolder("home");
        String saved = KlyroWorkspaceDirectory.relativePath("~/~/project");
        assertEquals("~/project", saved);
        Files.createDirectories(home.toPath().resolve(saved));
        Files.createDirectory(home.toPath().resolve("project"));
        assertEquals(OrynPaths.TERMUX_VIRTUAL_HOME + "/~/project",
                KlyroWorkspaceDirectory.guestPath(home, saved));
    }

    @Test public void acceptsHomeAndLiteralPrivatePathsNotAbsoluteOrTraversingPaths() {
        assertEquals("", KlyroWorkspaceDirectory.relativePath("~/"));
        assertEquals("", KlyroWorkspaceDirectory.relativePath(""));
        assertEquals("repos/App é", KlyroWorkspaceDirectory.relativePath("~/repos/App é/"));
        for (String invalid : new String[] {
            "/sdcard/code", "../repos", "app/../outside", "app/./nested", "app//nested",
            "app\nother", "app\u202e", "bad\uD800", "x".repeat(241)
        }) assertNull(invalid, KlyroWorkspaceDirectory.relativePath(invalid));
    }

    @Test public void launchRejectsMissingFilesAndLinksInsteadOfFallingBackHome() throws Exception {
        File home = temp.newFolder("home");
        Path outside = temp.newFolder("elsewhere").toPath();
        Files.createDirectory(outside.resolve("project"));
        Files.createSymbolicLink(home.toPath().resolve("link"), outside);
        Files.createFile(home.toPath().resolve("file"));
        for (String invalid : new String[] {"missing", "file", "link", "link/project"}) {
            assertThrows(KlyroWorkspaceDirectory.Unavailable.class,
                    () -> KlyroWorkspaceDirectory.guestPath(home, invalid));
        }
        Path project = Files.createDirectory(home.toPath().resolve("project"));
        assertEquals(OrynPaths.TERMUX_VIRTUAL_HOME + "/project", KlyroWorkspaceDirectory.guestPath(home, "project"));
        Files.delete(project);
        assertThrows(KlyroWorkspaceDirectory.Unavailable.class,
                () -> KlyroWorkspaceDirectory.guestPath(home, "project"));
    }

    @Test public void buildCommandPassesFolderAsOneLiteralArgumentAndDoesNotChangeHome() throws Exception {
        OrynPaths paths = new OrynPaths(temp.newFolder());
        paths.prepareLayout();
        Files.createDirectories(paths.getPrefix().toPath().resolve("bin"));
        for (File executable : new File[] {
            new File(paths.getPrefix(), "bin/bash"), new File(paths.getPrefix(), "bin/pkg"),
            new File(paths.getPrefix(), "bin/apt"), paths.getProot(), paths.getProotLoader()
        }) {
            Files.write(executable.toPath(), new byte[] {1});
            assertTrue(executable.setExecutable(true));
        }
        for (File marker : new File[] {
            new File(paths.getPrefix(), ".oryn-bootstrap-version"),
            new File(paths.getProotDependencyDir(), "libtalloc.so.2"),
            new File(paths.getProotLibDir(), "libandroid-shmem.so")
        }) Files.write(marker.toPath(), new byte[] {1});

        String folder = "app [é]; build";
        Files.createDirectory(paths.getHome().toPath().resolve(folder));
        TermuxBootstrapInstaller installer = new TermuxBootstrapInstaller(paths);
        String[] defaults = installer.buildLoginCommand();
        String[] project = installer.buildLoginCommand(folder);
        int workingDirectory = Arrays.asList(defaults).indexOf("-w") + 1;
        assertEquals(OrynPaths.TERMUX_VIRTUAL_HOME, defaults[workingDirectory]);
        String guestFolder = OrynPaths.TERMUX_VIRTUAL_HOME + "/" + folder;
        assertEquals(guestFolder, project[workingDirectory]);
        assertTrue(Arrays.asList(project).contains("HOME=" + OrynPaths.TERMUX_VIRTUAL_HOME));
        int guardIndex = Arrays.asList(project).indexOf("-c") + 1;
        String guard = project[guardIndex];
        assertFalse(guard.contains(folder));
        assertEquals(guestFolder, project[guardIndex + 2]);
        assertEquals("--login", project[project.length - 1]);
        String[] verify = installer.buildVerificationCommand("SAFE_MARKER");
        assertEquals(OrynPaths.TERMUX_VIRTUAL_HOME, verify[workingDirectory]);

        // Run the actual fixed guard on the Linux test host without needing Android's ABI.
        File projectDir = new File(paths.getHome(), folder);
        String[] launch = {"bash", "--noprofile", "--norc", "-c", guard, "bash",
                projectDir.getCanonicalPath(), "-c", "exit 0"};
        assertEquals(0, new ProcessBuilder(launch).directory(projectDir).inheritIO().start().waitFor());
        assertEquals(25, new ProcessBuilder(launch).directory(paths.getHome()).inheritIO().start().waitFor());
    }
}
