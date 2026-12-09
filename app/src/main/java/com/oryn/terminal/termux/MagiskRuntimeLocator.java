package com.oryn.terminal.termux;

import java.io.File;

/**
 * Locates Magisk's runtime tmpfs from the Android app process.
 *
 * Magisk itself resolves this directory by checking for the internal
 * ".magisk" directory under /debug_ramdisk and then /sbin. Do not assume
 * /sbin exists on modern Android devices.
 */
public final class MagiskRuntimeLocator {
    private static final String[] CANDIDATE_DIRECTORIES = {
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
        for (String name : CANDIDATE_DIRECTORIES) {
            File directory = new File(filesystemRoot, name);
            File internal = new File(directory, ".magisk");
            File magisk = new File(directory, "magisk");
            File su = new File(directory, "su");
            if (internal.isDirectory()
                    && magisk.isFile() && magisk.canExecute()
                    && su.exists() && su.canExecute()) {
                try {
                    // Preserve Magisk's canonical mount name; its applet resolves this exact path internally.
                    return directory.getAbsolutePath();
                } catch (java.io.IOException inaccessible) {
                    // Try the next candidate rather than returning an ambiguous path.
                }
            }
        }
        return null;
    }
}
