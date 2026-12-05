package com.oryn.terminal.workspace;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;

import static org.junit.Assert.*;

public class WorkspaceStartDirectoryTest {
    private static final String GUEST_HOME = "/data/data/com.termux/files/home";
    @Rule public final TemporaryFolder tmp = new TemporaryFolder();

    @Test public void existingProjectOpensInGuestDirectoryEvenWithSpaces() throws Exception {
        File home = tmp.newFolder("home");
        assertTrue(new File(home, "projects/My Project").mkdirs());
        assertEquals(GUEST_HOME + "/projects/My Project",
                WorkspaceStartDirectory.resolve(home, GUEST_HOME, "projects/My Project"));
    }

    @Test public void ordinaryWorkspacesKeepTheDefaultHome() throws Exception {
        File home = tmp.newFolder("home");
        for (String name : new String[]{null, "General", "Python", "Work/Ideas", "projects"}) {
            assertEquals(GUEST_HOME, WorkspaceStartDirectory.resolve(home, GUEST_HOME, name));
        }
    }

    @Test public void missingProjectDoesNotStartInTheWrongDirectoryOrCreateIt() throws Exception {
        File home = tmp.newFolder("home");
        assertUnavailable(home, "projects/Missing");
        assertFalse(new File(home, "projects").exists());
    }

    @Test public void rejectsWrongCaseFilesAndNonCanonicalPaths() throws Exception {
        File home = tmp.newFolder("home");
        assertTrue(new File(home, "projects/Oryn").mkdirs());
        assertTrue(new File(home, "projects/README").createNewFile());
        for (String name : new String[]{"projects/oryn", "projects/README", "projects/../",
                "projects/./Oryn", "projects//Oryn", "projects/Oryn/", "projects/"}) {
            assertUnavailable(home, name);
        }
    }

    @Test public void rejectsAProjectAliasOutsidePrivateHome() throws Exception {
        File home = tmp.newFolder("home");
        File outside = tmp.newFolder("outside");
        assertTrue(new File(home, "projects").mkdir());
        Files.createSymbolicLink(new File(home, "projects/Shared").toPath(), outside.toPath());
        assertUnavailable(home, "projects/Shared");
    }

    @Test public void persistedProjectUsesItsFolderNameAndKeepsTheOriginalPath() {
        KlyroWorkspaceCatalog catalog = new KlyroWorkspaceCatalog();
        String path = catalog.create("projects/Oryn");
        String ordinary = catalog.create("Oryn");
        assertNotNull(path);
        assertNotNull(ordinary);
        KlyroWorkspaceCatalog reloaded = KlyroWorkspaceCatalog.decode(catalog.encode(), path);
        assertEquals(path, reloaded.activeId());
        KlyroWorkspaceCatalog.Entry project = reloaded.entries().get(1);
        assertEquals("Oryn", project.getDisplayName());
        assertEquals("projects/Oryn", project.getProjectPath());
        assertEquals("projects/Oryn", project.name);
        KlyroWorkspaceCatalog.Entry plain = reloaded.entries().get(2);
        assertEquals("Oryn", plain.getDisplayName());
        assertNull(plain.getProjectPath());
    }

    private static void assertUnavailable(File home, String name) throws Exception {
        try {
            WorkspaceStartDirectory.resolve(home, GUEST_HOME, name);
            fail("Expected the requested workspace path to be unavailable");
        } catch (WorkspaceStartDirectory.Unavailable error) {
            assertEquals(name, error.projectPath);
        }
    }
}
