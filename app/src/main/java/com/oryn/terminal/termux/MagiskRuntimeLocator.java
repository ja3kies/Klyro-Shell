package com.oryn.terminal.termux;

import java.io.File;

/**
 * Locates Magisk's runtime tmpfs from the Android app process.
 *
 * Magisk normally uses /debug_ramdisk on modern Android and /sbin on
 * legacy layouts. Some current Magisk builds choose a dynamically named
 * directory directly under /dev, so those locations must also be searched.
 */
public final class MagiskRuntimeLocator {
    private static final String[] FIXED_CANDIDATE_DIRECTORIES = {
            "debug_ramdisk",
            "sbin"
    };

    private MagiskRuntimeLocator() {}

    /** Returns the verified host path, or null when Magisk is unavailable. */
    public static String findMagiskTmp() {
        return findMagiskTmp(new File("/"));
    }

    /** Package-private filesystem-root overload for deterministic unit tests. */
    static String findMagiskTmp(File filesystemRoot) {
        if (filesystemRoot == null || !filesystemRoot.isDirectory()) return null;

        for (String name : FIXED_CANDIDATE_DIRECTORIES) {
            File candidate = new File(filesystemRoot, name);
            if (isMagiskRuntime(candidate)) return candidate.getAbsolutePath();
        }

        // Newer Magisk layouts may use a dynamically named tmpfs directory
        // under /dev. Do not hard-code its generated name.
        File dev = new File(filesystemRoot, "dev");
        File[] entries = dev.listFiles(File::isDirectory);
        if (entries == null) return null;
        java.util.Arrays.sort(entries, java.util.Comparator.comparing(File::getName));
        for (File candidate : entries) {
            if (isMagiskRuntime(candidate)) return candidate.getAbsolutePath();
        }
        return null;
    }

    private static boolean isMagiskRuntime(File directory) {
        if (!directory.isDirectory()) return false;
        File internal = new File(directory, ".magisk");
        File magisk = new File(directory, "magisk");
        File su = new File(directory, "su");
        return internal.isDirectory()
                && magisk.isFile() && magisk.canExecute()
                && su.exists() && su.canExecute();
    }
}
