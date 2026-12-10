package com.oryn.terminal
import org.junit.Assert.*
import org.junit.Test

class KlyroHomeRecentSessionTest {
    @Test fun workspaceSummaryCountsOnlyExistingTabsInTheSelectedWorkspace() {
        val tabs = listOf(1L to "A", 2L to "B", 3L to "C", 4L to "D")
        val membership = mapOf(2L to "general", 3L to "dev", 4L to "dev", 99L to "dev")
        val finished = setOf(2L, 3L, 99L)
        assertEquals(HomeWorkspaceSessionCounts(1, 1),
            homeWorkspaceSessionCounts("general", tabs, membership, finished))
        assertEquals(HomeWorkspaceSessionCounts(1, 1),
            homeWorkspaceSessionCounts("dev", tabs, membership, finished))
        assertEquals(HomeWorkspaceSessionCounts(0, 0),
            homeWorkspaceSessionCounts("unused", tabs, membership, finished))
    }

    @Test fun lastSelectedTabIsTheOnlyResumeTargetEvenWithoutOutput() {
        assertEquals(HomeRecentSession(3L, "Development", "Projects", false),
            homeRecentSession(3L, listOf(1L to "First", 3L to "Development"), mapOf(3L to "p"), mapOf("p" to "Projects"), emptySet()))
    }
    @Test fun removedAndMissingTabsDoNotProduceResumeCards() {
        assertNull(homeRecentSession(3L, listOf(1L to "First"), emptyMap(), emptyMap(), emptySet()))
        assertNull(homeRecentSession(null, emptyList(), emptyMap(), emptyMap(), emptySet()))
    }
    @Test fun folderIsRelativeOnlyWhenInsideHome() {
        assertEquals("~/projects", homeDisplayDirectory("/data/home/projects", "/data/home"))
        assertEquals("/data/home2", homeDisplayDirectory("/data/home2", "/data/home"))
        assertNull(homeDisplayDirectory(null, "/data/home"))
    }
    @Test fun privateRuntimeRootIsDisplayedAsAShellPath() {
        val root = "/data/user/0/com.klyro.shell/files/termux"
        assertEquals("/", homeDisplayDirectory(root, "$root/home", root))
        assertEquals("/", homeDisplayDirectory("/data/data/com.klyro.shell/files/termux", "$root/home", root))
        assertEquals("/usr/bin", homeDisplayDirectory("$root/usr/bin", "$root/home", root))
        assertEquals("~/notes", homeDisplayDirectory("$root/home/notes", "$root/home", root))
        assertEquals("$root-other", homeDisplayDirectory("$root-other", "$root/home", root))
    }
}
