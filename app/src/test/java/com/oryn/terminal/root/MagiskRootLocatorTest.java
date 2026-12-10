package com.oryn.terminal.root;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.*;

public class MagiskRootLocatorTest {
    private static final class FakeFs implements MagiskRootLocator.FileSystem {
        final Set<String> executable = new HashSet<>();
        final Set<String> directories = new HashSet<>();
        final Set<String> existing = new HashSet<>();
        String[] children = new String[0];

        public boolean isExecutable(String path) { return executable.contains(path); }
        public boolean isDirectory(String path) { return directories.contains(path); }
        public boolean exists(String path) { return existing.contains(path); }
        public String[] list(String directory) { return children.clone(); }
    }

    @Test public void findsDynamicMagiskUnderDevWithoutSbinOrDebugRamdisk() {
        FakeFs fs = new FakeFs();
        fs.directories.add("/dev");
        fs.children = new String[] { "null", "magisk-tmp", "unrelated" };
        fs.executable.add("/dev/magisk-tmp/su");

        List<String> roots = MagiskRootLocator.magiskRoots(
                fs, null, null, Collections.singletonList("/sbin"), "/dev");
        // `magiskRoots` receives already-discovered output; explicitly test scan separately.
        assertEquals(Collections.singletonList("/dev/magisk-tmp"),
                MagiskRootLocator.scanDevForMagisk(fs, "/dev"));
        String su = MagiskRootLocator.findSu(fs,
                MagiskRootLocator.scanDevForMagisk(fs, "/dev"), Collections.<String>emptyList());
        assertEquals("/dev/magisk-tmp/su", su);
        assertFalse(roots.isEmpty());
    }

    @Test public void scansEveryDynamicDevChildForSuWithoutRequiringMagiskName() {
        FakeFs fs = new FakeFs();
        fs.directories.add("/dev");
        fs.directories.add("/dev/random-tmpfs");
        fs.directories.add("/dev/other");
        fs.children = new String[] { "random-tmpfs", "other", "null" };
        fs.executable.add("/dev/random-tmpfs/su");
        assertEquals("/dev/random-tmpfs/su", MagiskRootLocator.findSu(fs,
                MagiskRootLocator.scanDevDirectories(fs, "/dev"), null));
    }

    @Test public void scansDotMagiskAndNestedDynamicRootsButNotSbinAssumptions() {
        FakeFs fs = new FakeFs();
        fs.directories.add("/dev");
        fs.children = new String[] { ".magisk", "magisk-xyz", "random" };
        fs.executable.add("/dev/.magisk/su");

        List<String> roots = MagiskRootLocator.scanDevForMagisk(fs, "/dev");
        assertTrue(roots.contains("/dev/.magisk"));
        assertTrue(roots.contains("/dev/magisk-xyz"));
        assertEquals("/dev/.magisk/su", MagiskRootLocator.findSu(fs, roots, null));
    }

    @Test public void magiskPathOutputPrecedesLegacyRootsAndNothingRequiresLegacyPaths() {
        FakeFs fs = new FakeFs();
        fs.executable.add("/dev/random-root/su");
        List<String> roots = MagiskRootLocator.magiskRoots(
                fs, null, "/dev/random-root", Arrays.asList("/sbin", "/debug_ramdisk"), "/dev");
        assertEquals("/dev/random-root", roots.get(0));
        assertEquals("/dev/random-root/su",
                MagiskRootLocator.findSu(fs, roots, Collections.singletonList("/sbin/su")));
    }

    @Test public void rejectsRelativeControlAndTraversalPaths() {
        assertNull(MagiskRootLocator.cleanAbsolutePath(null));
        assertNull(MagiskRootLocator.cleanAbsolutePath(""));
        assertNull(MagiskRootLocator.cleanAbsolutePath("relative/magisk"));
        assertNull(MagiskRootLocator.cleanAbsolutePath("/dev/../sbin"));
        assertNull(MagiskRootLocator.cleanAbsolutePath("/dev/magisk\nfake"));
        assertNull(MagiskRootLocator.cleanAbsolutePath("/dev/magisk\0fake"));
        assertNull(MagiskRootLocator.cleanAbsolutePath("/"));
        assertEquals("/dev/magisk", MagiskRootLocator.cleanAbsolutePath("/dev/magisk/"));
    }

    @Test public void invalidAndMissingRuntimeYieldsNoSuRatherThanCrashing() {
        FakeFs fs = new FakeFs();
        assertNull(MagiskRootLocator.findSu(fs, null, null));
        assertNull(MagiskRootLocator.findSu(fs, Collections.singletonList("../dev"), null));
        assertTrue(MagiskRootLocator.scanDevForMagisk(fs, "/missing").isEmpty());
        assertTrue(MagiskRootLocator.scanDevForMagisk(null, "/dev").isEmpty());
    }
}
