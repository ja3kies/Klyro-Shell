package com.oryn.terminal.termux;

import com.oryn.terminal.core.OrynPaths;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class WorkspaceLoginCommandTest {
    @Rule public final TemporaryFolder tmp = new TemporaryFolder();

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
        TermuxBootstrapInstaller bootstrap = new TermuxBootstrapInstaller(paths);
        List<String> expected = new ArrayList<>(Arrays.asList(bootstrap.buildLoginCommand()));
        int directory = expected.indexOf("-w") + 1;
        assertTrue(directory > 0);
        assertEquals(OrynPaths.TERMUX_VIRTUAL_HOME, expected.get(directory));
        expected.set(directory, OrynPaths.TERMUX_VIRTUAL_HOME + "/" + workspace);
        assertEquals(expected, Arrays.asList(bootstrap.buildLoginCommand(workspace)));
        List<String> editor = new ArrayList<>(Arrays.asList(bootstrap.buildSuggestionLoginCommand(workspace)));
        String firstPrompt = editor.remove(editor.size() - 3);
        assertTrue(firstPrompt.startsWith("PROMPT_COMMAND=unset PROMPT_COMMAND;"));
        assertTrue(firstPrompt.contains(OrynPaths.TERMUX_VIRTUAL_PREFIX + "/libexec/klyro-prompt/start.bash"));
        assertFalse(firstPrompt.contains(workspace));
        assertEquals(expected, editor);
        assertFalse(Arrays.stream(bootstrap.buildVerificationCommand("VERIFY")).anyMatch(it -> it.startsWith("PROMPT_COMMAND=")));
    }

    private static void marker(File file, boolean executable) throws Exception {
        Files.createDirectories(file.getParentFile().toPath());
        Files.write(file.toPath(), new byte[]{1});
        if (executable) assertTrue(file.setExecutable(true));
    }
}
